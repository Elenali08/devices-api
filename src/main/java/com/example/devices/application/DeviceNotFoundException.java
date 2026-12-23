package com.example.devices.application;

public class DeviceNotFoundException extends RuntimeException {
    public DeviceNotFoundException(long id) {
        super("Device " + id + " was not found.");
    }
}
