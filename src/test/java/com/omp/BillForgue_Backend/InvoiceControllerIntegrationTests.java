package com.omp.BillForgue_Backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Entity.UsageEvent;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UsageEventRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@Transactional
class InvoiceControllerIntegrationTests {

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
    private UsageEventRepository usageEventRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private TestUser acmeAdmin;
    private TestUser acmeUser;
    private TestUser globexAdmin;
    private Tenant acmeTenant;
    private Subscription acmeSubscription;
    private Subscription trialSubscription;

    @BeforeEach
    void setUp() {
        acmeTenant = createTenant();
        Tenant globexTenant = createTenant();
        acmeAdmin = createUser(acmeTenant, Role.TENANT_ADMIN);
        acmeUser = createUser(acmeTenant, Role.TENANT_USER);
        globexAdmin = createUser(globexTenant, Role.TENANT_ADMIN);
        acmeSubscription = createSubscription(acmeTenant, SubscriptionStatus.ACTIVE);
        trialSubscription = createSubscription(acmeTenant, SubscriptionStatus.TRIAL);
    }

    @Test
    void generatesInvoiceCalculatesUsageAndPreventsBillingSamePeriodTwice() throws Exception {
        Instant eventTime = acmeSubscription.getCurrentPeriodStart().plusSeconds(10);
        usageEventRepository.saveAndFlush(new UsageEvent(
                acmeTenant.getId(),
                acmeSubscription.getId(),
                "api_calls",
                120L,
                eventTime,
                "invoice-test-" + UUID.randomUUID()));

        MvcResult generated = mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscriptionId\": " + acmeSubscription.getId() + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.startsWith("INV-")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.lineItems.length()").value(2))
                .andExpect(jsonPath("$.lineItems[1].quantity").value(20.0))
                .andExpect(jsonPath("$.subtotal").value(110.0))
                .andReturn();

        long invoiceId = objectMapper.readTree(
                generated.getResponse().getContentAsString()).get("id").longValue();

        mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscriptionId\": " + acmeSubscription.getId() + "}"))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId)
                        .header("Authorization", bearer(acmeAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(invoiceId))
                .andExpect(jsonPath("$.lineItems.length()").value(2));

        mockMvc.perform(get("/api/v1/invoices")
                        .header("Authorization", bearer(acmeUser))
                        .param("status", "OPEN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/v1/invoices/{id}", invoiceId)
                        .header("Authorization", bearer(globexAdmin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void trialInvoicesAreRejectedAndTenantUsersCannotGenerate() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscriptionId\": " + trialSubscription.getId() + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Trial has not ended"));

        mockMvc.perform(post("/api/v1/invoices/generate")
                        .header("Authorization", bearer(acmeUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subscriptionId\": " + acmeSubscription.getId() + "}"))
                .andExpect(status().isForbidden());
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

    private Subscription createSubscription(Tenant tenant, SubscriptionStatus status) {
        Customer customer = customerRepository.saveAndFlush(
                new Customer(tenant.getId(), "Customer " + UUID.randomUUID(), uniqueEmail(), null));
        Plan plan = planRepository.saveAndFlush(new Plan(
                tenant.getId(),
                "Starter",
                "STARTER-" + UUID.randomUUID(),
                BillingInterval.MONTHLY,
                new BigDecimal("100.00"),
                "INR",
                100,
                new BigDecimal("0.5000"),
                0,
                true));
        Instant periodStart = Instant.now().minusSeconds(3600);
        return subscriptionRepository.saveAndFlush(new Subscription(
                tenant.getId(),
                customer,
                plan,
                status,
                null,
                periodStart,
                periodStart.plusSeconds(30 * 24 * 60 * 60)));
    }

    private String uniqueEmail() {
        return "invoice-" + UUID.randomUUID() + "@test.local";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(String accessToken) {
    }
}
