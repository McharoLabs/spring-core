package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * {@code 502}: a call to another service failed or returned an error.
 *
 * <pre>{@code
 * catch (RestClientException e) {
 *     throw new ExternalServiceException("payment-gateway", "Payment could not be processed", e);
 * }
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Getter
public class ExternalServiceException extends ApiException {

    /** A short name of the service that failed, such as {@code payment-gateway}. */
    private final String service;

    public ExternalServiceException(String service, String message) {
        this(HttpStatus.BAD_GATEWAY, service, message, null);
    }

    public ExternalServiceException(String service, String message, Throwable cause) {
        this(HttpStatus.BAD_GATEWAY, service, message, cause);
    }

    protected ExternalServiceException(HttpStatus status, String service, String message, Throwable cause) {
        super(status, message, service == null ? Map.of() : Map.of("service", service), cause);
        this.service = service;
    }
}
