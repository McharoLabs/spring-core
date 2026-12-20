package com.mcharolabs.core.response;

import static org.assertj.core.api.Assertions.assertThat;

import com.mcharolabs.core.pagination.Direction;
import com.mcharolabs.core.pagination.GetMultipleDto;
import com.mcharolabs.core.pagination.QueryableApiResponseFactory;
import com.mcharolabs.core.pagination.SearchParams;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ApiResponseTests {

    final JsonMapper mapper = JsonMapper.builder().build();

    record Item(Long id) implements GetMultipleDto {
        public Long getItemId() {
            return id;
        }
    }

    Map<String, Object> json(Object value) {
        return mapper.readValue(mapper.writeValueAsString(value), new tools.jackson.core.type.TypeReference<Map<String, Object>>() { });
    }

    @Test
    void pagedPutsItemsInDataAndPaginationBesideIt() {
        SearchParams params = SearchParams.builder().limit(2L).direction(Direction.NEXT).build();
        var page = QueryableApiResponseFactory.createApiResponse(List.of(new Item(1L), new Item(2L), new Item(3L)), params);

        Map<String, Object> body = json(ApiResponse.paged(page, "Items retrieved"));

        assertThat(body.get("data")).isEqualTo(List.of(Map.of("id", 1), Map.of("id", 2)));
        assertThat(mapper.convertValue(body.get("pagination"), Map.class))
                .containsEntry("hasNext", true)
                .containsEntry("hasPrevious", false)
                .containsEntry("nextCursor", 2);
        assertThat(body.get("success")).isEqualTo(true);
    }

    @Test
    void singleObjectHasNoPagination() {
        Map<String, Object> body = json(ApiResponse.ok(new Item(7L), "Item retrieved", "/items/7"));

        assertThat(body.get("data")).isEqualTo(Map.of("id", 7));
        assertThat(body.containsKey("pagination")).isFalse();
        assertThat(body.get("path")).isEqualTo("/items/7");
    }
}
