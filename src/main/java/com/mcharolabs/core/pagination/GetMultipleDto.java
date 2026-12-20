package com.mcharolabs.core.pagination;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * An item of a cursor-paginated list. Its id becomes the cursor of the next or previous page.
 *
 * <pre>{@code
 * public record OperatorDto(@Mask Long operatorId, String username) implements GetMultipleDto {
 *     public Long getItemId() { return operatorId; }
 * }
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public interface GetMultipleDto {

    @JsonIgnore
    Long getItemId();
}
