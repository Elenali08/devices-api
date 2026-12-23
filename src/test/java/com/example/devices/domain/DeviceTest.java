package com.example.devices.domain;

import static org.assertj.core.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class DeviceTest {
    private static final Instant CREATED = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void availableDeviceCanChangeAllMutableProperties() {
        Device device = new Device("Phone", "Acme", DeviceState.AVAILABLE, CREATED);
        device.update("Tablet", "Other", DeviceState.IN_USE);
        assertThat(device.getName()).isEqualTo("Tablet");
        assertThat(device.getBrand()).isEqualTo("Other");
        assertThat(device.getState()).isEqualTo(DeviceState.IN_USE);
        assertThat(device.getCreationTime()).isEqualTo(CREATED);
    }

    @Test
    void inUseDeviceCanChangeOnlyState() {
        Device device = new Device("Phone", "Acme", DeviceState.IN_USE, CREATED);
        assertThatThrownBy(() -> device.update("New", "Acme", DeviceState.AVAILABLE))
                .isInstanceOf(DeviceConflictException.class);
        assertThatThrownBy(() -> device.update("Phone", "New", DeviceState.IN_USE))
                .isInstanceOf(DeviceConflictException.class);
        assertThat(device.getState()).isEqualTo(DeviceState.IN_USE);
        assertThat(device.getName()).isEqualTo("Phone");
        assertThat(device.getBrand()).isEqualTo("Acme");

        device.update("Phone", "Acme", DeviceState.INACTIVE);
        device.update("New", "Other", DeviceState.AVAILABLE);
        assertThat(device.getName()).isEqualTo("New");
        assertThat(device.getCreationTime()).isEqualTo(CREATED);
    }

    @Test
    void deletionIsBlockedOnlyWhileInUse() {
        Device device = new Device("Phone", "Acme", DeviceState.IN_USE, CREATED);
        assertThatThrownBy(device::ensureDeletable).isInstanceOf(DeviceConflictException.class);
        device.update("Phone", "Acme", DeviceState.AVAILABLE);
        assertThatCode(device::ensureDeletable).doesNotThrowAnyException();
        device.update("Phone", "Acme", DeviceState.INACTIVE);
        assertThatCode(device::ensureDeletable).doesNotThrowAnyException();
    }

    @Test
    void stateWireValuesAreExplicit() {
        for (DeviceState state : DeviceState.values()) {
            assertThat(DeviceState.fromWireValue(state.wireValue())).isSameAs(state);
        }
        assertThatThrownBy(() -> DeviceState.fromWireValue("unknown"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
