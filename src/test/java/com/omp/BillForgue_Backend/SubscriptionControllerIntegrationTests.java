package com.omp.BillForgue_Backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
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

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@Transactional
class SubscriptionControllerIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private PlanRepository planRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private TestUser acmeAdmin;
    private TestUser globexAdmin;
    private Customer customer;
    private Plan trialPlan;

    @BeforeEach
    void setUp() {
        Tenant acmeTenant = createTenant();
        Tenant globexTenant = createTenant();
        acmeAdmin = createUser(acmeTenant, Role.TENANT_ADMIN);
        globexAdmin = createUser(globexTenant, Role.TENANT_ADMIN);
        customer = customerRepository.saveAndFlush(new Customer(
                acmeTenant.getId(),
                "Acme Customer",
                uniqueEmail(),
                null));
        trialPlan = planRepository.saveAndFlush(new Plan(
                acmeTenant.getId(),
                "Trial Plan",
                "TRIAL-" + UUID.randomUUID(),
                BillingInterval.MONTHLY,
                BigDecimal.TEN,
                "INR",
                100,
                BigDecimal.ZERO,
                14,
                true));
    }

    @Test
    void createsTrialsAndScopesSubscriptionReadsToTenant() throws Exception {
        String request = """
                {"customerId": %d, "planId": %d}
                """.formatted(customer.getId(), trialPlan.getId());

        MvcResult created = mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TRIAL"))
                .andExpect(jsonPath("$.customerName").value("Acme Customer"))
                .andExpect(jsonPath("$.planName").value("Trial Plan"))
                .andExpect(jsonPath("$.trialEnd").isNotEmpty())
                .andReturn();

        long subscriptionId = objectMapper.readTree(
                created.getResponse().getContentAsString()).get("id").longValue();
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin))
                        .param("status", "TRIAL")
                        .param("customerId", customer.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(subscriptionId));

        mockMvc.perform(get("/api/v1/subscriptions")
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/v1/subscriptions/{id}", subscriptionId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Subscription not found"));
    }

    @Test
    void rejectsMissingRequestIdsAndAllowsTenantUsersToList() throws Exception {
        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planId\": " + trialPlan.getId() + "}"))
                .andExpect(status().isBadRequest());

        TestUser tenantUser = createUser(acmeAdmin.tenant(), Role.TENANT_USER);
        mockMvc.perform(get("/api/v1/subscriptions")
                        .header("Authorization", bearer(tenantUser)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearer(tenantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\": 1, \"planId\": 1}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/subscriptions/1/cancel")
                        .header("Authorization", bearer(tenantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atPeriodEnd\": true}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/subscriptions/1/change-plan")
                        .header("Authorization", bearer(tenantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": 2}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cancellationCanBeScheduledOrImmediate() throws Exception {
        Plan activePlan = createPlan(acmeAdmin.tenant().getId(), "ACTIVE", "INR", true);
        long subscriptionId = createSubscription(activePlan);

        MvcResult scheduled = mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atPeriodEnd\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(true))
                .andReturn();
        long scheduledVersion = objectMapper.readTree(
                scheduled.getResponse().getContentAsString()).get("version").longValue();

        MvcResult repeatedSchedule = mockMvc.perform(
                        post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                                .header("Authorization", bearer(acmeAdmin))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"atPeriodEnd\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(true))
                .andReturn();
        long repeatedVersion = objectMapper.readTree(
                repeatedSchedule.getResponse().getContentAsString()).get("version").longValue();
        org.junit.jupiter.api.Assertions.assertEquals(scheduledVersion, repeatedVersion);

        MvcResult cancelled = mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atPeriodEnd\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(false))
                .andExpect(jsonPath("$.cancelledAt").isNotEmpty())
                .andReturn();
        long cancelledVersion = objectMapper.readTree(
                cancelled.getResponse().getContentAsString()).get("version").longValue();
        assertTrue(cancelledVersion > repeatedVersion);

        mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atPeriodEnd\": false}"))
                .andExpect(status().isConflict());
    }

    @Test
    void cancellationRequiresAtPeriodEnd() throws Exception {
        long subscriptionId = createSubscription(
                createPlan(acmeAdmin.tenant().getId(), "ACTIVE", "INR", true));

        mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePlanValidatesTenantStatusAndCurrency() throws Exception {
        Plan currentPlan = createPlan(acmeAdmin.tenant().getId(), "CURRENT", "INR", true);
        long subscriptionId = createSubscription(currentPlan);
        Plan nextPlan = createPlan(acmeAdmin.tenant().getId(), "NEXT", "INR", true);
        Plan replacementPlan = createPlan(
                acmeAdmin.tenant().getId(), "REPLACEMENT", "INR", true);
        Plan inactivePlan = createPlan(acmeAdmin.tenant().getId(), "INACTIVE", "INR", false);
        Plan differentCurrencyPlan = createPlan(
                acmeAdmin.tenant().getId(), "USD", "USD", true);
        Plan otherTenantPlan = createPlan(globexAdmin.tenant().getId(), "OTHER", "INR", true);

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + nextPlan.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planId").value(currentPlan.getId()))
                .andExpect(jsonPath("$.nextPlanId").value(nextPlan.getId()))
                .andExpect(jsonPath("$.nextPlanName").value("NEXT"))
                .andExpect(jsonPath("$.version").isNumber());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + replacementPlan.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.planId").value(currentPlan.getId()))
                .andExpect(jsonPath("$.nextPlanId").value(replacementPlan.getId()))
                .andExpect(jsonPath("$.nextPlanName").value("REPLACEMENT"));

        mockMvc.perform(get("/api/v1/subscriptions/{id}", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nextPlanName").value("REPLACEMENT"));

        mockMvc.perform(get("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nextPlanName").value("REPLACEMENT"));

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + currentPlan.getId() + "}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + inactivePlan.getId() + "}"))
                .andExpect(status().isConflict());

        Plan deletedPlan = createPlan(acmeAdmin.tenant().getId(), "DELETED", "INR", true);
        deletedPlan.softDelete();
        planRepository.flush();
        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + deletedPlan.getId() + "}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + differentCurrencyPlan.getId() + "}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + otherTenantPlan.getId() + "}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(globexAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + nextPlan.getId() + "}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(globexAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + otherTenantPlan.getId() + "}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotChangePlanForCancelledSubscription() throws Exception {
        Plan currentPlan = createPlan(acmeAdmin.tenant().getId(), "CURRENT", "INR", true);
        long subscriptionId = createSubscription(currentPlan);
        Plan nextPlan = createPlan(acmeAdmin.tenant().getId(), "NEXT", "INR", true);

        mockMvc.perform(post("/api/v1/subscriptions/{id}/cancel", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"atPeriodEnd\": false}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/subscriptions/{id}/change-plan", subscriptionId)
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPlanId\": " + nextPlan.getId() + "}"))
                .andExpect(status().isConflict());
    }

    private TestUser createUser(Tenant tenant, Role role) {
        User user = userRepository.saveAndFlush(
                new User(tenant, uniqueEmail(), "not-used", role));
        return new TestUser(tenant, jwtService.createAccessToken(user).value());
    }

    private Tenant createTenant() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return tenantRepository.saveAndFlush(
                new Tenant("Tenant " + suffix, "tenant-" + suffix, uniqueEmail()));
    }

    private Plan createPlan(Long tenantId, String name, String currency, boolean active) {
        return planRepository.saveAndFlush(new Plan(
                tenantId,
                name,
                name + "-" + UUID.randomUUID(),
                BillingInterval.MONTHLY,
                BigDecimal.TEN,
                currency,
                100,
                BigDecimal.ZERO,
                0,
                active));
    }

    private long createSubscription(Plan plan) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/subscriptions")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\": " + customer.getId()
                                + ", \"planId\": " + plan.getId() + "}"))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .get("id").longValue();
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
