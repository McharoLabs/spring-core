package tz.co.vodacom.mpesa.b2c.lib.core.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import tz.co.vodacom.mpesa.b2c.lib.idmask.annotation.Mask;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * The fields every response DTO shares. Extend it once per entity and use the same DTO for one
 * object and for lists:
 *
 * <pre>{@code
 * @Getter @Setter @NoArgsConstructor @SuperBuilder
 * public class UserResponse extends BaseResponse {
 *     private String username;
 *     private Status status;
 * }
 * }</pre>
 *
 * <p>Whatever the id column is called ({@code user_id}, {@code operator_id}...), it goes into
 * {@code id}, which is also the cursor of paginated lists. With jOOQ, alias it:
 * {@code USERS.USER_ID.as("id")}. The id is masked when the application uses spring-id-mask.
 * The audit fields are optional and left out of the JSON when null.
 *
 * @author godfrey.steven
 * @since 0.2.0
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class BaseResponse {

    @Mask
    @Schema(description = "Unique id, masked when id masking is on", example = "MA1OJXj2mw05ZzD6aNVeg6qYPpyKda48")
    private Long id;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(example = "2026-06-16T19:30:00Z")
    private Instant createdAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(example = "2026-06-17T08:15:00Z")
    private Instant updatedAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(example = "admin@example.com")
    private String createdBy;
}
