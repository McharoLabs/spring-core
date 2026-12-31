package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;

class ApiExceptionStatusTests {

    static Stream<Arguments> exceptions() {
        return Stream.of(
                of(BadRequestException::new, HttpStatus.BAD_REQUEST),
                of(BadCredentialsException::new, HttpStatus.BAD_REQUEST),
                of(UnauthorizedException::new, HttpStatus.UNAUTHORIZED),
                of(AuthenticationException::new, HttpStatus.UNAUTHORIZED),
                of(ForbiddenException::new, HttpStatus.FORBIDDEN),
                of(AccountExpiredException::new, HttpStatus.FORBIDDEN),
                of(CredentialsExpiredException::new, HttpStatus.FORBIDDEN),
                of(DisabledException::new, HttpStatus.FORBIDDEN),
                of(ResourceAccessDeniedException::new, HttpStatus.FORBIDDEN),
                of(ResourceNotFoundException::new, HttpStatus.NOT_FOUND),
                of(NotAcceptableException::new, HttpStatus.NOT_ACCEPTABLE),
                of(RequestTimeoutException::new, HttpStatus.REQUEST_TIMEOUT),
                of(ConflictException::new, HttpStatus.CONFLICT),
                of(IllegalFlowStateException::new, HttpStatus.CONFLICT),
                of(GoneException::new, HttpStatus.GONE),
                of(PreconditionFailedException::new, HttpStatus.PRECONDITION_FAILED),
                of(PayloadTooLargeException::new, HttpStatus.CONTENT_TOO_LARGE),
                of(UnsupportedMediaTypeException::new, HttpStatus.UNSUPPORTED_MEDIA_TYPE),
                of(UnprocessableEntityException::new, HttpStatus.UNPROCESSABLE_CONTENT),
                of(TooManyRequestsException::new, HttpStatus.TOO_MANY_REQUESTS),
                of(LockedException::new, HttpStatus.TOO_MANY_REQUESTS),
                of(InternalServerErrorException::new, HttpStatus.INTERNAL_SERVER_ERROR),
                of(DatabaseException::new, HttpStatus.INTERNAL_SERVER_ERROR),
                of(UnsupportedFlowOperationException::new, HttpStatus.NOT_IMPLEMENTED),
                of(message -> new ExternalServiceException("crm", message), HttpStatus.BAD_GATEWAY),
                of(ServiceUnavailableException::new, HttpStatus.SERVICE_UNAVAILABLE),
                of(RemoteServiceUnavailableException::new, HttpStatus.SERVICE_UNAVAILABLE),
                of(GatewayTimeoutException::new, HttpStatus.GATEWAY_TIMEOUT),
                of(message -> new ExternalServiceTimeoutException("crm", message), HttpStatus.GATEWAY_TIMEOUT));
    }

    static Arguments of(Function<String, ApiException> create, HttpStatus status) {
        return Arguments.of(create, status);
    }

    @ParameterizedTest
    @MethodSource("exceptions")
    void carriesItsStatusAndMessage(Function<String, ApiException> create, HttpStatus status) {
        ApiException ex = create.apply("boom");

        assertThat(ex.getStatus()).isEqualTo(status);
        assertThat(ex.getMessage()).isEqualTo("boom");
    }

    @org.junit.jupiter.api.Test
    void errorsOfAnyTypeBecomeText() {
        Map<String, Object> errors = Map.of("attempts", 5, "field", "username");

        assertThat(new LockedException("Account locked", errors).getErrors())
                .containsEntry("attempts", "5")
                .containsEntry("field", "username");
    }

    @org.junit.jupiter.api.Test
    void remoteServiceUnavailableHasADefaultMessage() {
        assertThat(new RemoteServiceUnavailableException().getMessage())
                .isEqualTo(RemoteServiceUnavailableException.DEFAULT_MESSAGE);
    }
}
