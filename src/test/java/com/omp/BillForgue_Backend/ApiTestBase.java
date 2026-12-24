package com.omp.BillForgue_Backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    protected String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected String send(
            HttpMethod method,
            String path,
            String token,
            String json,
            int expected,
            String... headers) throws Exception {
        if (headers.length % 2 != 0) {
            throw new IllegalArgumentException("Headers must be provided as name/value pairs");
        }

        var request = request(method, path).contentType(MediaType.APPLICATION_JSON);
        if (json != null) {
            request.content(json);
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        for (int i = 0; i < headers.length; i += 2) {
            request.header(headers[i], headers[i + 1]);
        }

        return mvc.perform(request)
                .andExpect(status().is(expected))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    protected String newTenant(String name) throws Exception {
        String email = name.toLowerCase() + "@test.com";
        String registration = """
                {"companyName":"%s","email":"%s","password":"StrongPass123"}
                """.formatted(name, email);
        send(HttpMethod.POST, "/api/v1/auth/register-tenant", null, registration, 201);

        String login = """
                {"email":"%s","password":"StrongPass123"}
                """.formatted(email);
        String body = send(HttpMethod.POST, "/api/v1/auth/login", null, login, 200);
        return objectMapper.readTree(body).get("accessToken").stringValue();
    }

    protected long id(String json) throws Exception {
        return objectMapper.readTree(json).get("id").longValue();
    }
}
