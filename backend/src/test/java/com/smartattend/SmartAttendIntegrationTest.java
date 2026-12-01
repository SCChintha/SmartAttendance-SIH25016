package com.smartattend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattend.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
@TestPropertySource(properties = {
        "app.seed.dev-enabled=false",
        "spring.profiles.active=",
        "spring.config.import="
})
class SmartAttendIntegrationTest {

    @Container
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("smartattend_test")
            .withUsername("test")
            .withPassword("testpass")
            .withCommand("--log-bin-trust-function-creators=1");

    @DynamicPropertySource
    static void registerProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("app.security.admin-email", () -> "admin@test.edu");
        registry.add("app.security.admin-password", () -> "AdminPass123");
        registry.add("app.security.jwt-secret", () -> "integration-test-secret-key-at-least-32-bytes-long");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppProperties properties;

    @Test
    void fullAttendanceWorkflowAndAuthorization() throws Exception {
        // 1. Admin login
        String adminToken = login("admin@test.edu", "AdminPass123");

        // 2. Admin creates catalog entities
        long deptId = postAndId("/api/departments", adminToken, Map.of("code", "CSE", "name", "Computer Science"));
        LocalDate today = LocalDate.now(properties.getZoneId());
        long termId = postAndId("/api/terms", adminToken, Map.of(
                "name", "2026-27 ODD",
                "startDate", today.minusDays(7).toString(),
                "endDate", today.plusMonths(4).toString(),
                "current", true
        ));
        long sectionId = postAndId("/api/sections", adminToken, Map.of(
                "departmentId", deptId, "name", "A", "year", 2, "termId", termId));
        long subjectId = postAndId("/api/subjects", adminToken, Map.of(
                "code", "CS201", "name", "Algorithms", "departmentId", deptId, "credits", 4));
        long roomId = postAndId("/api/rooms", adminToken, Map.of(
                "name", "LH-101", "building", "Main", "geofenceRadiusM", 100));
        long offeringId = postAndId("/api/offerings", adminToken, Map.of(
                "subjectId", subjectId, "sectionId", sectionId, "termId", termId));

        // 3. Faculty signup + profile + mapping request
        String facToken = signup("fac1@test.edu", "FacultyPass1", "Prof. One", "FACULTY");
        mockMvc.perform(put("/api/profile/faculty")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "employeeId", "EMP01",
                                "departmentId", deptId,
                                "designation", "Professor",
                                "phone", "9999999999",
                                "offeringIds", List.of(offeringId)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        MvcResult facProfileRes = mockMvc.perform(get("/api/profile/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andReturn();
        long facultyProfileId = objectMapper.readTree(facProfileRes.getResponse().getContentAsString())
                .at("/facultyProfile/id").asLong();

        MvcResult mappingsRes = mockMvc.perform(get("/api/faculty/mappings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andReturn();
        long mappingId = objectMapper.readTree(mappingsRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // 4. Student signup + profile + enrollment
        String stuToken = signup("stu1@test.edu", "StudentPass1", "Student One", "STUDENT");
        mockMvc.perform(put("/api/profile/student")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "rollNumber", "23CS001",
                                "departmentId", deptId,
                                "sectionId", sectionId,
                                "year", 2,
                                "phone", "8888888888",
                                "offeringIds", List.of(offeringId)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Authorization checks: student cannot approve mappings or call faculty/admin endpoints
        mockMvc.perform(put("/api/admin/mappings/" + mappingId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/faculty/today")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuToken))
                .andExpect(status().isForbidden());

        // 5. Admin approves mapping and creates active timetable slot for current time
        mockMvc.perform(put("/api/admin/mappings/" + mappingId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        LocalTime nowLocal = LocalTime.now(properties.getZoneId()).withNano(0);
        LocalTime start = nowLocal.isBefore(LocalTime.of(23, 50))
                ? (nowLocal.isAfter(LocalTime.of(0, 2)) ? nowLocal.minusMinutes(2) : LocalTime.of(0, 0))
                : LocalTime.of(23, 45);
        LocalTime end = start.isBefore(LocalTime.of(23, 15)) ? start.plusMinutes(40) : LocalTime.of(23, 59, 59);

        mockMvc.perform(post("/api/admin/timetable-slots")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "offeringId", offeringId,
                                "facultyId", facultyProfileId,
                                "roomId", roomId,
                                "dayOfWeek", today.getDayOfWeek().getValue(),
                                "startTime", start.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                                "endTime", end.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                                "validFrom", today.minusDays(1).toString(),
                                "validTo", today.plusDays(30).toString()
                        ))))
                .andExpect(status().isCreated());

        // 6. Faculty fetches today's sessions and opens session
        MvcResult todayRes = mockMvc.perform(get("/api/faculty/today")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andReturn();
        long sessionId = objectMapper.readTree(todayRes.getResponse().getContentAsString()).get(0).get("id").asLong();

        // Another faculty cannot open this session
        String otherFacToken = signup("fac2@test.edu", "FacultyPass2", "Prof. Two", "FACULTY");
        mockMvc.perform(post("/api/faculty/sessions/" + sessionId + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherFacToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/faculty/sessions/" + sessionId + "/open")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // 7. Faculty gets QR token, student marks attendance
        MvcResult qrRes = mockMvc.perform(get("/api/faculty/sessions/" + sessionId + "/qr")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andReturn();
        String qrToken = objectMapper.readTree(qrRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/student/attendance/mark")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuToken)
                        .header(HttpHeaders.USER_AGENT, "JUnit-Browser")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "token", qrToken,
                                "deviceId", "device-uuid-001"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PRESENT"));

        // Duplicate mark rejected with ALREADY_MARKED
        mockMvc.perform(post("/api/student/attendance/mark")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + stuToken)
                        .header(HttpHeaders.USER_AGENT, "JUnit-Browser")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sessionId", sessionId,
                                "token", qrToken,
                                "deviceId", "device-uuid-001"
                        ))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_MARKED"));

        // 8. Faculty closes session and admin verifies audit chain
        mockMvc.perform(post("/api/faculty/sessions/" + sessionId + "/close")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + facToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        MvcResult verifyRes = mockMvc.perform(get("/api/admin/audit/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andReturn();
        JsonNode verifyJson = objectMapper.readTree(verifyRes.getResponse().getContentAsString());
        assertThat(verifyJson.get("totalRecords").asLong()).isGreaterThan(0);
    }

    private String signup(String email, String password, String fullName, String role) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password,
                                "fullName", fullName,
                                "role", role
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private String login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private long postAndId(String path, String token, Map<String, Object> body) throws Exception {
        MvcResult res = mockMvc.perform(post(path)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }
}
