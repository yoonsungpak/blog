package ng.yoonsu.blog.common.security.captcha;

import java.time.Duration;
import ng.yoonsu.blog.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class CaptchaVerifier {
    public static final String TOKEN_HEADER = "X-Captcha-Token";
    private static final String HCAPTCHA_TEST_SECRET = "0x0000000000000000000000000000000000000000";
    private static final String TURNSTILE_TEST_SECRET = "1x0000000000000000000000000000000AA";

    private final String hcaptchaSecret;
    private final String hcaptchaSiteKey;
    private final String turnstileSecret;
    private final boolean required;
    private final RestClient client;

    @Autowired
    public CaptchaVerifier(@Value("${blog.captcha.hcaptcha-secret}") String hcaptchaSecret,
                           @Value("${blog.captcha.hcaptcha-site-key}") String hcaptchaSiteKey,
                           @Value("${blog.captcha.turnstile-secret}") String turnstileSecret,
                           @Value("${blog.captcha.required}") boolean required) {
        this(hcaptchaSecret, hcaptchaSiteKey, turnstileSecret, required, createClient());
    }

    CaptchaVerifier(String hcaptchaSecret, String hcaptchaSiteKey, String turnstileSecret,
                    boolean required, RestClient client) {
        this.hcaptchaSecret = hcaptchaSecret;
        this.hcaptchaSiteKey = hcaptchaSiteKey;
        this.turnstileSecret = turnstileSecret;
        this.required = required;
        this.client = client;
    }

    private static RestClient createClient() {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().requestFactory(factory).build();
    }

    public void verifyRegistration(String token) {
        verify("https://api.hcaptcha.com/siteverify", hcaptchaSecret, token, 8192, null, hcaptchaSiteKey);
    }

    public void verifyTurnstile(String token, String action) {
        verify("https://challenges.cloudflare.com/turnstile/v0/siteverify", turnstileSecret, token, 2048, action, null);
    }

    private void verify(String url, String secret, String token, int maxTokenLength, String action, String siteKey) {
        boolean turnstileTest = TURNSTILE_TEST_SECRET.equals(secret);
        if (required && (turnstileTest || HCAPTCHA_TEST_SECRET.equals(secret))) {
            throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
        }
        if (secret.isBlank()) {
            if (required) throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
            return;
        }
        if (token == null || token.isBlank() || token.length() > maxTokenLength) {
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }

        var fields = new LinkedMultiValueMap<String, String>();
        fields.add("secret", secret);
        fields.add("response", token);
        if (siteKey != null && !siteKey.isBlank()) fields.add("sitekey", siteKey);

        Verification result;
        try {
            result = client.post().uri(url)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(fields).retrieve().body(Verification.class);
        } catch (RestClientException e) {
            throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
        }
        boolean actionMatches = result != null && (action == null || action.equals(result.action())
                || (turnstileTest && result.action() == null && "example.com".equals(result.hostname())));
        if (result == null || !result.success() || !actionMatches) {
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }
    }

    private record Verification(boolean success, String action, String hostname) {}
}
