package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 410}: the resource existed but has been removed for good.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class GoneException extends ApiException {

    public GoneException(String message) {
        super(HttpStatus.GONE, message);
    }

    public GoneException(String message, Map<String, ?> errors) {
        super(HttpStatus.GONE, message, errors);
    }

    public GoneException(String message, Throwable cause) {
        super(HttpStatus.GONE, message, cause);
    }
}
