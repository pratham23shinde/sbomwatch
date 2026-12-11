package dev.sbomwatch.common.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void aClientThatLeftMidResponseGetsNoBodyAndNoServerError() {
        ProblemDetail answer = handler.unexpected(new IOException("Broken pipe"));

        assertThat(answer).isNull();
    }

    @Test
    void anUnexpectedFailureStillReturnsAReferenceAndNoInternals() {
        ProblemDetail answer = handler.unexpected(new IllegalStateException("secret detail"));

        assertThat(answer.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR.value());
        assertThat(answer.getDetail()).doesNotContain("secret detail");
        assertThat(answer.getProperties()).containsKey("reference");
    }
}
