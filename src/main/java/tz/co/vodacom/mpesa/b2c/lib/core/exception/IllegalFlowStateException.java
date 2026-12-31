package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 409}: the step is not allowed in the current state of a flow, such as approving an already rejected request.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class IllegalFlowStateException extends ApiException {

    public IllegalFlowStateException(String message) {
        super(HttpStatus.CONFLICT, message);
    }

    public IllegalFlowStateException(String message, Map<String, ?> errors) {
        super(HttpStatus.CONFLICT, message, errors);
    }

    public IllegalFlowStateException(String message, Throwable cause) {
        super(HttpStatus.CONFLICT, message, cause);
    }
}
