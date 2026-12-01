package com.moneyhad.service;

import com.moneyhad.exception.EmailDeliveryException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class EmailServiceTest {

    @Test
    void brevoProvider_sendsVerificationEmailViaHttpsRestApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailService service = new EmailService(
                null, builder.build(), "brevo", "", "brevo-key-123", "noreply@finora.ai", "Finora AI"
        );

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "brevo-key-123"))
                .andExpect(content().string(containsString("noreply@finora.ai")))
                .andExpect(content().string(containsString("user@example.com")))
                .andExpect(content().string(containsString("482913")))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body("{\"messageId\":\"123\"}"));

        assertDoesNotThrow(() -> service.sendVerificationOtp("user@example.com", "482913"));
        server.verify();
    }

    @Test
    void brevoProvider_throwsWhenApiKeyOrSenderMissing() {
        EmailService missingKey = new EmailService(
                null, RestClient.builder().build(), "brevo", "", "", "noreply@finora.ai", "Finora AI"
        );
        assertThrows(EmailDeliveryException.class, () -> missingKey.sendVerificationOtp("u@e.com", "123456"));

        EmailService missingSender = new EmailService(
                null, RestClient.builder().build(), "brevo", "", "key", "", "Finora AI"
        );
        assertThrows(EmailDeliveryException.class, () -> missingSender.sendPasswordResetOtp("u@e.com", "123456"));
    }

    @Test
    void brevoProvider_rejectsAuthQuotaAndTimeoutErrorsNeverReportingSuccess() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailService service = new EmailService(
                null, builder.build(), "brevo", "", "bad-key", "noreply@finora.ai", "Finora AI"
        );

        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThrows(EmailDeliveryException.class, () -> service.sendVerificationOtp("u@e.com", "111111"));

        server.reset();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        assertThrows(EmailDeliveryException.class, () -> service.sendPasswordResetOtp("u@e.com", "222222"));

        server.reset();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andRespond(req -> { throw new ResourceAccessException("Read timed out"); });
        assertThrows(EmailDeliveryException.class, () -> service.sendVerificationOtp("u@e.com", "333333"));
    }
}
