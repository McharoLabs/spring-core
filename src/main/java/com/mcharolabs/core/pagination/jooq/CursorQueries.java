package com.mcharolabs.core.pagination.jooq;

import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.or;

import com.mcharolabs.core.pagination.SearchParams;
import java.util.Collection;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.SortField;
import org.jooq.impl.DSL;

/**
 * jOOQ building blocks for cursor-paginated list queries.
 *
 * <pre>{@code
 * Condition condition = buildFilterCondition(params, OPERATORS.OPERATOR_ID, searchFields, OPERATORS.STATUS);
 *
 * dsl.select(...)
 *    .from(OPERATORS)
 *    .where(condition)
 *    .orderBy(buildCursorOrder(params, OPERATORS.OPERATOR_ID))
 *    .limit(params.fetchSize())
 *    .fetchInto(OperatorProjection.class);
 * }</pre>
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public final class CursorQueries {

    private CursorQueries() {
    }

    /** Cursor, text query and status filters combined with AND. */
    public static Condition buildFilterCondition(SearchParams params, Field<Long> idField,
            Collection<? extends Field<String>> queryFields, Field<?> statusField) {
        return cursorCondition(params, idField)
                .and(queryCondition(params, queryFields))
                .and(statusCondition(params, statusField));
    }

    /** Cursor and text query filters, for tables without a status column. */
    public static Condition buildFilterCondition(SearchParams params, Field<Long> idField,
            Collection<? extends Field<String>> queryFields) {
        return buildFilterCondition(params, idField, queryFields, null);
    }

    /** Ascending ids for {@code NEXT}, descending for {@code PREVIOUS}. */
    public static SortField<Long> buildCursorOrder(SearchParams params, Field<Long> idField) {
        return params.isPrevious() ? idField.desc() : idField.asc();
    }

    /** Rows after the cursor for {@code NEXT}, before it for {@code PREVIOUS}; none on the first page. */
    public static Condition cursorCondition(SearchParams params, Field<Long> idField) {
        if (!params.hasCursor()) {
            return noCondition();
        }
        return params.isPrevious() ? idField.lt(params.getCursor()) : idField.gt(params.getCursor());
    }

    /** Case-insensitive "contains" on any of the fields. {@code %} and {@code _} in the query are matched literally. */
    public static Condition queryCondition(SearchParams params, Collection<? extends Field<String>> queryFields) {
        if (!params.hasQuery() || queryFields == null || queryFields.isEmpty()) {
            return noCondition();
        }
        String query = params.getQuery().trim();
        return or(queryFields.stream().map(field -> field.containsIgnoreCase(query)).toList());
    }

    /** Equality on the status column, converting the status to the column's type. */
    public static <S> Condition statusCondition(SearchParams params, Field<S> statusField) {
        if (statusField == null || params.getStatus() == null) {
            return noCondition();
        }
        return statusField.eq(DSL.val(params.getStatus(), statusField));
    }
}
