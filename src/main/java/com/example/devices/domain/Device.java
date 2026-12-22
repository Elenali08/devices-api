package com.example.devices.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "devices")
public class Device {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 120)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeviceState state;

    @Column(name = "creation_time", nullable = false, updatable = false)
    private Instant creationTime;

    protected Device() {
        // Required by JPA.
    }

    public Device(String name, String brand, DeviceState state, Instant creationTime) {
        this.name = Objects.requireNonNull(name);
        this.brand = Objects.requireNonNull(brand);
        this.state = Objects.requireNonNull(state);
        this.creationTime = Objects.requireNonNull(creationTime);
    }

    public void update(String name, String brand, DeviceState state) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(brand);
        Objects.requireNonNull(state);
        // Check the persisted state before applying ANY changes, including a state transition.
        if (this.state == DeviceState.IN_USE
                && (!this.name.equals(name) || !this.brand.equals(brand))) {
            throw new DeviceConflictException("Name and brand cannot change while the device is in use.");
        }
        this.name = name;
        this.brand = brand;
        this.state = state;
    }

    public void ensureDeletable() {
        if (state == DeviceState.IN_USE) {
            throw new DeviceConflictException("An in-use device cannot be deleted.");
        }
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getBrand() { return brand; }
    public DeviceState getState() { return state; }
    public Instant getCreationTime() { return creationTime; }
}
