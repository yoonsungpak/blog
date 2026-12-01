package ng.yoonsu.blog.common.security.captcha;

import ng.yoonsu.blog.common.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CaptchaVerifierTests {
    @Test
    void validatesRegistrationWithTheConfiguredHcaptchaSiteKey() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.hcaptcha.com/siteverify"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string("secret=secret&response=token&sitekey=registration-site"))
                .andRespond(withSuccess("{\"success\":true}", MediaType.APPLICATION_JSON));

        new CaptchaVerifier("secret", "registration-site", "", true, builder.build()).verifyRegistration("token");
        server.verify();
    }

    @Test
    void rejectsATurnstileTokenForAnotherAction() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://challenges.cloudflare.com/turnstile/v0/siteverify"))
                .andRespond(withSuccess("{\"success\":true,\"action\":\"guest_comment\"}", MediaType.APPLICATION_JSON));

        var verifier = new CaptchaVerifier("", "", "secret", true, builder.build());
        assertThatThrownBy(() -> verifier.verifyTurnstile("token", "login"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CaptchaErrorCode.INVALID.getMessage());
        server.verify();
    }

    @Test
    void acceptsTheOfficialTurnstileTestResponseOnlyWithTheTestSecret() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://challenges.cloudflare.com/turnstile/v0/siteverify"))
                .andRespond(withSuccess("{\"success\":true,\"hostname\":\"example.com\"}", MediaType.APPLICATION_JSON));

        var secret = "1x0000000000000000000000000000000AA";
        new CaptchaVerifier("", "", secret, false, builder.build()).verifyTurnstile("dummy-token", "login");
        server.verify();

        assertThatThrownBy(() -> new CaptchaVerifier("", "", secret, true, builder.build())
                .verifyTurnstile("dummy-token", "login"))
                .hasMessage(CaptchaErrorCode.UNAVAILABLE.getMessage());
    }

    @Test
    void rejectsMissingTokensAndMissingRequiredCredentials() {
        var verifier = new CaptchaVerifier("", "", "secret", true, RestClient.create());

        assertThatThrownBy(() -> verifier.verifyTurnstile(null, "login"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CaptchaErrorCode.INVALID.getMessage());
        assertThatThrownBy(() -> verifier.verifyRegistration("token"))
                .isInstanceOf(BusinessException.class)
                .hasMessage(CaptchaErrorCode.UNAVAILABLE.getMessage());
    }
}
