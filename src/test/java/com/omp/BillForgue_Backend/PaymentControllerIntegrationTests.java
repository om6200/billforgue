package com.omp.BillForgue_Backend;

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
import org.springframework.transaction.annotation.Transactional;

import com.omp.billforgue.Entity.BillingInterval;
import com.omp.billforgue.Entity.Customer;
import com.omp.billforgue.Entity.Invoice;
import com.omp.billforgue.Entity.InvoiceStatus;
import com.omp.billforgue.Entity.Plan;
import com.omp.billforgue.Entity.Role;
import com.omp.billforgue.Entity.Subscription;
import com.omp.billforgue.Entity.SubscriptionStatus;
import com.omp.billforgue.Entity.Tenant;
import com.omp.billforgue.Entity.User;
import com.omp.billforgue.Repository.CustomerRepository;
import com.omp.billforgue.Repository.InvoiceRepository;
import com.omp.billforgue.Repository.PlanRepository;
import com.omp.billforgue.Repository.SubscriptionRepository;
import com.omp.billforgue.Repository.TenantRepository;
import com.omp.billforgue.Repository.UserRepository;
import com.omp.billforgue.Service.JwtService;
import com.omp.billforgue.billforgue;

@SpringBootTest(classes = billforgue.class)
@AutoConfigureMockMvc
@Transactional
class PaymentControllerIntegrationTests {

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
    private InvoiceRepository invoiceRepository;

    @Autowired
    private JwtService jwtService;

    private TestUser acmeAdmin;
    private TestUser acmeUser;
    private TestUser globexAdmin;
    private Invoice openInvoice;
    private Invoice failedInvoice;
    private Invoice pastDueInvoice;

    @BeforeEach
    void setUp() {
        Tenant acmeTenant = createTenant();
        Tenant globexTenant = createTenant();
        acmeAdmin = createUser(acmeTenant, Role.TENANT_ADMIN);
        acmeUser = createUser(acmeTenant, Role.TENANT_USER);
        globexAdmin = createUser(globexTenant, Role.TENANT_ADMIN);

        Subscription openSubscription = createSubscription(acmeTenant, SubscriptionStatus.ACTIVE);
        Subscription failedSubscription = createSubscription(acmeTenant, SubscriptionStatus.ACTIVE);
        Subscription pastDueSubscription = createSubscription(acmeTenant, SubscriptionStatus.PAST_DUE);
        openInvoice = createInvoice(openSubscription, InvoiceStatus.OPEN);
        failedInvoice = createInvoice(failedSubscription, InvoiceStatus.FAILED);
        pastDueInvoice = createInvoice(pastDueSubscription, InvoiceStatus.OPEN);
    }

    @Test
    void successfulPaymentPaysOpenInvoice() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/{id}/pay", openInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceId").value(openInvoice.getId()))
                .andExpect(jsonPath("$.amount").value(118.0))
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.invoiceStatus").value("PAID"))
                .andExpect(jsonPath("$.subscriptionStatus").value("ACTIVE"));
    }

    @Test
    void successClearsPastDueAndFailureMarksActiveSubscriptionPastDue() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/{id}/pay", pastDueInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus").value("PAID"))
                .andExpect(jsonPath("$.subscriptionStatus").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/invoices/{id}/pay", failedInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"FAILURE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("FAILED"))
                .andExpect(jsonPath("$.invoiceStatus").value("FAILED"))
                .andExpect(jsonPath("$.subscriptionStatus").value("PAST_DUE"));
    }

    @Test
    void failedInvoiceCanBeRetriedSuccessfullyButPaidInvoiceCannot() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/{id}/pay", failedInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"FAILURE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus").value("FAILED"));

        mockMvc.perform(post("/api/v1/invoices/{id}/pay", failedInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceStatus").value("PAID"))
                .andExpect(jsonPath("$.subscriptionStatus").value("ACTIVE"));

        mockMvc.perform(post("/api/v1/invoices/{id}/pay", failedInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsInvalidSimulationAndEnforcesRolesAndTenant() throws Exception {
        mockMvc.perform(post("/api/v1/invoices/{id}/pay", openInvoice.getId())
                        .header("Authorization", bearer(acmeAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"MAYBE\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/invoices/{id}/pay", openInvoice.getId())
                        .header("Authorization", bearer(acmeUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/invoices/{id}/pay", openInvoice.getId())
                        .header("Authorization", bearer(globexAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulate\":\"SUCCESS\"}"))
                .andExpect(status().isNotFound());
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
                "Plan " + UUID.randomUUID(),
                "PLAN-" + UUID.randomUUID(),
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

    private Invoice createInvoice(Subscription subscription, InvoiceStatus status) {
        return invoiceRepository.saveAndFlush(new Invoice(
                subscription.getTenantId(),
                subscription.getCustomer(),
                subscription.getId(),
                "INV-" + UUID.randomUUID().toString().substring(0, 8),
                subscription.getCurrentPeriodStart(),
                subscription.getCurrentPeriodEnd(),
                "INR",
                new BigDecimal("100.00"),
                new BigDecimal("18.00"),
                new BigDecimal("18.00"),
                new BigDecimal("118.00"),
                status,
                Instant.now().plusSeconds(86400)));
    }

    private String uniqueEmail() {
        return "payment-" + UUID.randomUUID() + "@test.local";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(String accessToken) {
    }
}
