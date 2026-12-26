package com.ecommerce.controllers.common;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Fills a request DTO (a record) from the request: from the JSON body if the Content-Type is application/json,
 * otherwise from the form or query parameters, so pages and JSON clients share one DTO.
 *
 * <p>Only the record's own components are read, so a field a client may not send is simply not in the DTO.
 * A component razorpayOrderId also accepts the name razorpay_order_id. A missing value, or one of the wrong
 * type, becomes null; the services decide what is required.</p>
 */
public final class RequestReader {

    private static final int MAX_BODY = 256 * 1024;
    private static final String JSON_BODY = RequestReader.class.getName() + ".jsonBody";

    private RequestReader() {
    }

    public static boolean hasJsonBody(HttpServletRequest request) {
        String contentType = request.getContentType();
        return contentType != null && contentType.toLowerCase().startsWith("application/json");
    }

    /** May be called several times for one request, e.g. for the action first and then the action's own DTO. */
    public static <T extends Record> T read(HttpServletRequest request, Class<T> type) throws IOException {
        JSONObject json = null;
        if (hasJsonBody(request)) {
            json = jsonBody(request);
        }
        RecordComponent[] components = type.getRecordComponents();
        Object[] values = new Object[components.length];
        for (int _index = 0; _index < components.length; _index++) {
            List<String> texts = texts(request, json, components[_index].getName());
            values[_index] = convert(texts, components[_index]);
        }
        try {
            Class<?>[] parameterTypes = Arrays.stream(components).map(RecordComponent::getType).toArray(Class<?>[]::new);
            return type.getDeclaredConstructor(parameterTypes).newInstance(values);
        } catch (ReflectiveOperationException _exception) {
            throw new IllegalStateException("Could not create " + type.getSimpleName(), _exception);
        }
    }

    /** The body, read once and then kept with the request. */
    private static JSONObject jsonBody(HttpServletRequest request) throws IOException {
        JSONObject json = (JSONObject) request.getAttribute(JSON_BODY);
        if (json != null) {
            return json;
        }
        byte[] body;
        try (InputStream input = request.getInputStream()) {
            body = input.readNBytes(MAX_BODY + 1);
        }
        if (body.length > MAX_BODY) {
            throw new BadRequestException("The request is too large.");
        }
        try {
            json = new JSONObject(new String(body, StandardCharsets.UTF_8));
        } catch (JSONException _exception) {
            throw new BadRequestException("The request body is not a valid JSON object.");
        }
        request.setAttribute(JSON_BODY, json);
        return json;
    }

    /** The values sent under this name (or its snake_case form); empty if there are none. */
    private static List<String> texts(HttpServletRequest request, JSONObject json, String name) {
        String snakeName = name.replaceAll("([A-Z])", "_$1").toLowerCase();
        if (json == null) {
            String[] parameters = request.getParameterValues(name);
            if (parameters == null) {
                parameters = request.getParameterValues(snakeName);
            }
            if (parameters == null) {
                return List.of();
            }
            return List.of(parameters);
        }
        Object value = json.opt(name);
        if (value == null) {
            value = json.opt(snakeName);
        }
        List<String> texts = new ArrayList<>();
        if (value instanceof JSONArray _array) {
            for (Object _element : _array) {
                addText(texts, _element);
            }
        } else {
            addText(texts, value);
        }
        return texts;
    }

    private static void addText(List<String> texts, Object value) {
        if (value instanceof String || value instanceof Number || value instanceof Boolean) {
            texts.add(value.toString());
        }
    }

    private static Object convert(List<String> texts, RecordComponent component) {
        Class<?> type = component.getType();
        if (type == List.class) {
            Object elementType = ((ParameterizedType) component.getGenericType()).getActualTypeArguments()[0];
            if (elementType != String.class) {
                throw new IllegalStateException("Unsupported list in request DTO: " + component);
            }
            return texts;
        }
        if (texts.isEmpty()) {
            return null;
        }
        String text = texts.get(0);
        if (type == String.class) {
            return text;
        }
        try {
            if (type == Long.class) {
                return Long.valueOf(text);
            }
            if (type == Integer.class) {
                return Integer.valueOf(text);
            }
            if (type == Boolean.class) {
                return Boolean.valueOf(text);
            }
            if (type.isEnum()) {
                return enumValue(type, text);
            }
        } catch (NumberFormatException _exception) {
            return null;
        }
        throw new IllegalStateException("Unsupported type in request DTO: " + component);
    }

    private static Object enumValue(Class<?> type, String text) {
        for (Object _constant : type.getEnumConstants()) {
            if (((Enum<?>) _constant).name().equals(text)) {
                return _constant;
            }
        }
        return null;
    }
}
