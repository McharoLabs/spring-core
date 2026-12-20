package com.mcharolabs.core.openapi;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.BooleanSchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.web.method.HandlerMethod;

/**
 * Rewrites the {@code 200} response schema of methods annotated with {@link ResponseWrapper}.
 *
 * @author godfrey.steven
 * @since 0.1.0
 */
public class ResponseWrapperCustomizer implements OperationCustomizer {

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        ResponseWrapper wrapper = handlerMethod.getMethodAnnotation(ResponseWrapper.class);
        if (wrapper == null) {
            return operation;
        }
        if (operation.getResponses() == null) {
            operation.setResponses(new ApiResponses());
        }
        operation.getResponses().addApiResponse("200", new ApiResponse()
                .description("Success")
                .content(new Content().addMediaType("application/json",
                        new MediaType().schema(envelope(wrapper)))));
        return operation;
    }

    private static Schema<?> dataSchema(ResponseWrapper wrapper) {
        if (wrapper.model() == Void.class) {
            return new ObjectSchema().nullable(true);
        }
        Schema<?> model = new Schema<>().$ref("#/components/schemas/" + wrapper.model().getSimpleName());
        return wrapper.isArray() || wrapper.paginated() ? new ArraySchema().items(model) : model;
    }

    private static Schema<?> pagination() {
        return new ObjectSchema()
                .addProperty("hasNext", new BooleanSchema().example(true))
                .addProperty("hasPrevious", new BooleanSchema().example(false))
                .addProperty("nextCursor", new StringSchema().nullable(true).description("Pass as cursor with direction=NEXT"))
                .addProperty("previousCursor", new StringSchema().nullable(true).description("Pass as cursor with direction=PREVIOUS"));
    }

    private static Schema<?> envelope(ResponseWrapper wrapper) {
        Schema<?> envelope = new ObjectSchema()
                .addProperty("timestamp", new StringSchema().example("2026-06-16T19:30:00Z"))
                .addProperty("status", new IntegerSchema().example(200))
                .addProperty("success", new BooleanSchema().example(true))
                .addProperty("message", new StringSchema().example("Request completed successfully"))
                .addProperty("error", new StringSchema().nullable(true))
                .addProperty("errors", new ObjectSchema().nullable(true))
                .addProperty("data", dataSchema(wrapper));
        if (wrapper.paginated()) {
            envelope.addProperty("pagination", pagination());
        }
        return envelope.addProperty("path", new StringSchema().example("/api/v1/clients"));
    }
}
