package com.mcharolabs.core.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mcharolabs.core.pagination.GetMultipleDto;
import com.mcharolabs.core.pagination.Pagination;
import com.mcharolabs.core.pagination.QueryableApiResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The envelope every endpoint returns, successful or not.
 *
 * <pre>{@code
 * return ResponseEntity.ok(ApiResponse.ok(user, "User retrieved successfully"));
 *
 * // a cursor page: data is the list of items, pagination sits beside it
 * return ResponseEntity.ok(ApiResponse.paged(operatorService.list(params), "Operators retrieved successfully"));
 * }</pre>
 *
 * @param <T> the payload type
 * @author godfrey.steven
 * @since 0.1.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "ApiResponse", description = "Generic API Response Wrapper")
public class ApiResponse<T> {

    @Schema(example = "2026-06-16T19:30:00Z")
    private Instant timestamp;

    @Schema(example = "200")
    private int status;

    @Schema(example = "true")
    private boolean success;

    @Schema(example = "Login successful")
    private String message;

    @Schema(example = "INTERNAL_SERVER_ERROR")
    private String error;

    private Map<String, String> errors;

    @Schema(description = "Response payload: one object, or an array for lists")
    private T data;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Cursor pagination, present only on paginated lists")
    private Pagination pagination;

    @Schema(example = "/auth/sign-in")
    private String path;

    /** {@code 200 OK} with a payload. */
    public static <T> ApiResponse<T> ok(T data, String message, String path) {
        return success(HttpStatus.OK, data, message, path);
    }

    /** {@code 200 OK} with a payload; the path is taken from the current request. */
    public static <T> ApiResponse<T> ok(T data, String message) {
        return ok(data, message, currentPath());
    }

    /** {@code 201 Created} with a payload; the path is taken from the current request. */
    public static <T> ApiResponse<T> created(T data, String message) {
        return success(HttpStatus.CREATED, data, message, currentPath());
    }

    /** A successful response with any 2xx status. */
    public static <T> ApiResponse<T> success(HttpStatusCode status, T data, String message, String path) {
        return new ApiResponse<>(Instant.now(), status.value(), true, message, null, Map.of(), data, null, path);
    }

    /** {@code 200 OK} with a cursor page: {@code data} is its items, {@code pagination} sits beside it. */
    public static <T extends GetMultipleDto> ApiResponse<List<T>> paged(QueryableApiResponse<T> page, String message) {
        return paged(page.getItems(), page.getPagination(), message);
    }

    /** {@code 200 OK} with a list of items and its pagination; the path is taken from the current request. */
    public static <T> ApiResponse<List<T>> paged(List<T> items, Pagination pagination, String message) {
        ApiResponse<List<T>> response = ok(items, message);
        response.setPagination(pagination);
        return response;
    }

    /** An error response without field errors. */
    public static <T> ApiResponse<T> error(int status, String message, String path) {
        return error(HttpStatusCode.valueOf(status), message, Map.of(), path);
    }

    /** An error response; {@code errors} maps a field or key to what is wrong with it. */
    public static <T> ApiResponse<T> error(HttpStatusCode status, String message, Map<String, String> errors, String path) {
        return new ApiResponse<>(Instant.now(), status.value(), false, message, errorName(status),
                errors == null ? Map.of() : errors, null, null, path);
    }

    private static String errorName(HttpStatusCode status) {
        HttpStatus known = HttpStatus.resolve(status.value());
        return known != null ? known.name() : String.valueOf(status.value());
    }

    private static String currentPath() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return request.getRequestURI();
        }
        return null;
    }
}
