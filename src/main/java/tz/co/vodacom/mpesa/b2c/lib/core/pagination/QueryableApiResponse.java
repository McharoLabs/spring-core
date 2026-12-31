package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

import tz.co.vodacom.mpesa.b2c.lib.core.response.BaseResponse;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One page of a cursor-paginated list, as the service layer returns it. Build it with
 * {@link QueryableApiResponseFactory}; the controller sends it with {@code AppResponse.paged(page, message)},
 * which puts the items in {@code data} and the pagination beside it.
 *
 * @param <T> the item type
 * @author godfrey.steven
 * @since 0.1.0
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(access = AccessLevel.PACKAGE)
public class QueryableApiResponse<T extends BaseResponse> {

    private List<T> items;

    private Pagination pagination;
}
