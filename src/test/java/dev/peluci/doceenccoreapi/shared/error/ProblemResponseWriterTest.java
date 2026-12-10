package dev.peluci.doceenccoreapi.shared.error;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ProblemResponseWriterTest {

    @Test
    void escapesQuotesBackslashesAndControlCharactersInProblemJson() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ProblemResponseWriter.write(
                response,
                HttpStatus.BAD_REQUEST,
                ErrorCode.VALIDATION_FAILED,
                "Bad \"Title\" \\ Line\nBreak",
                "Detail with \"quotes\", \\slash\\,\tand newline\nend");

        String body = response.getContentAsString();
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).startsWith("application/problem+json");
        assertThat(JsonPath.<String>read(body, "$.title")).isEqualTo("Bad \"Title\" \\ Line\nBreak");
        assertThat(JsonPath.<String>read(body, "$.detail")).isEqualTo("Detail with \"quotes\", \\slash\\,\tand newline\nend");
        assertThat(JsonPath.<String>read(body, "$.code")).isEqualTo("VALIDATION_FAILED");
        assertThat(JsonPath.<Integer>read(body, "$.status")).isEqualTo(400);
    }
}
