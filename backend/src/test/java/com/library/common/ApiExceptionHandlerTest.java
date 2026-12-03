package com.library.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class ApiExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void apiExceptionReturnsStatusCodeMessageAndParams() throws Exception {
        mockMvc.perform(get("/test/limit"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"))
                .andExpect(jsonPath("$.message").value("Loan limit reached (5)"))
                .andExpect(jsonPath("$.params.limit").value(5))
                .andExpect(jsonPath("$.path").value("/test/limit"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @Test
    void apiExceptionWithoutParamsOmitsParams() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Book not found"))
                .andExpect(jsonPath("$.params").doesNotExist());
    }

    @Test
    void errorsWithoutCodeOmitCode() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("Unexpected error"))
                .andExpect(jsonPath("$.code").doesNotExist())
                .andExpect(jsonPath("$.params").doesNotExist());
    }

    @Test
    void validationErrorsCarryTheValidationCode() throws Exception {
        mockMvc.perform(post("/test/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation"))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
    }

    record NameRequest(@NotBlank String name) {
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/test/limit")
        String limit() {
            throw new ApiException(HttpStatus.CONFLICT, "LOAN_LIMIT_REACHED", "Loan limit reached (5)",
                    Map.of("limit", 5));
        }

        @GetMapping("/test/not-found")
        String notFound() {
            throw ApiException.notFound("BOOK_NOT_FOUND", "Book not found");
        }

        @GetMapping("/test/unexpected")
        String unexpected() {
            throw new IllegalStateException("boom");
        }

        @PostMapping("/test/validate")
        String validate(@Valid @RequestBody NameRequest request) {
            return request.name();
        }
    }
}
