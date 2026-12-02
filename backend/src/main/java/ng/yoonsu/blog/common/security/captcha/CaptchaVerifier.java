package ng.yoonsu.blog.common.security.captcha;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import ng.yoonsu.blog.common.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class CaptchaVerifier {
    private static final Logger log = LoggerFactory.getLogger(CaptchaVerifier.class);
    public static final String TOKEN_HEADER = "X-Captcha-Token";
    private static final String HCAPTCHA_TEST_SECRET = "0x0000000000000000000000000000000000000000";
    private static final String TURNSTILE_TEST_SECRET = "1x0000000000000000000000000000000AA";
    private static final Set<String> TOKEN_ERROR_CODES = Set.of(
            "missing-input-response", "invalid-input-response", "expired-input-response", "already-seen-response",
            "bad-request", "timeout-or-duplicate", "invalid-or-already-seen-response");
    private static final Set<String> WARNING_ERROR_CODES = Set.of(
            "missing-input-secret", "invalid-input-secret", "sitekey-secret-mismatch",
            "not-using-dummy-passcode", "internal-error");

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
        var operation = action == null ? "registration" : action;
        boolean turnstileTest = TURNSTILE_TEST_SECRET.equals(secret);
        if (required && (turnstileTest || HCAPTCHA_TEST_SECRET.equals(secret))) {
            log.warn("CAPTCHA verification failed: operation={}, reason=test_secret_in_required_mode", operation);
            throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
        }
        if (secret.isBlank()) {
            if (required) {
                log.warn("CAPTCHA verification failed: operation={}, reason=missing_secret", operation);
                throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
            }
            return;
        }
        if (token == null || token.isBlank()) {
            log.info("CAPTCHA verification failed: operation={}, reason=missing_token", operation);
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }
        if (token.length() > maxTokenLength) {
            log.info("CAPTCHA verification failed: operation={}, reason=token_too_long", operation);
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
        } catch (RestClientResponseException e) {
            log.warn("CAPTCHA verification failed: operation={}, reason=provider_http_error, status={}",
                    operation, e.getStatusCode().value());
            throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
        } catch (RestClientException e) {
            log.warn("CAPTCHA verification failed: operation={}, reason=provider_request_failed, error={}",
                    operation, e.getClass().getSimpleName());
            throw new BusinessException(CaptchaErrorCode.UNAVAILABLE);
        }
        if (result == null) {
            log.warn("CAPTCHA verification failed: operation={}, reason=empty_provider_response", operation);
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }
        if (!result.success()) {
            var codes = result.errorCodes() == null ? List.of() : result.errorCodes().stream()
                    .filter(code -> code != null && (TOKEN_ERROR_CODES.contains(code) || WARNING_ERROR_CODES.contains(code)))
                    .distinct().toList();
            var level = codes.stream().anyMatch(WARNING_ERROR_CODES::contains) ? Level.WARN : Level.INFO;
            log.atLevel(level).log("CAPTCHA verification failed: operation={}, reason=provider_rejected, codes={}",
                    operation, codes);
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }
        boolean actionMatches = action == null || action.equals(result.action())
                || (turnstileTest && result.action() == null && "example.com".equals(result.hostname()));
        if (!actionMatches) {
            log.info("CAPTCHA verification failed: operation={}, reason=action_mismatch", operation);
            throw new BusinessException(CaptchaErrorCode.INVALID);
        }
    }

    private record Verification(boolean success, String action, String hostname,
                                @JsonProperty("error-codes") List<String> errorCodes) {}
}
