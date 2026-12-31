package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 415}: the request body is in a format this endpoint does not accept.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class UnsupportedMediaTypeException extends ApiException {

    public UnsupportedMediaTypeException(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message);
    }

    public UnsupportedMediaTypeException(String message, Map<String, ?> errors) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message, errors);
    }

    public UnsupportedMediaTypeException(String message, Throwable cause) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message, cause);
    }
}
