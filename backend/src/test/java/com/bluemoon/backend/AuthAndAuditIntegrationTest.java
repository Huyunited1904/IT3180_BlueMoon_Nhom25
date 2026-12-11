package com.bluemoon.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthAndAuditIntegrationTest {

    private static final String TEST_USERNAME = "test_it_user01";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanupTestUser() {
        jdbcTemplate.update(
            "DELETE FROM audit_logs WHERE actor_username = ? OR summary LIKE ?",
            TEST_USERNAME,
            "%" + TEST_USERNAME + "%"
        );
        jdbcTemplate.update("DELETE FROM users WHERE username = ?", TEST_USERNAME);
    }

    @Test
    void fullAuthPermissionCsrfSessionAndAuditFlow() throws Exception {
        HttpClient anonClient = newClient();

        // 1. Chua dang nhap goi /api/users/me -> 401 UNAUTHENTICATED
        HttpResponse<String> unauthMe = get(anonClient, "/api/users/me");
        assertEquals(401, unauthMe.statusCode());
        assertEquals("UNAUTHENTICATED", json(unauthMe).get("code").asText());

        // 2. Goi POST /api/auth/login thieu CSRF -> 403 CSRF_INVALID
        HttpResponse<String> missingCsrf = postJson(
            anonClient,
            "/api/auth/login",
            "{\"username\":\"admin\",\"password\":\"BlueMoon@123\"}",
            null
        );
        assertEquals(403, missingCsrf.statusCode());
        assertEquals("CSRF_INVALID", json(missingCsrf).get("code").asText());

        // 3. Lay CSRF token truoc dang nhap
        String csrfBeforeLogin = fetchCsrfToken(anonClient);
        assertNotNull(csrfBeforeLogin);
        assertFalse(csrfBeforeLogin.isBlank());

        // 4. Dang nhap sai mat khau -> 401 INVALID_CREDENTIALS
        HttpResponse<String> wrongPass = postJson(
            anonClient,
            "/api/auth/login",
            "{\"username\":\"admin\",\"password\":\"SaiMatKhau999\"}",
            csrfBeforeLogin
        );
        assertEquals(401, wrongPass.statusCode());
        assertEquals("INVALID_CREDENTIALS", json(wrongPass).get("code").asText());

        // 5. Dang nhap tai khoan bi khoa (locked01) -> 403 ACCOUNT_LOCKED
        HttpResponse<String> lockedLogin = postJson(
            anonClient,
            "/api/auth/login",
            "{\"username\":\"locked01\",\"password\":\"BlueMoon@123\"}",
            csrfBeforeLogin
        );
        assertEquals(403, lockedLogin.statusCode());
        assertEquals("ACCOUNT_LOCKED", json(lockedLogin).get("code").asText());

        // 6. Dang nhap dung bang admin -> 200 OK, co JSESSIONID HttpOnly + permissions
        HttpClient adminClient = newClient();
        String adminCsrfBefore = fetchCsrfToken(adminClient);
        HttpResponse<String> adminLogin = postJson(
            adminClient,
            "/api/auth/login",
            "{\"username\":\"admin\",\"password\":\"BlueMoon@123\"}",
            adminCsrfBefore
        );
        assertEquals(200, adminLogin.statusCode());
        List<String> setCookies = adminLogin.headers().allValues("Set-Cookie");
        assertTrue(
            setCookies.stream().anyMatch(c -> c.contains("JSESSIONID=") && c.toLowerCase().contains("httponly")),
            "Cookie JSESSIONID phai bat HttpOnly"
        );
        JsonNode loginUser = json(adminLogin).get("user");
        assertEquals("admin", loginUser.get("username").asText());
        assertEquals("ADMIN", loginUser.get("role").asText());
        assertFalse(adminLogin.body().contains("passwordHash"));

        // Lay lai CSRF token moi sau dang nhap (khac token cu)
        String adminCsrfAfter = fetchCsrfToken(adminClient);
        assertNotEquals(adminCsrfBefore, adminCsrfAfter);

        // GET /api/users/me tra du truong va mang permissions
        HttpResponse<String> adminMe = get(adminClient, "/api/users/me");
        assertEquals(200, adminMe.statusCode());
        assertTrue(adminMe.body().contains("USER_MANAGE"));
        assertTrue(adminMe.body().contains("AUDIT_LOG_VIEW"));

        // 7. ADMIN cap tai khoan noi bo -> 201 Created; goi trung username -> 409
        String createBody = """
            {
              "username": "test_it_user01",
              "password": "InitPass@123",
              "role": "FEE_COLLECTOR",
              "fullName": "Nhân viên Thu phí Test",
              "phone": "   "
            }
            """;
        HttpResponse<String> created = postJson(adminClient, "/api/users", createBody, adminCsrfAfter);
        assertEquals(201, created.statusCode());
        JsonNode createdJson = json(created);
        assertEquals(TEST_USERNAME, createdJson.get("username").asText());
        assertEquals("FEE_COLLECTOR", createdJson.get("role").asText());
        assertTrue(createdJson.get("phone").isNull());

        HttpResponse<String> duplicate = postJson(adminClient, "/api/users", createBody, adminCsrfAfter);
        assertEquals(409, duplicate.statusCode());
        assertEquals("USERNAME_ALREADY_EXISTS", json(duplicate).get("code").asText());

        // 8. Kiem tra phan quyen: qlcudan01 (RESIDENT_MANAGER) bi chan 403 o POST /api/users va GET /api/audit-logs
        HttpClient residentClient = newClient();
        String residentCsrf = fetchCsrfToken(residentClient);
        HttpResponse<String> residentLogin = postJson(
            residentClient,
            "/api/auth/login",
            "{\"username\":\"qlcudan01\",\"password\":\"BlueMoon@123\"}",
            residentCsrf
        );
        assertEquals(200, residentLogin.statusCode());
        String residentCsrfAfter = fetchCsrfToken(residentClient);

        HttpResponse<String> forbiddenCreate = postJson(
            residentClient,
            "/api/users",
            createBody,
            residentCsrfAfter
        );
        assertEquals(403, forbiddenCreate.statusCode());
        assertEquals("FORBIDDEN", json(forbiddenCreate).get("code").asText());

        HttpResponse<String> forbiddenLogs = get(residentClient, "/api/audit-logs");
        assertEquals(403, forbiddenLogs.statusCode());
        assertEquals("FORBIDDEN", json(forbiddenLogs).get("code").asText());

        // 9. Doi mat khau + thu hoi cac phien khac, giu phien hien tai
        HttpClient sessionA = newClient();
        HttpClient sessionB = newClient();
        assertEquals(200, postJson(
            sessionA,
            "/api/auth/login",
            "{\"username\":\"test_it_user01\",\"password\":\"InitPass@123\"}",
            fetchCsrfToken(sessionA)
        ).statusCode());
        assertEquals(200, postJson(
            sessionB,
            "/api/auth/login",
            "{\"username\":\"test_it_user01\",\"password\":\"InitPass@123\"}",
            fetchCsrfToken(sessionB)
        ).statusCode());

        assertEquals(200, get(sessionA, "/api/users/me").statusCode());
        assertEquals(200, get(sessionB, "/api/users/me").statusCode());

        String csrfSessionA = fetchCsrfToken(sessionA);
        HttpResponse<String> changePass = putJson(
            sessionA,
            "/api/users/me/password",
            """
            {
              "currentPassword": "InitPass@123",
              "newPassword": "NewPass@456",
              "confirmPassword": "NewPass@456"
            }
            """,
            csrfSessionA
        );
        assertEquals(200, changePass.statusCode());

        // Phien A van hoat dong, phien B bi thu hoi (401)
        assertEquals(200, get(sessionA, "/api/users/me").statusCode());
        HttpResponse<String> revokedB = get(sessionB, "/api/users/me");
        assertEquals(401, revokedB.statusCode());
        assertEquals("UNAUTHENTICATED", json(revokedB).get("code").asText());

        // Mat khau cu that bai, mat khau moi thanh cong
        HttpClient checkNewPass = newClient();
        String checkCsrf = fetchCsrfToken(checkNewPass);
        assertEquals(401, postJson(
            checkNewPass,
            "/api/auth/login",
            "{\"username\":\"test_it_user01\",\"password\":\"InitPass@123\"}",
            checkCsrf
        ).statusCode());
        assertEquals(200, postJson(
            checkNewPass,
            "/api/auth/login",
            "{\"username\":\"test_it_user01\",\"password\":\"NewPass@456\"}",
            checkCsrf
        ).statusCode());

        // 10. Dang xuat phien A -> phien A mat hieu luc (401), admin xem duoc audit_logs va khong lo mat khau
        HttpResponse<String> logoutA = postJson(sessionA, "/api/auth/logout", "", csrfSessionA);
        assertEquals(200, logoutA.statusCode());
        assertEquals(401, get(sessionA, "/api/users/me").statusCode());

        HttpResponse<String> logsResp = get(adminClient, "/api/audit-logs");
        assertEquals(200, logsResp.statusCode());
        assertTrue(logsResp.body().contains("USER_CREATE"));
        assertTrue(logsResp.body().contains("PASSWORD_CHANGE"));
        assertFalse(logsResp.body().contains("InitPass@123"));
        assertFalse(logsResp.body().contains("NewPass@456"));
        assertFalse(logsResp.body().contains("$2a$"));

        // Kiem tra CORS cho http://localhost:4173 (npm run preview cua Kiet)
        HttpRequest corsReq = HttpRequest.newBuilder(uri("/api/auth/csrf"))
            .header("Origin", "http://localhost:4173")
            .GET()
            .build();
        HttpResponse<String> corsResp = anonClient.send(corsReq, HttpResponse.BodyHandlers.ofString());
        assertEquals("http://localhost:4173", corsResp.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        assertEquals("true", corsResp.headers().firstValue("Access-Control-Allow-Credentials").orElse(""));
    }

    private HttpClient newClient() {
        return HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private String fetchCsrfToken(HttpClient client) throws Exception {
        HttpResponse<String> response = get(client, "/api/auth/csrf");
        assertEquals(200, response.statusCode());
        return json(response).get("token").asString();
    }

    private HttpResponse<String> get(HttpClient client, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(uri(path)).GET().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> postJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> putJson(HttpClient client, String path, String body, String csrfToken) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/json")
            .PUT(HttpRequest.BodyPublishers.ofString(body));
        if (csrfToken != null) {
            builder.header("X-XSRF-TOKEN", csrfToken);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) {
        return objectMapper.readTree(response.body());
    }
}