package com.mcharolabs.core.pagination;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

class QueryableApiResponseFactoryTests {

    record Item(Long id) implements GetMultipleDto {
        public Long getItemId() {
            return id;
        }
    }

    static List<Item> items(long... ids) {
        return LongStream.of(ids).mapToObj(Item::new).toList();
    }

    static SearchParams params(Long cursor, Direction direction) {
        return SearchParams.builder().limit(3L).cursor(cursor).direction(direction).build();
    }

    static List<Long> ids(QueryableApiResponse<Item> page) {
        return page.getItems().stream().map(Item::id).toList();
    }

    @Test
    void firstPageWithMore() {
        var page = QueryableApiResponseFactory.createApiResponse(items(1, 2, 3, 4), params(null, Direction.NEXT));

        assertThat(ids(page)).containsExactly(1L, 2L, 3L);
        assertThat(page.getPagination().isHasNext()).isTrue();
        assertThat(page.getPagination().isHasPrevious()).isFalse();
        assertThat(page.getPagination().getNextCursor()).isEqualTo(3L);
        assertThat(page.getPagination().getPreviousCursor()).isNull();
    }

    @Test
    void lastPageGoingForward() {
        var page = QueryableApiResponseFactory.createApiResponse(items(4, 5), params(3L, Direction.NEXT));

        assertThat(ids(page)).containsExactly(4L, 5L);
        assertThat(page.getPagination().isHasNext()).isFalse();
        assertThat(page.getPagination().isHasPrevious()).isTrue();
        assertThat(page.getPagination().getNextCursor()).isNull();
        assertThat(page.getPagination().getPreviousCursor()).isEqualTo(4L);
    }

    @Test
    void goingBackDropsTheOldestExtraRowAndRestoresOrder() {
        // Fetched DESC before cursor 8: 7, 6, 5 and the extra 4.
        var page = QueryableApiResponseFactory.createApiResponse(items(7, 6, 5, 4), params(8L, Direction.PREVIOUS));

        assertThat(ids(page)).containsExactly(5L, 6L, 7L);
        assertThat(page.getPagination().isHasNext()).isTrue();
        assertThat(page.getPagination().isHasPrevious()).isTrue();
        assertThat(page.getPagination().getNextCursor()).isEqualTo(7L);
        assertThat(page.getPagination().getPreviousCursor()).isEqualTo(5L);
    }

    @Test
    void goingBackToTheFirstPage() {
        var page = QueryableApiResponseFactory.createApiResponse(items(3, 2, 1), params(4L, Direction.PREVIOUS));

        assertThat(ids(page)).containsExactly(1L, 2L, 3L);
        assertThat(page.getPagination().isHasPrevious()).isFalse();
        assertThat(page.getPagination().getPreviousCursor()).isNull();
        assertThat(page.getPagination().getNextCursor()).isEqualTo(3L);
    }

    @Test
    void emptyResult() {
        var page = QueryableApiResponseFactory.createApiResponse(List.<Item>of(), params(null, Direction.NEXT));

        assertThat(page.getItems()).isEmpty();
        assertThat(page.getPagination().isHasNext()).isFalse();
    }
}
