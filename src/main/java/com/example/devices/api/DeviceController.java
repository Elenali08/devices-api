package com.example.devices.api;

import com.example.devices.application.BadRequestException;
import com.example.devices.application.DeviceService;
import com.example.devices.application.DeviceView;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/api/v1/devices", produces = MediaType.APPLICATION_JSON_VALUE)
public class DeviceController {
    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeviceView> create(@RequestBody JsonNode body) {
        DeviceView device = service.create(DeviceRequestParser.full(body));
        return ResponseEntity.created(URI.create("/api/v1/devices/" + device.id())).body(device);
    }

    @GetMapping("/{id}")
    public DeviceView get(@PathVariable long id) {
        return service.get(positiveId(id));
    }

    @GetMapping
    public List<DeviceView> list(@RequestParam(required = false) String brand,
                                 @RequestParam(required = false) String state) {
        return service.list(brand == null ? null : DeviceRequestParser.normalizeText("brand", brand),
                state == null ? null : DeviceRequestParser.parseState(state));
    }

    @PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public DeviceView replace(@PathVariable long id, @RequestBody JsonNode body) {
        return service.update(positiveId(id), DeviceRequestParser.full(body));
    }

    @PatchMapping(path = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, "application/merge-patch+json"})
    public DeviceView patch(@PathVariable long id, @RequestBody JsonNode body) {
        return service.update(positiveId(id), DeviceRequestParser.partial(body));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        service.delete(positiveId(id));
    }

    private static long positiveId(long id) {
        if (id <= 0) {
            throw new BadRequestException("Device ID must be positive.");
        }
        return id;
    }
}
