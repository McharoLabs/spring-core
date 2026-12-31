package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 501}: the operation is not supported for this flow.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class UnsupportedFlowOperationException extends ApiException {

    public UnsupportedFlowOperationException(String message) {
        super(HttpStatus.NOT_IMPLEMENTED, message);
    }

    public UnsupportedFlowOperationException(String message, Map<String, ?> errors) {
        super(HttpStatus.NOT_IMPLEMENTED, message, errors);
    }

    public UnsupportedFlowOperationException(String message, Throwable cause) {
        super(HttpStatus.NOT_IMPLEMENTED, message, cause);
    }
}
