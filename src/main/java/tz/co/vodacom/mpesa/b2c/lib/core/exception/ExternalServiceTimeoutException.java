package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import org.springframework.http.HttpStatus;

/**
 * {@code 504}: a call to another service timed out.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class ExternalServiceTimeoutException extends ExternalServiceException {

    public ExternalServiceTimeoutException(String service, String message) {
        super(HttpStatus.GATEWAY_TIMEOUT, service, message, null);
    }

    public ExternalServiceTimeoutException(String service, String message, Throwable cause) {
        super(HttpStatus.GATEWAY_TIMEOUT, service, message, cause);
    }
}
