package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 504}: a service we depend on did not answer in time.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class GatewayTimeoutException extends ApiException {

    public GatewayTimeoutException(String message) {
        super(HttpStatus.GATEWAY_TIMEOUT, message);
    }

    public GatewayTimeoutException(String message, Map<String, ?> errors) {
        super(HttpStatus.GATEWAY_TIMEOUT, message, errors);
    }

    public GatewayTimeoutException(String message, Throwable cause) {
        super(HttpStatus.GATEWAY_TIMEOUT, message, cause);
    }
}
