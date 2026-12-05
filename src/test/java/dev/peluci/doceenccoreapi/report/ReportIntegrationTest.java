package dev.peluci.doceenccoreapi.report;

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
class ReportIntegrationTest extends OrderApiTestSupport {

    private static final String URL = "/api/v1/reports";

    @Autowired private MutableClock clock;
    @Autowired private EntityManagerFactory entityManagerFactory;

    @BeforeEach
    void resetClock() {
        clock.setInstant(Instant.parse("2026-12-10T15:00:00Z"));
    }

    @AfterEach
    void restoreClock() {
        clock.reset();
    }

    @Test
    void defaultsToCurrentMonthAndAggregatesDeliveredOrdersAndPayments() throws Exception {
        // Delivered order in December (RETAIL: 2 * 15.00 = 30.00)
        UUID delivered = createOrder(ana, "2026-12-10", item(brigadeiro, 2));
        doPost(BASE + "/" + delivered + "/confirm", """
                {"initialPayment":{"amount":30.00,"method":"PIX","paidOn":"2026-12-10"}}""")
                .andExpect(status().isOk());
        doPost(BASE + "/" + delivered + "/deliver", "").andExpect(status().isOk());

        // Confirmed but not delivered -> excluded from revenue/profit, payment still counts in cashReceived
        UUID confirmedOnly = createOrder(mercadinho, "2026-12-12", item(brigadeiro, 4));
        doPost(BASE + "/" + confirmedOnly + "/confirm", """
                {"initialPayment":{"amount":20.00,"method":"CASH","paidOn":"2026-12-10"}}""")
                .andExpect(status().isOk());

        doGet(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-12-01"))
                .andExpect(jsonPath("$.to").value("2026-12-31"))
                .andExpect(jsonPath("$.summary.deliveredOrdersCount").value(1))
                .andExpect(jsonPath("$.summary.totalUnitsSold").value(2))
                .andExpect(jsonPath("$.summary.revenue").value(30.0))
                .andExpect(jsonPath("$.summary.cashReceived").value(50.0))
                .andExpect(jsonPath("$.monthly.length()").value(1))
                .andExpect(jsonPath("$.topProducts.length()").value(1))
                .andExpect(jsonPath("$.topProducts[0].productId").value(brigadeiro.toString()))
                .andExpect(jsonPath("$.topCustomers.length()").value(1))
                .andExpect(jsonPath("$.topCustomers[0].customerId").value(ana.toString()));
    }

    @Test
    void rejectsInvertedDateRangeAndRequiresAuth() throws Exception {
        doGet(URL + "?from=2026-12-31&to=2026-12-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mockMvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    void executesConstantNumberOfQueries() throws Exception {
        UUID o1 = createOrder(ana, "2026-12-10", item(brigadeiro, 2));
        doPost(BASE + "/" + o1 + "/confirm", "{}").andExpect(status().isOk());
        doPost(BASE + "/" + o1 + "/deliver", "").andExpect(status().isOk());

        Statistics stats = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        doGet(URL).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.deliveredOrdersCount").value(1));

        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(4);
    }

    @Test
    void emptyMonthReturnsEmptyRankings() throws Exception {
        doGet(URL + "?from=2026-01-01&to=2026-01-31").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.deliveredOrdersCount").value(0))
                .andExpect(jsonPath("$.topProducts", empty()))
                .andExpect(jsonPath("$.topCustomers", empty()));
    }
}
