package com.example.devices.api;

import com.example.devices.application.BadRequestException;
import com.example.devices.application.DeviceChange;
import com.example.devices.domain.DeviceState;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;

final class DeviceRequestParser {
    private static final Set<String> FIELDS = Set.of("name", "brand", "state");

    private DeviceRequestParser() {}

    static DeviceChange full(JsonNode body) {
        checkObject(body);
        if (!body.has("name") || !body.has("brand") || !body.has("state")) {
            throw new BadRequestException("name, brand and state are required.");
        }
        return parse(body);
    }

    static DeviceChange partial(JsonNode body) {
        checkObject(body);
        if (body.isEmpty()) {
            throw new BadRequestException("Provide at least one field to update.");
        }
        return parse(body);
    }

    private static void checkObject(JsonNode body) {
        if (body == null || !body.isObject()) {
            throw new BadRequestException("Request body must be a JSON object.");
        }
        body.fieldNames().forEachRemaining(field -> {
            if (!FIELDS.contains(field)) {
                throw new BadRequestException("Unsupported or read-only field: " + field);
            }
        });
    }

    private static DeviceChange parse(JsonNode body) {
        // A missing PATCH member leaves the field unchanged; explicit null is invalid.
        return new DeviceChange(
                body.has("name") ? checkedText("name", body.get("name")) : null,
                body.has("brand") ? checkedText("brand", body.get("brand")) : null,
                body.has("state") ? parseState(checkedString("state", body.get("state"))) : null);
    }

    private static String checkedString(String field, JsonNode value) {
        if (!value.isTextual()) {
            throw new BadRequestException(field + " must be a string.");
        }
        return value.textValue();
    }

    private static String checkedText(String field, JsonNode value) {
        return normalizeText(field, checkedString(field, value));
    }

    static String normalizeText(String field, String value) {
        String normalized = value.strip();
        if (normalized.isEmpty() || normalized.length() > 120 || normalized.indexOf(0) >= 0) {
            throw new BadRequestException(field + " must contain 1 to 120 characters and no NUL.");
        }
        return normalized;
    }

    static DeviceState parseState(String value) {
        try {
            return DeviceState.fromWireValue(value);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
    }
}
