package com.example.devices;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:file:./target/scaffold-test/devices;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class DevicesApplicationTest {
    @Test
    void contextLoads() {
        // Verifies the application and its configured datasource can start.
    }
}
