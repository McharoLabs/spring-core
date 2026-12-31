package tz.co.vodacom.mpesa.b2c.lib.core.pagination.jooq;

import static org.assertj.core.api.Assertions.assertThat;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;

import tz.co.vodacom.mpesa.b2c.lib.core.pagination.Direction;
import tz.co.vodacom.mpesa.b2c.lib.core.pagination.SearchParams;
import tz.co.vodacom.mpesa.b2c.lib.core.support.UserResponse;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.QueryPart;
import org.jooq.Record;
import org.jooq.SQLDialect;
import org.jooq.conf.ParamType;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

class FilterConditionRepositoryTests {

    static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);
    static final Field<Long> USER_ID = field(name("user_id"), Long.class);
    static final Field<String> USERNAME = field(name("username"), String.class);
    static final Field<String> EMAIL = field(name("email"), String.class);
    static final Field<String> MSISDN = field(name("msisdn"), String.class);
    static final Field<String> STATUS = field(name("status"), String.class);

    /** What an application repository looks like: it only implements the interface. */
    final FilterConditionRepository repository = new FilterConditionRepository() { };

    static String sql(QueryPart part) {
        return DSL_CONTEXT.renderContext().paramType(ParamType.INLINED).render(part);
    }

    @Test
    void firstPageWithoutFiltersHasNoCondition() {
        SearchParams params = SearchParams.builder().build();

        assertThat(sql(repository.buildFilterCondition(params, USER_ID, List.of(USERNAME), STATUS))).isEqualTo("true");
        assertThat(sql(repository.buildCursorOrder(params, USER_ID))).isEqualTo("\"user_id\" asc");
    }

    @Test
    void nextPageCombinesQueryCursorAndStatus() {
        SearchParams params = SearchParams.builder().cursor(10L).query("ada").status("ACTIVE").build();

        String sql = sql(repository.buildFilterCondition(params, USER_ID, List.of(USERNAME, EMAIL), STATUS));

        assertThat(sql).contains("lower(\"username\") like")
                .contains("lower(\"email\") like")
                .contains("\"user_id\" > 10")
                .contains("\"status\" = 'ACTIVE'");
    }

    @Test
    void previousPageLooksBackwardsInDescendingOrder() {
        SearchParams params = SearchParams.builder().cursor(10L).direction(Direction.PREVIOUS).build();

        assertThat(sql(repository.buildFilterCondition(params, USER_ID, List.of()))).isEqualTo("\"user_id\" < 10");
        assertThat(sql(repository.buildCursorOrder(params, USER_ID))).isEqualTo("\"user_id\" desc");
        assertThat(params.fetchSize()).isEqualTo(21);
    }

    @Test
    void phoneNumberQueryMatchesTheLastSixDigitsOfTheMsisdn() {
        SearchParams params = SearchParams.builder().query("0754123456").build();

        String sql = sql(repository.buildFilterConditionWithMsisdn(params, USER_ID, List.of(USERNAME), STATUS, MSISDN));

        assertThat(sql).contains("lower(\"username\") like").contains("\"msisdn\" like").contains("'123456'")
                .contains(" or ");
    }

    @Test
    void shortOrTextQueriesDoNotTouchTheMsisdn() {
        assertThat(sql(repository.buildMsisdnQueryCondition(SearchParams.builder().query("123456").build(), MSISDN)))
                .isEqualTo("true");
        assertThat(sql(repository.buildMsisdnQueryCondition(SearchParams.builder().query("ada0754123").build(), MSISDN)))
                .isEqualTo("true");
    }

    @Test
    void aliasedIdColumnMapsIntoTheBaseResponse() {
        Field<Long> id = USER_ID.as("id");
        Record row = DSL_CONTEXT.newRecord(id, USERNAME);
        row.set(id, 42L);
        row.set(USERNAME, "ada");

        UserResponse user = row.into(UserResponse.class);

        assertThat(user.getId()).isEqualTo(42L);
        assertThat(user.getUsername()).isEqualTo("ada");
    }
}
