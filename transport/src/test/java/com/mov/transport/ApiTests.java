package com.mov.transport;

import com.mov.transport.config.JwtUtil;
import com.mov.transport.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    String admin;

    @BeforeEach
    void logInAsAdmin() throws Exception {
        admin = login("admin@example.com", "admin-password", "ADMIN");
    }

    ResultActions send(HttpMethod method, String path, String token, String body) throws Exception {
        var request = request(method, path).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(token == null ? request : request.header("Authorization", "Bearer " + token));
    }

    ResultActions post(String path, String token, String body) throws Exception {
        return send(HttpMethod.POST, path, token, body);
    }

    ResultActions get(String path, String token) throws Exception {
        return send(HttpMethod.GET, path, token, "");
    }

    String login(String email, String password, String role) throws Exception {
        return post("/login", null, """
                {"email":"%s","password":"%s","role":"%s"}""".formatted(email, password, role))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    String newUser(String email, String role) throws Exception {
        post("/admin/createUser", admin, """
                {"email":"%s","password":"long-enough","role":"%s"}""".formatted(email, role))
                .andExpect(status().isCreated());
        return login(email, "long-enough", role);
    }

    String newRoute() throws Exception {
        String json = post("/admin/createRoute", admin, "{\"routeName\":\"North\"}")
                .andExpect(jsonPath("$.routeName").value("North"))
                .andReturn().getResponse().getContentAsString();
        String code = json.replaceAll(".*\"routeCode\":\"([^\"]+)\".*", "$1");
        send(HttpMethod.PUT, "/admin/updateRoutePosition", admin, """
                {"routeCode":"%s","startLat":"28.6","startLng":"77.2","endLat":"28.7","endLng":"77.2"}"""
                .formatted(code)).andExpect(status().isOk());
        return code;
    }

    void assign(String email, String route) throws Exception {
        post("/admin/assignRoute", admin, """
                {"email":"%s","routeCode":"%s"}""".formatted(email, route)).andExpect(status().isOk());
    }

    String position(String route) {
        return "{\"routeCode\":\"%s\",\"latitude\":28.65,\"longitude\":77.2}".formatted(route);
    }

    @Test
    void signingUpAsAdminOnlyCreatesAStudent() throws Exception {
        post("/register", null, "{\"email\":\"eve@example.com\",\"password\":\"long-enough\",\"role\":\"ADMIN\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void passwordsAreHashedAndNeverReturned() throws Exception {
        newUser("sam@example.com", "STUDENT");
        assertThat(users.findByEmail("sam@example.com").getPassword()).startsWith("$2");
        get("/admin/allUsers", admin).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("$2"))));
    }

    @Test
    void badRegistrationsAreRefused() throws Exception {
        post("/register", null, "{\"email\":\"a@example.com\",\"password\":\"short\"}").andExpect(status().isBadRequest());
        post("/register", null, "{\"email\":\"nope\",\"password\":\"long-enough\"}").andExpect(status().isBadRequest());
        post("/register", null, "{\"email\":\"ADMIN@example.com\",\"password\":\"long-enough\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordAndUnknownUserLookTheSame() throws Exception {
        for (String email : new String[]{"admin@example.com", "ghost@example.com"}) {
            post("/login", null, "{\"email\":\"%s\",\"password\":\"wrong\",\"role\":\"ADMIN\"}".formatted(email))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void forgedAndMissingTokensGet401() throws Exception {
        String forged = new JwtUtil("another-secret-that-is-long-enough-to-use").generateToken("admin@example.com", "ADMIN");
        for (String token : new String[]{null, "garbage", forged}) {
            get("/admin/allUsers", token).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void rolesCannotUseEachOthersEndpoints() throws Exception {
        String student = newUser("sam@example.com", "STUDENT");
        String driver = newUser("dee@example.com", "DRIVER");
        get("/admin/allUsers", student).andExpect(status().isForbidden());
        get("/admin/allUsers", driver).andExpect(status().isForbidden());
        post("/driver/startTrip", student, "").andExpect(status().isForbidden());
        post("/admin/createUser", driver, "{}").andExpect(status().isForbidden());
    }

    @Test
    void driversCanOnlyMoveTheirOwnBus() throws Exception {
        String mine = newRoute();
        String other = newRoute();
        String driver = newUser("dee@example.com", "DRIVER");
        post("/driver/updateLocation", driver, position(mine)).andExpect(status().isForbidden());
        assign("dee@example.com", mine);
        post("/driver/updateLocation", driver, position(mine)).andExpect(status().isOk());
        post("/driver/updateLocation", driver, position(other)).andExpect(status().isForbidden());
        post("/driver/updateLocation", driver, "{\"routeCode\":\"%s\",\"latitude\":999,\"longitude\":0}".formatted(mine))
                .andExpect(status().isBadRequest());
    }

    @Test
    void studentFollowsTheirBusFromStartToFinish() throws Exception {
        String route = newRoute();
        String driver = newUser("dee@example.com", "DRIVER");
        String student = newUser("sam@example.com", "STUDENT");
        assign("dee@example.com", route);

        get("/student/eta/" + route, student).andExpect(status().isForbidden());
        post("/student/joinRoute", student, "{\"routeCode\":\"NOPE\"}").andExpect(status().isNotFound());
        String join = "{\"routeCode\":\"%s\"}".formatted(route);
        post("/student/joinRoute", student, join).andExpect(status().isOk());
        post("/student/joinRoute", student, join).andExpect(status().isOk());
        get("/student/eta/" + route, student).andExpect(jsonPath("$.minutes").doesNotExist());

        post("/driver/startTrip", driver, "").andExpect(status().isOk());
        post("/driver/updateLocation", driver, position(route)).andExpect(status().isOk());
        get("/student/eta/" + route, student).andExpect(jsonPath("$.minutes").isNumber());
        get("/student/routeDetails/" + route, student)
                .andExpect(jsonPath("$.studentCount").value(1))
                .andExpect(jsonPath("$.driverEmail").value("dee@example.com"));

        post("/driver/endTrip", driver, "").andExpect(status().isOk());
        get("/student/routeDetails/" + route, student)
                .andExpect(jsonPath("$.driverEmail").value("No active driver"));
    }

    @Test
    void impossibleCoordinatesAreRefused() throws Exception {
        String route = newRoute();
        for (String bad : new String[]{"abc", "91", "NaN"}) {
            send(HttpMethod.PUT, "/admin/updateRoutePosition", admin, """
                    {"routeCode":"%s","startLat":"%s","startLng":"0","endLat":"0","endLng":"0"}"""
                    .formatted(route, bad)).andExpect(status().isBadRequest());
        }
    }

    @Test
    void repeatedWrongPasswordsAreBlocked() throws Exception {
        String body = "{\"email\":\"%s\",\"password\":\"%s\",\"role\":\"ADMIN\"}";
        for (int i = 0; i < 10; i++) {
            post("/login", null, body.formatted("target@example.com", "guess")).andExpect(status().isUnauthorized());
        }
        post("/login", null, body.formatted("Target@example.com", "guess")).andExpect(status().isTooManyRequests());
        post("/login", null, body.formatted("admin@example.com", "admin-password")).andExpect(status().isOk());
    }
}
