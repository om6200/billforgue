package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@Transactional
class CustomerControllerIntegrationTests {

    private static final String CUSTOMER_REQUEST = """
            {
              "name": "Ada Lovelace",
              "email": "ada@example.com",
              "phone": "+1-555-0100"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private TestUser acmeAdmin;
    private TestUser globexAdmin;

    @BeforeEach
    void setUp() {
        acmeAdmin = createUser(Role.TENANT_ADMIN);
        globexAdmin = createUser(Role.TENANT_ADMIN);
    }

    @Test
    void customerCrudIsTenantScoped() throws Exception {
        MvcResult created = createCustomer(acmeAdmin.accessToken(), CUSTOMER_REQUEST)
                .andExpect(status().isCreated())
                .andReturn();
        long customerId = customerId(created);

        mockMvc.perform(get("/api/v1/customers")
                        .header("Authorization", bearer(acmeAdmin))
                        .param("q", "ADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value("ada@example.com"));

        mockMvc.perform(get("/api/v1/customers")
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/customers/{id}", customerId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Customer not found"));

        mockMvc.perform(put("/api/v1/customers/{id}", customerId)
                        .header("Authorization", bearer(globexAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_REQUEST))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/customers/{id}", customerId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/customers/{id}", customerId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUSTOMER_REQUEST.replace("Ada Lovelace", "Ada Byron")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada Byron"));
    }

    @Test
    void duplicateEmailIsTenantScopedAndDeletedEmailCanBeReused() throws Exception {
        createCustomer(acmeAdmin.accessToken(), CUSTOMER_REQUEST)
                .andExpect(status().isCreated());

        createCustomer(acmeAdmin.accessToken(),
                CUSTOMER_REQUEST.replace("ada@example.com", "ADA@example.com"))
                .andExpect(status().isConflict());

        createCustomer(globexAdmin.accessToken(), CUSTOMER_REQUEST)
                .andExpect(status().isCreated());

        MvcResult result = createCustomer(acmeAdmin.accessToken(),
                CUSTOMER_REQUEST.replace("ada@example.com", "reusable@example.com"))
                .andExpect(status().isCreated())
                .andReturn();
        long customerId = customerId(result);

        mockMvc.perform(delete("/api/v1/customers/{id}", customerId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isNoContent());

        Customer deletedCustomer = customerRepository.findById(customerId).orElseThrow();
        assertTrue(deletedCustomer.isDeleted());

        createCustomer(acmeAdmin.accessToken(),
                CUSTOMER_REQUEST.replace("ada@example.com", "reusable@example.com"))
                .andExpect(status().isCreated());
    }

    @Test
    void customerValidationAndRoleChecksAreApplied() throws Exception {
        TestUser tenantUser = createUser(Role.TENANT_USER, acmeAdmin.tenant());

        mockMvc.perform(get("/api/v1/customers")
                        .header("Authorization", bearer(tenantUser)))
                .andExpect(status().isOk());

        createCustomer(tenantUser.accessToken(), CUSTOMER_REQUEST)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        String invalidRequest = CUSTOMER_REQUEST
                .replace("\"name\": \"Ada Lovelace\",", "\"name\": \"\",")
                .replace("ada@example.com", "not-an-email");
        createCustomer(acmeAdmin.accessToken(), invalidRequest)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void swaggerDocumentationIsPublicAndApiStillRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme")
                        .value("bearer"));

        mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.ResultActions createCustomer(
            String accessToken, String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/customers")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private long customerId(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").longValue();
    }

    private TestUser createUser(Role role) {
        return createUser(role, createTenant());
    }

    private TestUser createUser(Role role, Tenant tenant) {
        User user = userRepository.saveAndFlush(
                new User(tenant, uniqueEmail(), "not-used", role));
        return new TestUser(tenant, jwtService.createAccessToken(user).value());
    }

    private Tenant createTenant() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return tenantRepository.saveAndFlush(
                new Tenant("Tenant " + suffix, "tenant-" + suffix,
                        "billing-" + suffix + "@test.local"));
    }

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.local";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(Tenant tenant, String accessToken) {
    }
}
