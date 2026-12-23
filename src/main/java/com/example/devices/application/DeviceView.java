package com.example.devices.application;

import com.example.devices.domain.Device;
import com.example.devices.domain.DeviceState;
import java.time.Instant;

public record DeviceView(long id, String name, String brand, DeviceState state, Instant creationTime) {
    public static DeviceView from(Device device) {
        return new DeviceView(device.getId(), device.getName(), device.getBrand(),
                device.getState(), device.getCreationTime());
    }
}
