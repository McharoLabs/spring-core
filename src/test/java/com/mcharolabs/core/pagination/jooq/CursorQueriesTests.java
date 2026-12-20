package com.mcharolabs.core.pagination.jooq;

import static com.mcharolabs.core.pagination.jooq.CursorQueries.buildCursorOrder;
import static com.mcharolabs.core.pagination.jooq.CursorQueries.buildFilterCondition;
import static org.assertj.core.api.Assertions.assertThat;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;

import com.mcharolabs.core.pagination.Direction;
import com.mcharolabs.core.pagination.SearchParams;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.SQLDialect;
import org.jooq.conf.ParamType;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

class CursorQueriesTests {

    static final DSLContext DSL_CONTEXT = DSL.using(SQLDialect.POSTGRES);
    static final Field<Long> ID = field(name("id"), Long.class);
    static final Field<String> USERNAME = field(name("username"), String.class);
    static final Field<String> EMAIL = field(name("email"), String.class);
    static final Field<String> STATUS = field(name("status"), String.class);

    static String sql(org.jooq.QueryPart part) {
        return DSL_CONTEXT.renderContext().paramType(ParamType.INLINED).render(part);
    }

    @Test
    void firstPageWithoutFiltersHasNoCondition() {
        SearchParams params = SearchParams.builder().build();

        assertThat(sql(buildFilterCondition(params, ID, List.of(USERNAME), STATUS))).isEqualTo("true");
        assertThat(sql(buildCursorOrder(params, ID))).isEqualTo("\"id\" asc");
    }

    @Test
    void nextPageCombinesCursorQueryAndStatus() {
        SearchParams params = SearchParams.builder().cursor(10L).query("ada").status("ACTIVE").build();

        String sql = sql(buildFilterCondition(params, ID, List.of(USERNAME, EMAIL), STATUS));

        assertThat(sql).contains("\"id\" > 10")
                .contains("lower(\"username\") like")
                .contains("lower(\"email\") like")
                .contains("\"status\" = 'ACTIVE'");
    }

    @Test
    void previousPageLooksBackwardsInDescendingOrder() {
        SearchParams params = SearchParams.builder().cursor(10L).direction(Direction.PREVIOUS).build();

        assertThat(sql(buildFilterCondition(params, ID, List.of()))).isEqualTo("\"id\" < 10");
        assertThat(sql(buildCursorOrder(params, ID))).isEqualTo("\"id\" desc");
        assertThat(params.fetchSize()).isEqualTo(21);
    }
}
