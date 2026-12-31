package tz.co.vodacom.mpesa.b2c.lib.core.pagination;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

/**
 * What a list endpoint was asked for: a free-text query, a page size, a cursor and a direction,
 * and an optional status filter.
 *
 * <pre>{@code
 * SearchParams params = SearchParams.builder()
 *         .query(query).limit(limit).cursor(cursor).direction(direction).status(status)
 *         .build();
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
@Getter
@Builder
@ToString
@AllArgsConstructor
public class SearchParams {

    public static final long DEFAULT_LIMIT = 20;

    /** Free text matched against the searchable columns. Empty means no text filter. */
    @Builder.Default
    private final String query = "";

    /** How many items a page holds. */
    @Builder.Default
    private final Long limit = DEFAULT_LIMIT;

    /** The id to page from. {@code null} means the first page. */
    private final Long cursor;

    @Builder.Default
    private final Direction direction = Direction.NEXT;

    /** Optional status filter, usually the application's own status enum. {@code null} means any. */
    private final Object status;

    public boolean hasQuery() {
        return query != null && !query.isBlank();
    }

    public boolean hasCursor() {
        return cursor != null;
    }

    public boolean isPrevious() {
        return direction == Direction.PREVIOUS;
    }

    /** The rows to fetch: one more than the page size, to learn whether another page exists. */
    public int fetchSize() {
        return Math.toIntExact(limit + 1);
    }
}
