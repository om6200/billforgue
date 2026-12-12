package com.omp.BillForgue_Backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
class UsageControllerIntegrationTests {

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
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private TestUser acmeAdmin;
    private TestUser globexAdmin;
    private TestUser acmeUser;
    private TestSubscription acmeSubscription;
    private TestSubscription globexSubscription;

    @BeforeEach
    void setUp() {
        Tenant acmeTenant = createTenant();
        Tenant globexTenant = createTenant();
        acmeAdmin = createUser(acmeTenant, Role.TENANT_ADMIN);
        globexAdmin = createUser(globexTenant, Role.TENANT_ADMIN);
        acmeUser = createUser(acmeTenant, Role.TENANT_USER);
        acmeSubscription = createSubscription(acmeTenant);
        globexSubscription = createSubscription(globexTenant);
    }

    @Test
    void recordsUsageOnceAndRejectsConflictingReplays() throws Exception {
        String key = "usage-" + UUID.randomUUID();
        String request = usageRequest(acmeSubscription, " API_CALLS ", 120L, acmeSubscription.periodStart());

        MvcResult first = mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.metric").value("api_calls"))
                .andReturn();

        long originalId = objectMapper.readTree(
                first.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.id").value(originalId));

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usageRequest(acmeSubscription, "api_calls", 121L,
                                acmeSubscription.periodStart())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Idempotency key was already used with different data"));

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(globexAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usageRequest(globexSubscription, "api_calls", 120L,
                                globexSubscription.periodStart())))
                .andExpect(status().isCreated());

    }

