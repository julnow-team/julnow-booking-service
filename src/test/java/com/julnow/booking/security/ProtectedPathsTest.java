package com.julnow.booking.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

// Booking has no public endpoints: every /api path needs login
@SpringBootTest
@AutoConfigureMockMvc
@Import(ProtectedPathsTest.TestBookingController.class)
class ProtectedPathsTest {

    // Only for this test, until the real booking endpoints exist
    @RestController
    static class TestBookingController {

        @GetMapping("/api/bookings")
        String list() {
            return "list";
        }

        @GetMapping("/api/bookings/{id}")
        String detail(@PathVariable String id) {
            return id;
        }

        @PostMapping("/api/bookings")
        String create() {
            return "created";
        }

        @GetMapping("/api/admin/bookings/stats")
        String stats() {
            return "stats";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthIsOpen() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mockMvc.perform(garbageHeaders(get("/actuator/health")).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                .andExpect(status().isOk());
    }

    @Test
    void apiPathsNeedLogin() throws Exception {
        for (MockHttpServletRequestBuilder request : apiRequests()) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    // Fails closed: bad headers or a bad token never give a login
    @Test
    void apiPathsNeedLoginWithGarbageHeaders() throws Exception {
        for (MockHttpServletRequestBuilder request : apiRequests()) {
            mockMvc.perform(garbageHeaders(request).header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                    .andExpect(status().isUnauthorized());
        }
        for (MockHttpServletRequestBuilder request : apiRequests()) {
            mockMvc.perform(request
                            .header("X-User-Id", "abc")
                            .header("X-User-Role", "ADMIN")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer garbage"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void bookingsOpenAfterLogin() throws Exception {
        mockMvc.perform(get("/api/bookings").header("X-User-Id", "7").header("X-User-Role", "TENANT"))
                .andExpect(status().isOk())
                .andExpect(content().string("list"));
    }

    @Test
    void adminBookingsNeedAdminRole() throws Exception {
        mockMvc.perform(get("/api/admin/bookings/stats").header("X-User-Id", "7").header("X-User-Role", "TENANT"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(get("/api/admin/bookings/stats").header("X-User-Id", "1").header("X-User-Role", "ADMIN"))
                .andExpect(status().isOk());
    }

    // The listing public paths are not public here, and neither is a path with no endpoint
    private static List<MockHttpServletRequestBuilder> apiRequests() {
        return List.of(
                get("/api/bookings"),
                get("/api/bookings/12"),
                post("/api/bookings"),
                get("/api/admin/bookings/stats"),
                get("/api/categories"),
                get("/api/listings"),
                get("/api/listings/12"),
                get("/api/unknown"));
    }

    private static MockHttpServletRequestBuilder garbageHeaders(MockHttpServletRequestBuilder request) {
        return request
                .header("X-User-Id", "-1")
                .header("X-User-Role", " ")
                .header("X-User-Permissions", ",,");
    }
}
