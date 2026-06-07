package com.flashticket.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(properties = {
        "flashticket.jwt.secret=security-test-secret-32-chars-minimum",
        "flashticket.jwt.ttl=PT1H",
        "management.endpoints.web.exposure.include=health,info,metrics",
        "management.health.rabbit.enabled=false",
        "management.health.redis.enabled=false"
})
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Test
    void actuatorHealthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void actuatorInfoRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void actuatorInfoAllowsAdmin() throws Exception {
        mockMvc.perform(get("/actuator/info")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(Role.ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void malformedBearerDoesNotAuthenticateProtectedApi() throws Exception {
        mockMvc.perform(get("/api/probe")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminApiRejectsRegularUser() throws Exception {
        mockMvc.perform(get("/api/admin/probe")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(Role.USER)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminApiAllowsAdmin() throws Exception {
        mockMvc.perform(get("/api/admin/probe")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(content().string("admin"));
    }

    @Test
    void authenticatedApiAllowsValidUserToken() throws Exception {
        mockMvc.perform(get("/api/probe")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(Role.USER)))
                .andExpect(status().isOk())
                .andExpect(content().string("api"));
    }

    @Test
    void authenticatedApiRejectsMissingToken() throws Exception {
        mockMvc.perform(get("/api/probe"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authApiIsPublic() throws Exception {
        mockMvc.perform(get("/api/auth/probe"))
                .andExpect(status().isOk())
                .andExpect(content().string("auth"));
    }

    @Test
    void tripQueryApiIsPublicForGetRequests() throws Exception {
        mockMvc.perform(get("/api/trips/probe"))
                .andExpect(status().isOk())
                .andExpect(content().string("trip"));
    }

    private String bearerToken(Role role) {
        User user = new User("security-" + role.name().toLowerCase(), "hash", role, true, Instant.now());
        return "Bearer " + jwtService.issueToken(user);
    }

    @TestConfiguration
    static class TestEndpoints {

        @Bean
        ProbeController probeController() {
            return new ProbeController();
        }
    }

    @RestController
    static class ProbeController {

        @GetMapping("/api/probe")
        String api() {
            return "api";
        }

        @GetMapping("/api/auth/probe")
        String auth() {
            return "auth";
        }

        @GetMapping("/api/trips/probe")
        String trip() {
            return "trip";
        }

        @GetMapping("/api/admin/probe")
        String admin() {
            return "admin";
        }
    }
}
