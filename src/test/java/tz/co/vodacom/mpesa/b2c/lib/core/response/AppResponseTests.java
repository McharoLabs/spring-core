package tz.co.vodacom.mpesa.b2c.lib.core.response;

import static org.assertj.core.api.Assertions.assertThat;

import tz.co.vodacom.mpesa.b2c.lib.core.pagination.Direction;
import tz.co.vodacom.mpesa.b2c.lib.core.pagination.QueryableApiResponseFactory;
import tz.co.vodacom.mpesa.b2c.lib.core.pagination.SearchParams;
import tz.co.vodacom.mpesa.b2c.lib.core.support.UserResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AppResponseTests {

    final JsonMapper mapper = JsonMapper.builder().build();

    Map<String, Object> json(Object value) {
        return mapper.readValue(mapper.writeValueAsString(value), new tools.jackson.core.type.TypeReference<Map<String, Object>>() { });
    }

    @Test
    void pagedPutsItemsInDataAndPaginationBesideIt() {
        SearchParams params = SearchParams.builder().limit(2L).direction(Direction.NEXT).build();
        var page = QueryableApiResponseFactory.createApiResponse(List.of(UserResponse.of(1), UserResponse.of(2), UserResponse.of(3)), params);

        Map<String, Object> body = json(AppResponse.paged(page, "Items retrieved"));

        assertThat(body.get("data")).isEqualTo(List.of(Map.of("id", 1, "username", "user1"), Map.of("id", 2, "username", "user2")));
        assertThat(mapper.convertValue(body.get("pagination"), Map.class))
                .containsEntry("hasNext", true)
                .containsEntry("hasPrevious", false)
                .containsEntry("nextCursor", 2);
        assertThat(body.get("success")).isEqualTo(true);
    }

    @Test
    void auditFieldsAppearOnlyWhenSet() {
        UserResponse user = UserResponse.builder().id(7L).username("ada")
                .createdAt(Instant.parse("2026-06-16T19:30:00Z")).createdBy("admin").build();

        Map<String, Object> data = json(user);

        assertThat(data).containsEntry("id", 7).containsEntry("username", "ada")
                .containsEntry("createdAt", "2026-06-16T19:30:00Z").containsEntry("createdBy", "admin")
                .doesNotContainKey("updatedAt");
    }

    @Test
    void plainListIsAnArrayWithoutPagination() {
        Map<String, Object> body = json(AppResponse.ok(List.of(UserResponse.of(1), UserResponse.of(2)), "Users retrieved"));

        assertThat(body.get("data")).isEqualTo(List.of(Map.of("id", 1, "username", "user1"), Map.of("id", 2, "username", "user2")));
        assertThat(body).doesNotContainKey("pagination");
    }

    @Test
    void singleObjectHasNoPagination() {
        Map<String, Object> body = json(AppResponse.ok(UserResponse.of(7), "Item retrieved", "/items/7"));

        assertThat(body.get("data")).isEqualTo(Map.of("id", 7, "username", "user7"));
        assertThat(body.containsKey("pagination")).isFalse();
        assertThat(body.get("path")).isEqualTo("/items/7");
    }
}
