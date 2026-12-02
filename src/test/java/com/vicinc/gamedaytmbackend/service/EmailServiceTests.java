package com.vicinc.gamedaytmbackend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.vicinc.gamedaytmbackend.config.AppProperties;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class EmailServiceTests {

    @Test
    @SuppressWarnings("unchecked")
    void sendActivationInviteViaResendReturnsSentOn2xxResponse() throws Exception {
        AppProperties props = new AppProperties();
        props.setMailApiKey("re_test_123");
        props.setMailFrom("noreply@example.com");
        props.setMailApiUrl("https://api.resend.com/emails");

        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn("{\"id\":\"email_123\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

        EmailService service = new EmailService(null, props, "", httpClient);
        EmailService.EmailDispatchResult result = service.sendActivationInvite(
                "player@example.com",
                "Alice",
                "alice",
                "https://shimmering-wisp-762a8b.netlify.app/activate?token=abc"
        );

        assertThat(result.sent()).isTrue();
        assertThat(result.emailStatus()).isEqualTo(EmailService.STATUS_SENT);
        assertThat(result.statusMessage()).contains("player@example.com");

        ArgumentCaptor<HttpRequest> reqCaptor = ArgumentCaptor.forClass(HttpRequest.class);
        verify(httpClient).send(reqCaptor.capture(), any(HttpResponse.BodyHandler.class));
        HttpRequest sentRequest = reqCaptor.getValue();
        assertThat(sentRequest.uri().toString()).isEqualTo("https://api.resend.com/emails");
        assertThat(sentRequest.headers().firstValue("Authorization")).contains("Bearer re_test_123");
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendActivationInviteViaResendReturnsFailedWithRealReasonOnApiError() throws Exception {
        AppProperties props = new AppProperties();
        props.setMailApiKey("re_test_123");
        props.setMailFrom("noreply@gamedaytm.local");

        HttpClient httpClient = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(403);
        when(response.body()).thenReturn("{\"statusCode\":403,\"message\":\"The gamedaytm.local domain is not verified.\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(response);

        EmailService service = new EmailService(null, props, "", httpClient);
        EmailService.EmailDispatchResult result = service.sendActivationInvite(
                "player@example.com",
                "Bob",
                "bob",
                "https://shimmering-wisp-762a8b.netlify.app/activate?token=xyz"
        );

        assertThat(result.sent()).isFalse();
        assertThat(result.emailStatus()).isEqualTo(EmailService.STATUS_FAILED);
        assertThat(result.statusMessage()).contains("The gamedaytm.local domain is not verified.");
    }

    @Test
    void sendActivationInviteReturnsNotConfiguredWhenNoProviderIsSet() {
        AppProperties props = new AppProperties();
        HttpClient httpClient = mock(HttpClient.class);

        EmailService service = new EmailService(null, props, "", httpClient);
        EmailService.EmailDispatchResult result = service.sendActivationInvite(
                "player@example.com",
                "Charlie",
                "charlie",
                "https://shimmering-wisp-762a8b.netlify.app/activate?token=123"
        );

        assertThat(result.sent()).isFalse();
        assertThat(result.emailStatus()).isEqualTo(EmailService.STATUS_NOT_CONFIGURED);
        assertThat(result.statusMessage()).contains("MAIL_API_KEY");
    }
}
