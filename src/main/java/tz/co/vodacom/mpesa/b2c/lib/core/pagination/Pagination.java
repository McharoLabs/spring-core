package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

import tz.co.vodacom.mpesa.b2c.lib.idmask.annotation.Mask;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Where the client can go from the current page.
 *
 * <p>The cursors are masked when the application uses spring-id-mask, so they can be passed
 * straight back to a {@code @UnMask Long cursor} parameter. Without it they are plain numbers.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "Pagination", description = "Cursor pagination state")
public class Pagination {

    @Schema(example = "true")
    private boolean hasNext;

    @Schema(example = "false")
    private boolean hasPrevious;

    @Mask
    @Schema(description = "Cursor for the next page, null when there is none")
    private Long nextCursor;

    @Mask
    @Schema(description = "Cursor for the previous page, null when there is none")
    private Long previousCursor;
}
