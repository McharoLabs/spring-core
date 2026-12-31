package tz.co.vodacom.mpesa.b2c.lib.core.pagination.jooq;

import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.or;

import tz.co.vodacom.mpesa.b2c.lib.core.pagination.SearchParams;
import java.util.List;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.SortField;
import org.jooq.impl.DSL;

/**
 * jOOQ filters for cursor-paginated list queries. Let a repository implement it and call the
 * methods directly:
 *
 * <pre>{@code
 * @Repository
 * class OperatorRepositoryImpl implements OperatorRepository, FilterConditionRepository {
 *
 *     public List<OperatorResponse> selectOperators(SearchParams params) {
 *         var searchFields = List.of(OPERATORS.USERNAME, OPERATORS.FIRSTNAME, OPERATORS.EMAIL);
 *
 *         return dsl.select(OPERATORS.OPERATOR_ID.as("id"), OPERATORS.USERNAME, OPERATORS.STATUS)
 *                 .from(OPERATORS)
 *                 .where(buildFilterCondition(params, OPERATORS.OPERATOR_ID, searchFields, OPERATORS.STATUS))
 *                 .orderBy(buildCursorOrder(params, OPERATORS.OPERATOR_ID))
 *                 .limit(params.fetchSize())
 *                 .fetchInto(OperatorResponse.class);
 *     }
 * }
 * }</pre>
 *
 * <p>The status column can be of any type, usually the application's own status enum: the
 * {@code SearchParams} status is converted to the column's type.
 *
 * @author godfrey.steven
 * @since 0.2.0
 */
public interface FilterConditionRepository {

    /** How many trailing digits of a phone number query {@link #buildMsisdnQueryCondition} matches. */
    int MSISDN_MATCH_DIGITS = 6;

    /** Text query, cursor and status filters combined with AND. {@code statusField} may be null. */
    default Condition buildFilterCondition(SearchParams params, Field<Long> cursorField,
            List<? extends Field<String>> queryFields, Field<?> statusField) {
        return buildQueryCondition(params, queryFields)
                .and(buildCursorCondition(params, cursorField))
                .and(buildStatusCondition(params, statusField));
    }

    /** Text query and cursor filters, for tables without a status column. */
    default Condition buildFilterCondition(SearchParams params, Field<Long> cursorField,
            List<? extends Field<String>> queryFields) {
        return buildFilterCondition(params, cursorField, queryFields, null);
    }

    /**
     * Like {@link #buildFilterCondition(SearchParams, Field, List, Field)}, and a phone number query
     * also matches the msisdn column whatever prefix it was typed with ({@code 0754...}, {@code 255754...}).
     */
    default Condition buildFilterConditionWithMsisdn(SearchParams params, Field<Long> cursorField,
            List<? extends Field<String>> queryFields, Field<?> statusField, Field<String> msisdnField) {
        return buildQueryCondition(params, queryFields).or(buildMsisdnQueryCondition(params, msisdnField))
                .and(buildCursorCondition(params, cursorField))
                .and(buildStatusCondition(params, statusField));
    }

    /** Case-insensitive "contains" on any of the fields. {@code %} and {@code _} in the query are matched literally. */
    default Condition buildQueryCondition(SearchParams params, List<? extends Field<String>> queryFields) {
        if (!params.hasQuery() || queryFields == null || queryFields.isEmpty()) {
            return noCondition();
        }
        String query = params.getQuery().trim();
        return or(queryFields.stream().map(field -> field.containsIgnoreCase(query)).toList());
    }

    /** For a numeric query longer than six digits, matches the msisdn on its last six digits. */
    default Condition buildMsisdnQueryCondition(SearchParams params, Field<String> msisdnField) {
        String query = params.hasQuery() ? params.getQuery().trim() : "";
        if (msisdnField == null || query.length() <= MSISDN_MATCH_DIGITS
                || !query.chars().allMatch(Character::isDigit)) {
            return noCondition();
        }
        return msisdnField.contains(query.substring(query.length() - MSISDN_MATCH_DIGITS));
    }

    /** Ids after the cursor for {@code NEXT}, before it for {@code PREVIOUS}; nothing on the first page. */
    default Condition buildCursorCondition(SearchParams params, Field<Long> cursorField) {
        if (!params.hasCursor()) {
            return noCondition();
        }
        return params.isPrevious() ? cursorField.lt(params.getCursor()) : cursorField.gt(params.getCursor());
    }

    /** Ascending ids for {@code NEXT}, descending for {@code PREVIOUS}. */
    default SortField<Long> buildCursorOrder(SearchParams params, Field<Long> cursorField) {
        return params.isPrevious() ? cursorField.desc() : cursorField.asc();
    }

    /** Equality on the status column, with the status converted to the column's type. */
    default <S> Condition buildStatusCondition(SearchParams params, Field<S> statusField) {
        if (statusField == null || params.getStatus() == null) {
            return noCondition();
        }
        return statusField.eq(DSL.val(params.getStatus(), statusField));
    }
}
