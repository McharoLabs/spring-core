package tz.co.vodacom.mpesa.b2c.lib.core.openapi;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Documents the {@code 200} response of an endpoint as an {@code AppResponse} whose {@code data}
 * is {@link #model()}, or a list of it, with {@code pagination} beside {@code data} for cursor pages.
 *
 * <pre>{@code
 * @GetMapping("/clients/{id}")
 * @ResponseWrapper(model = ClientResponse.class)
 * ResponseEntity<AppResponse<ClientResponse>> get(...)
 *
 * @GetMapping("/clients")
 * @ResponseWrapper(model = ClientDto.class, paginated = true)
 * ResponseEntity<AppResponse<List<ClientDto>>> list(...)
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ResponseWrapper {

    /** The payload type, or {@code Void.class} for no payload. */
    Class<?> model();

    /** {@code data} is a list of {@link #model()}. */
    boolean isArray() default false;

    /** {@code data} is a list of {@link #model()} and the response has a {@code pagination} field. */
    boolean paginated() default false;
}
