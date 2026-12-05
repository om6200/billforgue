package com.omp.BillForgue_Backend;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@Transactional
class PlanControllerIntegrationTests {

    private static final String PLAN_REQUEST = """
            {
              "name": "Starter",
              "code": "STARTER",
              "billingInterval": "MONTHLY",
              "basePrice": 9.99,
              "currency": "INR",
              "includedUnits": 100,
              "overagePricePerUnit": 1.2500,
              "trialDays": 14,
              "active": true
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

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
    void plansAreIsolatedByTenantAndOtherTenantsSeeNotFound() throws Exception {
        MvcResult createdPlan = createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated())
                .andReturn();
        long planId = objectMapper.readTree(
                createdPlan.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(get("/api/v1/plans").header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/plans").header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Plan not found"));

        mockMvc.perform(get("/api/v1/plans/99999")
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Plan not found"));

        mockMvc.perform(put("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(globexAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PLAN_REQUEST))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Plan not found"));

        mockMvc.perform(delete("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Plan not found"));

        mockMvc.perform(get("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value(9.99));
    }

    @Test
    void planCodesAreUniqueWithinATenantOnly() throws Exception {
        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated());

        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isConflict());

        createPlan(globexAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated());
    }

    @Test
    void tenantUsersCanReadPlansButCannotCreateThem() throws Exception {
        TestUser tenantUser = createUser(Role.TENANT_USER, acmeAdmin.tenant());
        MvcResult createdPlan = createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated())
                .andReturn();
        long planId = objectMapper.readTree(
                createdPlan.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(get("/api/v1/plans")
                        .header("Authorization", bearer(tenantUser)))
                .andExpect(status().isOk());

        createPlan(tenantUser.accessToken(), PLAN_REQUEST)
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(tenantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PLAN_REQUEST))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));

        mockMvc.perform(delete("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(tenantUser)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    }

    @Test
    void invalidPlanFieldsReturnValidationErrors() throws Exception {
        String invalidRequest = PLAN_REQUEST
                .replace("\"basePrice\": 9.99", "\"basePrice\": -1.00")
                .replace("\"currency\": \"INR\"", "\"currency\": \"US\"");

        mockMvc.perform(post("/api/v1/plans")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()")
                        .value(greaterThanOrEqualTo(2)));
    }

    @Test
    void deletedPlansAreNoLongerListedOrReadable() throws Exception {
        MvcResult createdPlan = createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated())
                .andReturn();
        long planId = objectMapper.readTree(
                createdPlan.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(delete("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/plans").header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isNotFound());

        Plan storedPlan = planRepository.findById(planId).orElseThrow();
        assertTrue(storedPlan.isDeleted());

        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isConflict());
    }

    @Test
    void authenticatedTokenWithoutTenantClaimIsRejected() throws Exception {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("test-user")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .claim("role", Role.TENANT_ADMIN.name())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();

        mockMvc.perform(get("/api/v1/plans")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Tenant context is required"));
    }

    @Test
    void updateReturnsNewPriceAndUpdatedAuditFields() throws Exception {
        MvcResult created = createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated())
                .andReturn();
        var createdJson = objectMapper.readTree(created.getResponse().getContentAsString());
        long planId = createdJson.get("id").longValue();
        long oldVersion = createdJson.get("version").longValue();
        String oldUpdatedAt = createdJson.get("updatedAt").stringValue();

        String updateRequest = PLAN_REQUEST.replace("9.99", "599.00");
        MvcResult updated = mockMvc.perform(put("/api/v1/plans/{id}", planId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateRequest))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value(599.00))
                .andReturn();

        var updatedJson = objectMapper.readTree(updated.getResponse().getContentAsString());
        assertTrue(updatedJson.get("version").longValue() > oldVersion);
        assertNotEquals(oldUpdatedAt, updatedJson.get("updatedAt").stringValue());
    }

    @Test
    void requestCannotChooseTheTenantId() throws Exception {
        String requestWithTenantId = PLAN_REQUEST.substring(0, PLAN_REQUEST.lastIndexOf('}'))
                + ", \"tenantId\": " + acmeAdmin.tenant().getId() + "}";

        MvcResult result = createPlan(globexAdmin.accessToken(), requestWithTenantId)
                .andExpect(status().isCreated())
                .andReturn();

        long planId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").longValue();
        Plan storedPlan = planRepository.findById(planId).orElseThrow();
        assertEquals(globexAdmin.tenant().getId(), storedPlan.getTenantId());

        mockMvc.perform(get("/api/v1/plans").header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void missingOrInvalidBearerTokenReturnsJsonUnauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/plans"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").exists());

        String tamperedToken = acmeAdmin.accessToken() + "tampered";
        mockMvc.perform(get("/api/v1/plans")
                        .header("Authorization", "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void validationRejectsMissingNameAndUnsupportedBillingInterval() throws Exception {
        String missingName = PLAN_REQUEST.replace("\"name\": \"Starter\",", "");
        mockMvc.perform(post("/api/v1/plans")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(missingName))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()")
                        .value(greaterThanOrEqualTo(1)));

        String unsupportedInterval = PLAN_REQUEST.replace("MONTHLY", "WEEKLY");
        mockMvc.perform(post("/api/v1/plans")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unsupportedInterval))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pagingFilteringAndPageSizeLimitWork() throws Exception {
        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated());
        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST
                        .replace("STARTER", "INACTIVE")
                        .replace("\"active\": true", "\"active\": false"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/plans")
                        .param("active", "true")
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].code").value("STARTER"));

        for (int i = 0; i < 3; i++) {
            createPlan(acmeAdmin.accessToken(), PLAN_REQUEST
                            .replace("STARTER", "EXTRA-" + i))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/v1/plans")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numberOfElements").value(2))
                .andExpect(jsonPath("$.totalElements").value(5));

        Long tenantId = acmeAdmin.tenant().getId();
        for (int i = 0; i < 101; i++) {
            planRepository.save(new Plan(
                    tenantId,
                    "Page test " + i,
                    "PAGE-" + i,
                    BillingInterval.MONTHLY,
                    BigDecimal.ONE,
                    "INR",
                    0,
                    BigDecimal.ZERO,
                    0,
                    true));
        }
        planRepository.flush();

        mockMvc.perform(get("/api/v1/plans")
                        .param("size", "1000")
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numberOfElements").value(100))
                .andExpect(jsonPath("$.totalElements").value(106));
    }

    @Test
    void alternatingTenantRequestsStayIsolated() throws Exception {
        createPlan(acmeAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated());
        createPlan(globexAdmin.accessToken(), PLAN_REQUEST)
                .andExpect(status().isCreated());

        for (int i = 0; i < 30; i++) {
            mockMvc.perform(get("/api/v1/plans")
                            .header("Authorization", bearer(acmeAdmin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].tenantId")
                            .value(acmeAdmin.tenant().getId()));

            mockMvc.perform(get("/api/v1/plans")
                            .header("Authorization", bearer(globexAdmin)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].tenantId")
                            .value(globexAdmin.tenant().getId()));
        }
    }

    private org.springframework.test.web.servlet.ResultActions createPlan(
            String accessToken, String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/plans")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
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
                new Tenant("Tenant " + suffix, "tenant-" + suffix, "billing-" + suffix + "@test.local"));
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
