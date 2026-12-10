package dev.peluci.doceenccoreapi;

import com.jayway.jsonpath.JsonPath;
import dev.peluci.doceenccoreapi.auth.UserRepository;
import dev.peluci.doceenccoreapi.support.DatabaseCleaner;
import dev.peluci.doceenccoreapi.support.IntegrationTest;
import dev.peluci.doceenccoreapi.support.TestAuthenticator;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
public class OpenApiContractTest {

    private static final Path DOCS_OPENAPI = Path.of("docs", "openapi.json");
    private static final Set<String> EXTRA_RESPONSE_SCHEMAS = Set.of(
            "CategorySummary", "OrderDetailCustomer", "OrderSummaryCustomer",
            "OrderDetailItem", "OrderSimulationItem",
            "Today", "Week", "Overdue", "TodayOrder", "Bucket", "Month", "Receivable",
            "Summary", "ProductDemand", "RecipeDemand", "ShoppingIngredient",
            "ReportSummary", "MonthlyPoint", "ChannelBreakdown", "PaymentMethodBreakdown",
            "ProductPerformance", "CustomerPerformance"
    );

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    DatabaseCleaner cleaner;

    @Test
    void generatedSpecDescribesAuthEndpointsAndCleanSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Doce Encanto Core API"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/password'].post.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/auth/password'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/orders'].post.responses['200']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/orders/{id}/payments'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/products'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/recipes'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/customers'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/production'].get").exists())
                .andExpect(jsonPath("$.components.schemas.ProductionPlanResponse").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports'].get").exists())
                .andExpect(jsonPath("$.components.schemas.ReportResponse").exists())
                .andExpect(jsonPath("$.components.schemas.OrderSimulationRequest").exists())
                .andExpect(jsonPath("$.components.schemas.OrderSimulationResquest").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.OrderDetailCustomer.properties.type").exists())
                .andExpect(jsonPath("$.components.schemas.OrderSummaryCustomer.properties.type").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.OrderSimulationItem.properties.productName.type[1]").value("null"))
                .andExpect(jsonPath("$.components.schemas.OrderDetailItem.properties.productName.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.CustomerSummary").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ItemResponse").doesNotExist());
    }

    @Test
    @SuppressWarnings("unchecked")
    void operationsHaveExplicitIdsJsonMediaTypesAndDefaultProblemResponse() throws Exception {
        String json = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        Map<String, Map<String, Map<String, Object>>> paths = JsonPath.read(json, "$.paths");
        List<String> problems = new ArrayList<>();
        paths.forEach((path, methods) -> methods.forEach((method, op) -> {
            String operationId = String.valueOf(op.get("operationId"));
            if (operationId.matches(".*_\\d+$")) {
                problems.add("Auto-suffixed operationId on " + method + " " + path + ": " + operationId);
            }
            Map<String, Map<String, Object>> responses = (Map<String, Map<String, Object>>) op.get("responses");
            if (responses == null || !responses.containsKey("default")) {
                problems.add("Missing default error response on " + method + " " + path);
            }
            if (responses != null) {
                responses.forEach((statusCode, resp) -> {
                    Map<String, Object> content = (Map<String, Object>) resp.get("content");
                    if (content != null && content.containsKey("*/*")) {
                        problems.add("Wildcard */* content on " + method + " " + path + " (" + statusCode + ")");
                    }
                });
            }
        }));

        assertThat(problems).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyPropertyOfAResponseSchemaIsRequired() throws Exception {
        cleaner.clean();
        Cookie session = new TestAuthenticator(mockMvc, users, passwordEncoder).loginAsNewUser();

        String json = mockMvc.perform(get("/v3/api-docs").cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        Map<String, Map<String, Object>> schemas = JsonPath.read(json, "$.components.schemas");
        List<String> violations = new ArrayList<>();
        schemas.forEach((name, schema) -> {
            boolean isResponse = name.endsWith("Response") || EXTRA_RESPONSE_SCHEMAS.contains(name);
            Map<String, Object> properties = (Map<String, Object>) schema.get("properties");
            if (!isResponse || properties == null) {
                return;
            }
            Collection<?> required = (Collection<?>) schema.getOrDefault("required", List.of());
            properties.keySet().stream()
                    .filter(property -> !required.contains(property))
                    .forEach(property -> violations.add(name + "." + property));
        });

        assertThat(violations)
                .as("response properties missing @Schema(requiredMode = REQUIRED)")
                .isEmpty();
    }

    @Test
    void problemDetailDocumentsTheFieldsTheApiReallySends() throws Exception {
        cleaner.clean();
        Cookie session = new TestAuthenticator(mockMvc, users, passwordEncoder).loginAsNewUser();

        String json = mockMvc.perform(get("/v3/api-docs").cookie(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        Map<String, Object> properties = JsonPath.read(json, "$.components.schemas.ProblemDetail.properties");
        List<String> required = JsonPath.read(json, "$.components.schemas.ProblemDetail.required");

        assertThat(properties).containsKeys("code", "errors", "retryAfterSeconds", "status");
        assertThat(JsonPath.<String>read(json, "$.components.schemas.ProblemDetail.properties.status.type"))
                .isEqualTo("integer");
        assertThat(required).contains("code", "status");
        assertThat(json).contains("\"FieldProblem\"");
    }

    @Test
    void docsOpenApiSpecMatchesGeneratedContract() throws Exception {
        String generated = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        if (Boolean.getBoolean("updateOpenApi")) {
            Files.createDirectories(DOCS_OPENAPI.getParent());
            Files.writeString(DOCS_OPENAPI, generated, StandardCharsets.UTF_8);
        }

        assertThat(DOCS_OPENAPI).exists();
        String committed = Files.readString(DOCS_OPENAPI, StandardCharsets.UTF_8);

        Map<String, Object> expected = withoutServers(committed);
        Map<String, Object> actual = withoutServers(generated);

        assertThat(actual)
                .as("docs/openapi.json is out of sync with /v3/api-docs. Run ./mvnw test -Dtest=OpenApiContractTest -DupdateOpenApi=true")
                .isEqualTo(expected);
    }

    @Test
    void errorsRaisedBySpringMvcAlsoCarryACode() throws Exception {
        cleaner.clean();
        Cookie session = new TestAuthenticator(mockMvc, users, passwordEncoder).loginAsNewUser();

        mockMvc.perform(get("/api/v1/does-not-exist").cookie(session))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("HTTP_ERROR"));
    }

    private static Map<String, Object> withoutServers(String json) {
        Map<String, Object> parsed = new LinkedHashMap<>(JsonPath.read(json, "$"));
        parsed.remove("servers");
        return parsed;
    }
}
