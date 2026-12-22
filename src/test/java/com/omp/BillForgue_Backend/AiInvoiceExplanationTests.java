package com.omp.BillForgue_Backend;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import com.omp.billforgue.Common.AiNotConfiguredException;
import com.omp.billforgue.Common.AiUnavailableException;
import com.omp.billforgue.Common.ApiError;
import com.omp.billforgue.Common.BillingExceptionHandler;
import com.omp.billforgue.Service.AiClient;

class AiInvoiceExplanationTests {

    @Test
    void missingApiKeyIsReportedAsNotConfigured() {
        AiClient client = new AiClient("", "gemini-2.5-flash");

        AiNotConfiguredException exception = assertThrows(
                AiNotConfiguredException.class,
                () -> client.complete("system", "invoice data"));

        assertEquals("AI feature is not configured", exception.getMessage());
    }

    @Test
    void aiFailuresReturnGenericServiceUnavailableErrors() {
        BillingExceptionHandler handler = new BillingExceptionHandler();
        MockHttpServletRequest request = new MockHttpServletRequest(
                "POST", "/api/v1/invoices/1/explain");

        var response = handler.handleAiUnavailable(
                new AiUnavailableException(new IllegalStateException("sensitive provider detail")),
                request);

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, response.getStatusCode());
        ApiError body = response.getBody();
        assertEquals("AI service unavailable", body.message());
        assertEquals("SERVICE_UNAVAILABLE", body.error());
    }
}
