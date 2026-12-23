package com.example.devices.application;

import com.example.devices.domain.Device;
import com.example.devices.domain.DeviceState;
import com.example.devices.persistence.DeviceRepository;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DeviceService {
    private final DeviceRepository repository;
    private final Clock clock;

    public DeviceService(DeviceRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public DeviceView create(DeviceChange request) {
        // Match database precision so POST and subsequent GET return the same timestamp.
        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var device = new Device(request.name(), request.brand(), request.state(), now);
        return DeviceView.from(repository.save(device));
    }

    public DeviceView get(long id) {
        return DeviceView.from(repository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException(id)));
    }

    public List<DeviceView> list(String brand, DeviceState state) {
        List<Device> devices;
        if (brand != null && state != null) {
            devices = repository.findByBrandAndStateOrderByIdAsc(brand, state);
        } else if (brand != null) {
            devices = repository.findByBrandOrderByIdAsc(brand);
        } else if (state != null) {
            devices = repository.findByStateOrderByIdAsc(state);
        } else {
            devices = repository.findAllByOrderByIdAsc();
        }
        return devices.stream().map(DeviceView::from).toList();
    }

    @Transactional
    public DeviceView update(long id, DeviceChange change) {
        Device device = findForUpdate(id);
        device.update(
                change.name() == null ? device.getName() : change.name(),
                change.brand() == null ? device.getBrand() : change.brand(),
                change.state() == null ? device.getState() : change.state());
        // Managed entity: JPA flushes the changes on successful transaction commit.
        return DeviceView.from(device);
    }

    @Transactional
    public void delete(long id) {
        Device device = findForUpdate(id);
        device.ensureDeletable();
        repository.delete(device);
    }

    private Device findForUpdate(long id) {
        // Serialize competing modifications and deletes for the same device.
        return repository.findForUpdate(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }
}
