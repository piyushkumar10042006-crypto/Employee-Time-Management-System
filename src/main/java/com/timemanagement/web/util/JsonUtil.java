package com.timemanagement.web.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.timemanagement.web.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;

/**
 * Utility for JSON serialization, deserialization, and standard HTTP response rendering.
 */
public final class JsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    static {
        MAPPER.registerModule(new JavaTimeModule());
        MAPPER.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    private JsonUtil() {
    }

    public static ObjectMapper getMapper() {
        return MAPPER;
    }

    /**
     * Parses the JSON request body into the specified class.
     */
    public static <T> T readJson(HttpServletRequest request, Class<T> targetClass) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        String payload = sb.toString().trim();
        if (payload.isEmpty()) {
            return null;
        }
        return MAPPER.readValue(payload, targetClass);
    }

    /**
     * Converts any object to a JSON string.
     */
    public static String toJson(Object obj) throws JsonProcessingException {
        return MAPPER.writeValueAsString(obj);
    }

    /**
     * Writes a standardized success response.
     */
    public static void sendSuccess(HttpServletResponse response, int statusCode, String message, Object data)
            throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(statusCode);
        ApiResponse<Object> body = ApiResponse.ok(message, data);
        MAPPER.writeValue(response.getWriter(), body);
    }

    /**
     * Writes a standardized error response.
     */
    public static void sendError(HttpServletResponse response, int statusCode, String errorMessage)
            throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(statusCode);
        ApiResponse<Void> body = ApiResponse.fail(errorMessage);
        MAPPER.writeValue(response.getWriter(), body);
    }
}
