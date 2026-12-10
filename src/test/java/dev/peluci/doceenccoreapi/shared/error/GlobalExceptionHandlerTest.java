package dev.peluci.doceenccoreapi.shared.error;

import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    record SamplePayload(@NotBlank String name) {}

    @SuppressWarnings("unused")
    void sampleMethod(@Valid SamplePayload payload) {}

    @Test
    @SuppressWarnings("unchecked")
    void handleMethodArgumentNotValidIncludesBothFieldAndGlobalErrors() throws Exception {
        BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new SamplePayload(""), "samplePayload");
        binding.addError(new FieldError("samplePayload", "name", "must not be blank"));
        binding.addError(new ObjectError("samplePayload", new String[]{"ConsistentStore"}, null, "invalid"));

        MethodParameter param = new MethodParameter(
                GlobalExceptionHandlerTest.class.getDeclaredMethod("sampleMethod", SamplePayload.class), 0);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(param, binding);

        ResponseEntity<Object> response = handler.handleMethodArgumentNotValid(
                ex, new HttpHeaders(), HttpStatus.BAD_REQUEST, new ServletWebRequest(new MockHttpServletRequest()));

        assertThat(response).isNotNull();
        ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getProperties()).containsEntry("code", ErrorCode.VALIDATION_FAILED.name());
        List<Map<String, String>> errors = (List<Map<String, String>>) problem.getProperties().get("errors");
        assertThat(errors).containsExactlyInAnyOrder(
                Map.of("field", "name", "code", "null"),
                Map.of("field", "samplePayload", "code", "ConsistentStore")
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void handleConstraintViolationMapsViolationsToValidationFailedProblem() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(new SamplePayload(""));
            ProblemDetail problem = handler.handleConstraintViolation(new ConstraintViolationException(violations));

            assertThat(problem.getStatus()).isEqualTo(400);
            assertThat(problem.getProperties()).containsEntry("code", ErrorCode.VALIDATION_FAILED.name());
            List<Map<String, String>> errors = (List<Map<String, String>>) problem.getProperties().get("errors");
            assertThat(errors).containsExactly(Map.of("field", "name", "code", "NotBlank"));
        }
    }
}
