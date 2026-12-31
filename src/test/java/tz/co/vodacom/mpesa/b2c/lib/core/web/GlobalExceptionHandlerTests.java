package tz.co.vodacom.mpesa.b2c.lib.core.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import tz.co.vodacom.mpesa.b2c.lib.core.exception.ConflictException;
import tz.co.vodacom.mpesa.b2c.lib.core.exception.ResourceNotFoundException;
import tz.co.vodacom.mpesa.b2c.lib.core.response.AppResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

class GlobalExceptionHandlerTests {

    final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new AppExceptionHandler())
            .build();

    @Test
    void apiExceptionKeepsStatusMessageAndErrors() throws Exception {
        mvc.perform(get("/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.message").value("Username taken"))
                .andExpect(jsonPath("$.errors.username").value("already exists"))
                .andExpect(jsonPath("$.path").value("/conflict"));
    }

    @Test
    void bodyValidationListsFieldErrors() throws Exception {
        mvc.perform(post("/users").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void parameterValidationListsParameterErrors() throws Exception {
        mvc.perform(get("/items").param("limit", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.limit").exists());
    }

    @Test
    void springMvcErrorsAreWrapped() throws Exception {
        mvc.perform(get("/items").param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.path").value("/items"));
        mvc.perform(post("/conflict"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void databaseErrorsHideDetails() throws Exception {
        mvc.perform(get("/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.CONFLICTING_DATA));
    }

    @Test
    void externalCallsMapToGatewayErrors() throws Exception {
        mvc.perform(get("/upstream-error"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.errors.upstreamStatus").value("500"));
        mvc.perform(get("/upstream-timeout"))
                .andExpect(status().isGatewayTimeout());
    }

    @Test
    void asyncFailuresAreAnsweredAsTheirCause() throws Exception {
        mvc.perform(get("/async"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found"));
    }

    @Test
    void interruptedRequestsKeepTheInterruptFlag() throws Exception {
        mvc.perform(get("/interrupted"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("The request was interrupted"));
        assertThat(Thread.interrupted()).isTrue(); // also clears the flag for the next tests
    }

    @Test
    void badValuesMissingFilesAndWrappedKeyViolations() throws Exception {
        mvc.perform(get("/bad-date")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid date or time: 31/12/2026"));
        mvc.perform(get("/bad-number")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid number"));
        mvc.perform(get("/missing-file")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("File not found"));
        mvc.perform(get("/wrapped-duplicate")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The request conflicts with existing data"));
        mvc.perform(get("/sql-duplicate")).andExpect(status().isConflict());
        mvc.perform(get("/http-timeout")).andExpect(status().isGatewayTimeout());
    }

    @Test
    void unexpectedErrorsAreGeneric() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value(GlobalExceptionHandler.UNEXPECTED_ERROR));
    }

    @Test
    void subclassHandlersWin() throws Exception {
        mvc.perform(get("/custom"))
                .andExpect(status().isIAmATeapot())
                .andExpect(jsonPath("$.message").value("custom"));
    }

    @RestControllerAdvice
    static class AppExceptionHandler extends GlobalExceptionHandler {

        @ExceptionHandler(UnsupportedOperationException.class)
        ResponseEntity<AppResponse<Void>> unsupported(UnsupportedOperationException ex,
                jakarta.servlet.http.HttpServletRequest request) {
            return respond(HttpStatus.I_AM_A_TEAPOT, ex.getMessage(), Map.of(), request);
        }
    }

    record UserRequest(@NotBlank String name) {
    }

    @RestController
    static class TestController {

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("Username taken", Map.of("username", "already exists"));
        }

        @PostMapping("/users")
        void create(@Valid @RequestBody UserRequest request) {
        }

        @GetMapping("/items")
        void items(@RequestParam @Max(500) Long limit) {
        }

        @GetMapping("/duplicate")
        void duplicate() {
            throw new DataIntegrityViolationException("duplicate key value violates unique constraint \"users_pkey\"");
        }

        @GetMapping("/upstream-error")
        void upstreamError() {
            throw HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "boom", null, null, null);
        }

        @GetMapping("/upstream-timeout")
        void upstreamTimeout() {
            throw new ResourceAccessException("I/O error", new java.net.SocketTimeoutException("Read timed out"));
        }

        @GetMapping("/async")
        void async() throws Exception {
            try {
                CompletableFuture.failedFuture(new ResourceNotFoundException("User not found")).get();
            } catch (ExecutionException e) {
                throw e;
            }
        }

        @GetMapping("/interrupted")
        void interrupted() throws InterruptedException {
            throw new InterruptedException("stopped");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }

        @GetMapping("/bad-date")
        void badDate() {
            java.time.LocalDate.parse("31/12/2026");
        }

        @GetMapping("/bad-number")
        void badNumber() {
            Long.parseLong("12a");
        }

        @GetMapping("/missing-file")
        void missingFile() throws java.io.IOException {
            throw new java.io.FileNotFoundException("/srv/reports/x.xlsx");
        }

        @GetMapping("/wrapped-duplicate")
        void wrappedDuplicate() {
            throw new org.springframework.dao.InvalidDataAccessApiUsageException("Failed to execute InsertRoot",
                    new org.springframework.dao.DuplicateKeyException("Duplicate entry 'CRDB' for key 'bank_name'"));
        }

        @GetMapping("/sql-duplicate")
        void sqlDuplicate() throws java.sql.SQLIntegrityConstraintViolationException {
            throw new java.sql.SQLIntegrityConstraintViolationException("Duplicate entry");
        }

        @GetMapping("/http-timeout")
        void httpTimeout() throws java.net.http.HttpTimeoutException {
            throw new java.net.http.HttpTimeoutException("request timed out");
        }

        @GetMapping("/custom")
        void custom() {
            throw new UnsupportedOperationException("custom");
        }
    }
}
