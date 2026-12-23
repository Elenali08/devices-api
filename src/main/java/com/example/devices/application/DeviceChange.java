package com.example.devices.application;

import com.example.devices.domain.DeviceState;

/**
 * Null values mean "not supplied" in a partial update. Full requests have all fields.
 * The HTTP boundary rejects explicit nulls and validates supplied values.
 */
public record DeviceChange(String name, String brand, DeviceState state) {}
