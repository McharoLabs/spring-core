package tz.co.vodacom.mpesa.b2c.lib.core.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * {@code 500}: something went wrong on our side.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class InternalServerErrorException extends ApiException {

    public InternalServerErrorException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }

    public InternalServerErrorException(String message, Map<String, ?> errors) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, errors);
    }

    public InternalServerErrorException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}
