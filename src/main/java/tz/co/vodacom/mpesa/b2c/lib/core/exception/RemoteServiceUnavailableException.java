package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import org.springframework.http.HttpStatus;

/**
 * {@code 503}: a remote service is unavailable, for example because of a network error, a 5xx
 * response or an open circuit breaker.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class RemoteServiceUnavailableException extends ExternalServiceException {

    public static final String DEFAULT_MESSAGE = "Remote service is currently unavailable.";

    public RemoteServiceUnavailableException() {
        this(DEFAULT_MESSAGE, null);
    }

    public RemoteServiceUnavailableException(String message) {
        this(message, null);
    }

    public RemoteServiceUnavailableException(Throwable cause) {
        this(DEFAULT_MESSAGE, cause);
    }

    public RemoteServiceUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, null, message, cause);
    }
}
