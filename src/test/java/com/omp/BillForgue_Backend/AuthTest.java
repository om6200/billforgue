package com.omp.BillForgue_Backend;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class AuthTest extends ApiTestBase {

    @Test
    void registerDuplicateAndLogin() throws Exception {
        String name = "Auth" + suffix();
        String registration = """
                {"companyName":"%s","email":"%s@t.com","password":"StrongPass123"}
                """.formatted(name, name);

        send(HttpMethod.POST, "/api/v1/auth/register-tenant", null, registration, 201);
        send(HttpMethod.POST, "/api/v1/auth/register-tenant", null, registration, 409);
        send(HttpMethod.POST, "/api/v1/auth/login", null,
                """
                {"email":"%s@t.com","password":"wrong-pass-1"}
                """.formatted(name), 401);
        send(HttpMethod.GET, "/api/v1/auth/me", null, null, 401);
    }
}
