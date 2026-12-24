package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import tools.jackson.databind.ObjectMapper;

class BillingFlowTest extends ApiTestBase {

    private static final String PLAN_JSON = """
            {"name":"Starter","code":"S1","billingInterval":"MONTHLY","basePrice":499.00,
             "currency":"INR","includedUnits":1000,"overagePricePerUnit":0.5,
             "trialDays":0,"active":true}
            """;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void usageInvoiceAndPaymentFlow() throws Exception {
        String token = newTenant("Bill" + suffix());
        long planId = id(send(HttpMethod.POST, "/api/v1/plans", token, PLAN_JSON, 201));
        long customerId = id(send(HttpMethod.POST, "/api/v1/customers", token,
                """
                {"name":"Ravi","email":"r-%s@t.com"}
                """.formatted(suffix()), 201));
        long subscriptionId = id(send(HttpMethod.POST, "/api/v1/subscriptions", token,
                """
                {"customerId":%d,"planId":%d}
                """.formatted(customerId, planId), 201));

        String usage = """
                {"subscriptionId":%d,"metric":"api_calls","quantity":1200}
                """.formatted(subscriptionId);
        String idempotencyKey = "replay-" + suffix();
        send(HttpMethod.POST, "/api/v1/usage", token, usage, 201,
                "Idempotency-Key", idempotencyKey);
        send(HttpMethod.POST, "/api/v1/usage", token, usage, 200,
                "Idempotency-Key", idempotencyKey);

        String invoice = send(HttpMethod.POST, "/api/v1/invoices/generate", token,
                """
                {"subscriptionId":%d}
                """.formatted(subscriptionId), 201);
        assertEquals(706.82, objectMapper.readTree(invoice).get("total").doubleValue(), 0.001);
        send(HttpMethod.POST, "/api/v1/invoices/generate", token,
                """
                {"subscriptionId":%d}
                """.formatted(subscriptionId), 409);

        long invoiceId = id(invoice);
        send(HttpMethod.POST, "/api/v1/invoices/" + invoiceId + "/pay", token,
                "{\"simulate\":\"FAILURE\"}", 200);
        String pastDue = send(HttpMethod.GET, "/api/v1/subscriptions/" + subscriptionId,
                token, null, 200);
        assertEquals("PAST_DUE", objectMapper.readTree(pastDue).get("status").stringValue());

        send(HttpMethod.POST, "/api/v1/invoices/" + invoiceId + "/pay", token,
                "{\"simulate\":\"SUCCESS\"}", 200);
        String active = send(HttpMethod.GET, "/api/v1/subscriptions/" + subscriptionId,
                token, null, 200);
        assertEquals("ACTIVE", objectMapper.readTree(active).get("status").stringValue());

        send(HttpMethod.POST, "/api/v1/invoices/" + invoiceId + "/pay", token,
                "{\"simulate\":\"SUCCESS\"}", 409);
    }
}
