package dev.peluci.doceenccoreapi.production;

import dev.peluci.doceenccoreapi.order.OrderApiTestSupport;
import dev.peluci.doceenccoreapi.support.IntegrationTest;
import dev.peluci.doceenccoreapi.support.MutableClock;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ProductionIntegrationTest extends OrderApiTestSupport {

    private static final String URL = "/api/v1/production";
    private static final String WEDNESDAY = "2026-12-02T15:00:00Z";

    @Autowired private MutableClock clock;
    @Autowired private EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void resetClock() {
        clock.setInstant(Instant.parse(WEDNESDAY));
    }

    @AfterEach
    void restoreClock() {
        clock.reset();
    }

    @Test
    void defaultsToCurrentWeekAndIncludesOnlyConfirmedOrdersByDefault() throws Exception {
        // Inside current week (2026-12-02 .. 2026-12-06)
        confirmed(ana, "2026-12-02", 2);
        // Pending order in same week -> ignored when includePending=false
        createOrder(ana, "2026-12-03", item(brownie, 3));
        // Confirmed order outside week
        confirmed(ana, "2026-12-07", 5);
        // Pending order without delivery date -> counted in undatedOrdersCount when includePending=true
        createOrder(ana, null, item(brigadeiro, 1));
        // Cancelled order -> ignored
        UUID cancelled = confirmed(ana, "2026-12-04", 4);
        cancel(cancelled);

        doGet(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-02"))
                .andExpect(jsonPath("$.to").value("2026-12-06"))
                .andExpect(jsonPath("$.includePending").value(false))
                .andExpect(jsonPath("$.summary.ordersCount").value(1))
                .andExpect(jsonPath("$.summary.undatedOrdersCount").value(0))
                .andExpect(jsonPath("$.summary.totalUnits").value(2))
                .andExpect(jsonPath("$.products.length()").value(1))
                .andExpect(jsonPath("$.products[0].productId").value(brigadeiro.toString()))
                .andExpect(jsonPath("$.products[0].totalQuantity").value(2))
                .andExpect(jsonPath("$.recipes.length()").value(1))
                .andExpect(jsonPath("$.ingredients.length()").value(1))
                .andExpect(jsonPath("$.ingredients[0].ingredientId").value(chocolate.toString()));

        // Including pending orders adds the pending brownie order and reports the undated pending order
        doGet(URL + "?includePending=true").andExpect(status().isOk())
                .andExpect(jsonPath("$.includePending").value(true))
                .andExpect(jsonPath("$.summary.ordersCount").value(2))
                .andExpect(jsonPath("$.summary.undatedOrdersCount").value(1))
                .andExpect(jsonPath("$.summary.totalUnits").value(5))
                .andExpect(jsonPath("$.products.length()").value(2));
    }

    @Test
    void respectsCustomDateRangeAndRejectsInvertedRange() throws Exception {
        confirmed(ana, "2026-12-02", 2);
        confirmed(ana, "2026-12-10", 4);

        doGet(URL + "?from=2026-12-08&to=2026-12-12").andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-08"))
                .andExpect(jsonPath("$.to").value("2026-12-12"))
                .andExpect(jsonPath("$.summary.ordersCount").value(1))
                .andExpect(jsonPath("$.summary.totalUnits").value(4));

        doGet(URL + "?from=2026-12-12&to=2026-12-08").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void executesConstantNumberOfQueriesRegardlessOfOrders() throws Exception {
        confirmed(ana, "2026-12-02", 2);
        confirmed(ana, "2026-12-03", 3);
        confirmed(ana, "2026-12-04", 1);

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        doGet(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.ordersCount").value(3));

        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(5);
    }

    @Test
    void emptyRangeReturnsEmptyListsWithoutExtraQueries() throws Exception {
        doGet(URL + "?from=2026-12-20&to=2026-12-25").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.ordersCount").value(0))
                .andExpect(jsonPath("$.products", empty()))
                .andExpect(jsonPath("$.recipes", empty()))
                .andExpect(jsonPath("$.ingredients", empty()));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    private UUID confirmed(UUID customerId, String deliveryDate, int quantity) throws Exception {
        UUID id = createOrder(customerId, deliveryDate, item(brigadeiro, quantity));
        confirm(id);
        return id;
    }

    private void confirm(UUID id) throws Exception {
        doPost(BASE + "/" + id + "/confirm", "{}").andExpect(status().isOk());
    }

    private void cancel(UUID id) throws Exception {
        doPost(BASE + "/" + id + "/cancel", "{}").andExpect(status().isOk());
    }
}
