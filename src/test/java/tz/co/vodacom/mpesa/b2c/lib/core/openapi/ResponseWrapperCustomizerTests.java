package tz.co.vodacom.mpesa.b2c.lib.core.openapi;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.method.HandlerMethod;

class ResponseWrapperCustomizerTests {

    record Client(Long id) {
    }

    static class Controller {
        @ResponseWrapper(model = Client.class)
        void one() {
        }

        @ResponseWrapper(model = Client.class, isArray = true)
        void list() {
        }

        @ResponseWrapper(model = Client.class, paginated = true)
        void page() {
        }

        @ResponseWrapper(model = String.class, isArray = true)
        void names() {
        }
    }

    static Map<String, Schema> properties(String method) throws Exception {
        HandlerMethod handler = new HandlerMethod(new Controller(), Controller.class.getDeclaredMethod(method));
        Operation operation = new ResponseWrapperCustomizer().customize(new Operation(), handler);
        return operation.getResponses().get("200").getContent().get("application/json").getSchema().getProperties();
    }

    @Test
    void singleModelIsTheData() throws Exception {
        Map<String, Schema> properties = properties("one");

        assertThat(properties.get("data").get$ref()).isEqualTo("#/components/schemas/Client");
        assertThat(properties).doesNotContainKey("pagination");
    }

    @Test
    void plainListIsAnArrayWithoutPagination() throws Exception {
        Map<String, Schema> properties = properties("list");

        assertThat(properties.get("data").getType()).isEqualTo("array");
        assertThat(properties.get("data").getItems().get$ref()).isEqualTo("#/components/schemas/Client");
        assertThat(properties).doesNotContainKey("pagination");
    }

    @Test
    void paginatedHasAnArrayOfDataAndPaginationBesideIt() throws Exception {
        Map<String, Schema> properties = properties("page");

        assertThat(properties.get("data").getType()).isEqualTo("array");
        assertThat(properties.get("data").getItems().get$ref()).isEqualTo("#/components/schemas/Client");
        assertThat(properties.get("pagination").getProperties()).containsKeys("hasNext", "hasPrevious", "nextCursor", "previousCursor");
        assertThat(properties.keySet()).containsSubsequence("data", "pagination", "path");
    }

    @Test
    void plainTypesAreWrittenInline() throws Exception {
        Map<String, Schema> properties = properties("names");

        assertThat(properties.get("data").getItems().get$ref()).isNull();
        assertThat(properties.get("data").getItems().getType()).isEqualTo("string");
    }
}
