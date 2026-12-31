package tz.co.vodacom.mpesa.b2c.lib.core.web;

import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Exceptions from optional libraries (Spring Security, jOOQ, spring-id-mask), matched by class name
 * so the handler works whether or not those libraries are on the classpath.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
final class KnownExceptions {

    /** {@code message} null means: show the exception's own message. */
    record Mapping(HttpStatus status, String message) {
    }

    private static final Map<String, Mapping> BY_CLASS_NAME = Map.of(
            "org.springframework.security.core.AuthenticationException",
            new Mapping(HttpStatus.UNAUTHORIZED, "Authentication required"),
            "org.springframework.security.access.AccessDeniedException",
            new Mapping(HttpStatus.FORBIDDEN, "Access denied"),
            "org.jooq.exception.IntegrityConstraintViolationException",
            new Mapping(HttpStatus.CONFLICT, GlobalExceptionHandler.CONFLICTING_DATA),
            "org.jooq.exception.DataAccessException",
            new Mapping(HttpStatus.INTERNAL_SERVER_ERROR, GlobalExceptionHandler.DATABASE_ERROR),
            "tz.co.vodacom.mpesa.b2c.lib.idmask.exception.InvalidMaskedIdException",
            new Mapping(HttpStatus.BAD_REQUEST, null));

    private KnownExceptions() {
    }

    /** The mapping of the exception's class or its nearest superclass, or {@code null}. */
    static Mapping find(Throwable ex) {
        for (Class<?> type = ex.getClass(); type != null; type = type.getSuperclass()) {
            Mapping mapping = BY_CLASS_NAME.get(type.getName());
            if (mapping != null) {
                return mapping;
            }
        }
        return null;
    }
}
