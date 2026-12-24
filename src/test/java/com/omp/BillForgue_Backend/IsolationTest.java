package com.omp.BillForgue_Backend;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

class IsolationTest extends ApiTestBase {

    private static final String PLAN_JSON = """
            {"name":"Starter","code":"S1","billingInterval":"MONTHLY","basePrice":499.00,
             "currency":"INR","includedUnits":1000,"overagePricePerUnit":0.5,
             "trialDays":0,"active":true}
            """;

    @Test
    void otherTenantCannotReadOrDeletePlans() throws Exception {
        String owner = newTenant("A" + suffix());
        String other = newTenant("B" + suffix());
        long planId = id(send(HttpMethod.POST, "/api/v1/plans", owner, PLAN_JSON, 201));

        send(HttpMethod.GET, "/api/v1/plans/" + planId, other, null, 404);
        send(HttpMethod.DELETE, "/api/v1/plans/" + planId, other, null, 404);
        send(HttpMethod.GET, "/api/v1/plans/" + planId, owner, null, 200);
    }
}