    @Test
    void omittedEventTimeIsStableAcrossRetries() throws Exception {
        String key = "usage-default-time-" + UUID.randomUUID();
        String request = """
                {"subscriptionId": %d, "metric": "api_calls", "quantity": 3}
                """.formatted(acmeSubscription.subscription().getId());

        MvcResult first = mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andReturn();
        long originalId = objectMapper.readTree(
                first.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.id").value(originalId));
    }

    @Test
    void validatesKeyHeaderAndUsageBody() throws Exception {
        String body = usageRequest(acmeSubscription, "api_calls", 1L, acmeSubscription.periodStart());

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing header: Idempotency-Key"));

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", "k".repeat(101))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", "invalid-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usageRequest(acmeSubscription, "api_calls", 0L,
                                acmeSubscription.periodStart())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").isArray());

        mockMvc.perform(post("/api/v1/usage")
                        .header("Authorization", bearer(acmeAdmin))
                        .header("Idempotency-Key", "invalid-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscriptionId\": " + acmeSubscription.subscription().getId()
                                + ", \"quantity\": 1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void summaryGroupsEventsAndDoesNotCountReplaysTwice() throws Exception {
        Instant firstTime = acmeSubscription.periodStart().plusSeconds(10);
        Instant secondTime = acmeSubscription.periodStart().plusSeconds(20);
        String apiKey = "summary-api-" + UUID.randomUUID();
        String gbKey = "summary-gb-" + UUID.randomUUID();

        postUsage(acmeAdmin, apiKey,
                usageRequest(acmeSubscription, "api_calls", 120L, firstTime))
                .andExpect(status().isCreated());
        postUsage(acmeAdmin, apiKey,
                usageRequest(acmeSubscription, "api_calls", 120L, firstTime))
                .andExpect(status().isOk());
        postUsage(acmeAdmin, "summary-api-2-" + UUID.randomUUID(),
                usageRequest(acmeSubscription, "API_CALLS", 30L, secondTime))
                .andExpect(status().isCreated());
        postUsage(acmeAdmin, gbKey,
                usageRequest(acmeSubscription, "gb", 4L, secondTime))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/usage/summary")
                        .header("Authorization", bearer(acmeAdmin))
                        .param("subscriptionId", acmeSubscription.subscription().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].metric").value("api_calls"))
                .andExpect(jsonPath("$[0].totalQuantity").value(150))
                .andExpect(jsonPath("$[0].eventCount").value(2))
                .andExpect(jsonPath("$[1].metric").value("gb"))
                .andExpect(jsonPath("$[1].totalQuantity").value(4))
                .andExpect(jsonPath("$[1].eventCount").value(1));

        mockMvc.perform(get("/api/v1/usage/summary")
                        .header("Authorization", bearer(acmeAdmin))
                        .param("subscriptionId", acmeSubscription.subscription().getId().toString())
                        .param("from", secondTime.plusSeconds(5).toString())
                        .param("to", secondTime.toString()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enforcesTenantSubscriptionStatusAndEventTimeRules() throws Exception {
        String keyPrefix = "usage-rule-" + UUID.randomUUID();

        postUsage(acmeAdmin, keyPrefix + "-foreign",
                usageRequest(globexSubscription, "api_calls", 1L, globexSubscription.periodStart()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/usage/summary")
                        .header("Authorization", bearer(acmeAdmin))
                        .param("subscriptionId", globexSubscription.subscription().getId().toString()))
                .andExpect(status().isNotFound());

        postUsage(acmeAdmin, keyPrefix + "-future",
                usageRequest(acmeSubscription, "api_calls", 1L, Instant.now().plusSeconds(24 * 60 * 60)))
                .andExpect(status().isBadRequest());

        postUsage(acmeAdmin, keyPrefix + "-before",
                usageRequest(acmeSubscription, "api_calls", 1L,
                        acmeSubscription.periodStart().minusSeconds(1)))
                .andExpect(status().isBadRequest());

        Subscription cancelled = subscriptionRepository.saveAndFlush(new Subscription(
                acmeSubscription.subscription().getTenantId(),
                acmeSubscription.subscription().getCustomer(),
                acmeSubscription.subscription().getPlan(),
                SubscriptionStatus.CANCELLED,
                null,
                acmeSubscription.periodStart(),
                acmeSubscription.periodStart().plusSeconds(3600)));
        postUsage(acmeAdmin, keyPrefix + "-cancelled",
                usageRequest(new TestSubscription(cancelled, acmeSubscription.periodStart()),
                        "api_calls", 1L, acmeSubscription.periodStart()))
                .andExpect(status().isConflict());
    }

    @Test
    void tenantUsersCanRecordAndReadUsage() throws Exception {
        Instant eventTime = acmeSubscription.periodStart().plusSeconds(5);
        postUsage(acmeUser, "user-usage-" + UUID.randomUUID(),
                usageRequest(acmeSubscription, "api_calls", 5L, eventTime))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/usage/summary")
                        .header("Authorization", bearer(acmeUser))
                        .param("subscriptionId", acmeSubscription.subscription().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalQuantity").value(5));
    }

    private org.springframework.test.web.servlet.ResultActions postUsage(
            TestUser user, String key, String body) throws Exception {
        return mockMvc.perform(post("/api/v1/usage")
                .header("Authorization", bearer(user))
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String usageRequest(
            TestSubscription subscription,
            String metric,
            Long quantity,
            Instant eventTime) {
        return """
                {"subscriptionId": %d, "metric": "%s", "quantity": %d, "eventTime": "%s"}
                """.formatted(
                subscription.subscription().getId(),
                metric,
                quantity,
                eventTime);
    }

    private Tenant createTenant() {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        return tenantRepository.saveAndFlush(
                new Tenant("Tenant " + suffix, "tenant-" + suffix, uniqueEmail()));
    }

    private TestUser createUser(Tenant tenant, Role role) {
        User user = userRepository.saveAndFlush(
                new User(tenant, uniqueEmail(), "not-used", role));
        return new TestUser(jwtService.createAccessToken(user).value());
    }

    private TestSubscription createSubscription(Tenant tenant) {
        Customer customer = customerRepository.saveAndFlush(new Customer(
                tenant.getId(), "Customer " + UUID.randomUUID(), uniqueEmail(), null));
        Plan plan = planRepository.saveAndFlush(new Plan(
                tenant.getId(),
                "Plan " + UUID.randomUUID(),
                "PLAN-" + UUID.randomUUID(),
                BillingInterval.MONTHLY,
                BigDecimal.TEN,
                "INR",
                100,
                BigDecimal.ZERO,
                0,
                true));
        Instant periodStart = Instant.now().minusSeconds(3600).truncatedTo(ChronoUnit.MICROS);
        Subscription subscription = subscriptionRepository.saveAndFlush(new Subscription(
                tenant.getId(),
                customer,
                plan,
                SubscriptionStatus.ACTIVE,
                null,
                periodStart,
                periodStart.plusSeconds(30 * 24 * 60 * 60)));
        return new TestSubscription(subscription, periodStart);
    }

    private String uniqueEmail() {
        return "usage-" + UUID.randomUUID() + "@test.local";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(String accessToken) {
    }

    private record TestSubscription(Subscription subscription, Instant periodStart) {
    }
}
