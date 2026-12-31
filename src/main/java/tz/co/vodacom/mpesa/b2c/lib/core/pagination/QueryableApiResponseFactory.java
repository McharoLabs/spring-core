package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

import tz.co.vodacom.mpesa.b2c.lib.core.response.BaseResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Turns the rows of a cursor query into a page.
 *
 * <p>The query must fetch {@link SearchParams#fetchSize()} rows (one more than the page size)
 * ordered by id ascending for {@link Direction#NEXT} and descending for {@link Direction#PREVIOUS},
 * which is what {@code FilterConditionRepository} produces. The extra row only tells whether another page exists.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public final class QueryableApiResponseFactory {

    private QueryableApiResponseFactory() {
    }

    public static <T extends BaseResponse> QueryableApiResponse<T> createApiResponse(List<T> rows, SearchParams params) {
        if (rows.isEmpty()) {
            return new QueryableApiResponse<>(List.of(), emptyPagination());
        }

        List<T> items = new ArrayList<>(rows);
        boolean hasMore = items.size() > params.getLimit();

        if (hasMore) {
            // The extra row sits at the end of the list in fetch order, whichever the direction.
            items.removeLast();
        }
        if (params.isPrevious()) {
            // PREVIOUS rows come back newest first: restore ascending order.
            Collections.reverse(items);
        }

        Long firstId = items.getFirst().getId();
        Long lastId = items.getLast().getId();

        return QueryableApiResponse.<T>builder()
                .items(items)
                .pagination(buildPagination(params, firstId, lastId, hasMore))
                .build();
    }

    private static Pagination buildPagination(SearchParams params, Long firstId, Long lastId, boolean hasMore) {
        if (!params.hasCursor()) {
            // First page: nothing before it.
            return new Pagination(hasMore, false, hasMore ? lastId : null, null);
        }
        if (!params.isPrevious()) {
            // Paging forwards: we came from a previous page.
            return new Pagination(hasMore, true, hasMore ? lastId : null, firstId);
        }
        // Paging backwards: we came from a next page.
        return new Pagination(true, hasMore, lastId, hasMore ? firstId : null);
    }

    private static Pagination emptyPagination() {
        return new Pagination(false, false, null, null);
    }
}
