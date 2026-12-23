package com.example.devices.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.devices.persistence.DeviceRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DeviceApiIntegrationTest {
    private static final String BASE = "/api/v1/devices";
    private static final String TEST_DB = System.getenv("TEST_DB_URL");
    private static final String H2_URL = TEST_DB == null ? fileDatabaseUrl() : null;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired DeviceRepository repository;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> TEST_DB == null ? H2_URL : TEST_DB);
        registry.add("spring.datasource.username",
                () -> TEST_DB == null ? "sa" : System.getenv().getOrDefault("TEST_DB_USER", "devices"));
        registry.add("spring.datasource.password",
                () -> TEST_DB == null ? "" : System.getenv().getOrDefault("TEST_DB_PASSWORD", "devices"));
    }

    private static String fileDatabaseUrl() {
        try {
            var directory = Files.createTempDirectory("devices-api-test-");
            directory.toFile().deleteOnExit();
            directory.resolve("devices.mv.db").toFile().deleteOnExit();
            directory.resolve("devices.trace.db").toFile().deleteOnExit();
            return "jdbc:h2:file:" + directory.resolve("devices").toAbsolutePath() + ";MODE=PostgreSQL";
        } catch (IOException ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    @BeforeEach
    void clearDatabase() {
        repository.deleteAll();
    }

    @Test
    void createAndFetchPersistedDevice() throws Exception {
        JsonNode created = create("Phone", "Acme", "available");
        long id = created.get("id").asLong();
        assertThat(id).isPositive();
        assertThat(Instant.parse(created.get("creationTime").asText())).isBeforeOrEqualTo(Instant.now());
        assertThat(repository.findById(id)).isPresent();

        mvc.perform(get(BASE + "/{id}", id))
                .andExpect(status().isOk())
                .andExpect(content().json(created.toString()))
                .andExpect(jsonPath("$.state").value("available"));
    }

    @Test
    void listAndFilterByBrandStateAndBoth() throws Exception {
        long first = create("Phone", "Acme", "available").get("id").asLong();
        long second = create("Tablet", "Acme", "inactive").get("id").asLong();
        long third = create("Router", "Other", "available").get("id").asLong();

        mvc.perform(get(BASE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[2].id").value(third));
        mvc.perform(get(BASE).param("brand", "Acme")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value(second));
        mvc.perform(get(BASE).param("state", "available")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value(third));
        mvc.perform(get(BASE).param("brand", "Acme").param("state", "inactive"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(second));
        mvc.perform(get(BASE).param("brand", "Missing")).andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get(BASE).param("brand", "acme")).andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void fullAndPartialUpdatesPreserveCreationTime() throws Exception {
        JsonNode created = create("Phone", "Acme", "available");
        long id = created.get("id").asLong();
        String time = created.get("creationTime").asText();

        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(payload("Tablet", "Other", "inactive")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Tablet"))
                .andExpect(jsonPath("$.brand").value("Other"))
                .andExpect(jsonPath("$.state").value("inactive"))
                .andExpect(jsonPath("$.creationTime").value(time));

        mvc.perform(patch(BASE + "/{id}", id).contentType("application/merge-patch+json")
                        .content("{\"name\":\"Router\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Router"))
                .andExpect(jsonPath("$.brand").value("Other"))
                .andExpect(jsonPath("$.state").value("inactive"))
                .andExpect(jsonPath("$.creationTime").value(time));
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Router"))
                .andExpect(jsonPath("$.creationTime").value(time));
    }

    @Test
    void inUseRulesApplyBeforeAnyStateTransitionAndRejectAtomically() throws Exception {
        JsonNode created = create("Phone", "Acme", "in-use");
        long id = created.get("id").asLong();
        mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\",\"state\":\"available\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"brand\":\"Other\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(payload("New", "Acme", "inactive")))
                .andExpect(status().isConflict());
        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isConflict());
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isOk())
                .andExpect(content().json(created.toString()));

        // A state-only update is allowed. Renaming/deleting now becomes possible.
        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(payload("Phone", "Acme", "inactive")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.state").value("inactive"));
        mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\",\"brand\":\"Other\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("New"));
        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isNotFound());
    }

    @Test
    void availableDeviceCanBeDeleted() throws Exception {
        long id = create("Phone", "Acme", "available").get("id").asLong();
        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertThat(repository.findById(id)).isEmpty();
    }

    @Test
    void missingResourceReturnsNotFoundForAllItemOperations() throws Exception {
        long id = Long.MAX_VALUE;
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content(payload("New", "Acme", "available")))
                .andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"New\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/{id}", id)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "[]",
            "{\"name\":\"Phone\",\"brand\":\"Acme\"}",
            "{\"name\":\" \",\"brand\":\"Acme\",\"state\":\"available\"}",
            "{\"name\":\"Phone\",\"brand\":null,\"state\":\"available\"}",
            "{\"name\":42,\"brand\":\"Acme\",\"state\":\"available\"}",
            "{\"name\":\"Phone\",\"brand\":\"Acme\",\"state\":\"busy\"}",
            "{\"name\":\"Phone\",\"brand\":\"Acme\",\"state\":\"available\",\"id\":1}",
            "{\"name\":\"Phone\",\"brand\":\"Acme\",\"state\":\"available\",\"creationTime\":\"2025-01-01T00:00:00Z\"}",
            "{\"name\":\"Phone\",\"name\":\"Other\",\"brand\":\"Acme\",\"state\":\"available\"}",
            "{"
    })
    void invalidCreateIsRejected(String body) throws Exception {
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        assertThat(repository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "{\"name\":null}",
            "{\"brand\":\"   \"}",
            "{\"state\":\"IN_USE\"}",
            "{\"creationTime\":\"2025-01-01T00:00:00Z\"}",
            "{\"id\":5}",
            "{\"unknown\":true}",
            "{\"name\":false}"
    })
    void invalidPatchDoesNotChangeStoredDevice(String body) throws Exception {
        JsonNode created = create("Phone", "Acme", "available");
        long id = created.get("id").asLong();
        mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isOk())
                .andExpect(content().json(created.toString()));
    }

    @Test
    void putRequiresAllMutableProperties() throws Exception {
        JsonNode created = create("Phone", "Acme", "available");
        long id = created.get("id").asLong();
        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\":\"inactive\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Phone\",\"brand\":\"Acme\",\"state\":\"inactive\",\"creationTime\":\"2025-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(BASE + "/{id}", id)).andExpect(content().json(created.toString()));
    }

    @Test
    void filterAndIdValidation() throws Exception {
        mvc.perform(get(BASE).param("state", "unknown")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("brand", " ")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE + "/invalid")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE + "/0")).andExpect(status().isBadRequest());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(payload("a".repeat(121), "Acme", "available")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void noLostFieldsWhenConcurrentPatchesModifyDifferentProperties() throws Exception {
        long id = create("Phone", "Acme", "available").get("id").asLong();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var rename = executor.submit(() -> {
                start.await();
                return mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"Tablet\"}"))
                        .andReturn().getResponse().getStatus();
            });
            var rebrand = executor.submit(() -> {
                start.await();
                return mvc.perform(patch(BASE + "/{id}", id).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"brand\":\"Other\"}"))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            assertThat(rename.get(15, TimeUnit.SECONDS)).isEqualTo(200);
            assertThat(rebrand.get(15, TimeUnit.SECONDS)).isEqualTo(200);
        }
        mvc.perform(get(BASE + "/{id}", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tablet"))
                .andExpect(jsonPath("$.brand").value("Other"));
    }

    @Test
    void healthEndpointIsAvailable() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private JsonNode create(String name, String brand, String state) throws Exception {
        var result = mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content(payload(name, brand, state)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.brand").value(brand))
                .andExpect(jsonPath("$.state").value(state))
                .andReturn();
        JsonNode body = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(result.getResponse().getHeader("Location"))
                .isEqualTo(BASE + "/" + body.get("id").asLong());
        return body;
    }

    private String payload(String name, String brand, String state) {
        return mapper.createObjectNode().put("name", name).put("brand", brand).put("state", state).toString();
    }
}
