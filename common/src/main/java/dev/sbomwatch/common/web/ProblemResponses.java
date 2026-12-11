package dev.sbomwatch.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Writes RFC 9457 problem bodies from filters, where the MVC error handling does not reach. */
public final class ProblemResponses {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ProblemResponses() {
    }

    public static void write(HttpServletResponse response, HttpStatus status, String detail) {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        try {
            MAPPER.writeValue(response.getOutputStream(), ProblemDetail.forStatusAndDetail(status, detail));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
