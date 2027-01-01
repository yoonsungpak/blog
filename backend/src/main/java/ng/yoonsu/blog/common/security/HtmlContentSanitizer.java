package ng.yoonsu.blog.common.security;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

public final class HtmlContentSanitizer {
    private static final Pattern TEXT_STYLE = Pattern.compile(
            "(?:font-size\\s*:\\s*(?:12|14|16|18|20|24|28|32)px|"
                    + "(?:color|background-color)\\s*:\\s*#[a-fA-F0-9]{6})");
    private static final Pattern RGB_TEXT_STYLE = Pattern.compile(
            "(color|background-color)\\s*:\\s*rgb\\(\\s*([0-9]{1,3})\\s*,"
                    + "\\s*([0-9]{1,3})\\s*,\\s*([0-9]{1,3})\\s*\\)");

    private static final PolicyFactory CONTENT_POLICY = new HtmlPolicyBuilder()
            .allowElements("p", "br", "h2", "h3", "strong", "em", "b", "i",
                    "ul", "ol", "li", "blockquote", "pre", "code", "a", "img", "span", "figure", "figcaption", "small")
            .allowAttributes("data-link-preview").matching((element, attribute, value) -> "true".equals(value) ? value : null)
            .onElements("figure")
            .allowAttributes("data-youtube-id").matching(Pattern.compile("[A-Za-z0-9_-]{11}")).onElements("figure")
            .allowAttributes("href").onElements("a")
            .allowAttributes("style").matching((element, attribute, value) -> sanitizeTextStyle(value))
            .onElements("span")
            .allowAttributes("src").matching((element, attribute, value) -> sanitizeImageSource(value))
            .onElements("img")
            .allowAttributes("width", "height").matching(Pattern.compile("[1-9][0-9]{0,4}")).onElements("img")
            .allowUrlProtocols("http", "https")
            .toFactory();

    private HtmlContentSanitizer() {}

    public static String sanitize(String content) {
        return CONTENT_POLICY.sanitize(content);
    }

    private static String sanitizeTextStyle(String value) {
        var result = new StringJoiner("; ");
        for (String declaration : value.split(";")) {
            String trimmed = declaration.trim();
            if (TEXT_STYLE.matcher(trimmed).matches()) {
                result.add(trimmed);
                continue;
            }

            var rgb = RGB_TEXT_STYLE.matcher(trimmed);
            if (rgb.matches()) {
                int red = Integer.parseInt(rgb.group(2));
                int green = Integer.parseInt(rgb.group(3));
                int blue = Integer.parseInt(rgb.group(4));
                if (red <= 255 && green <= 255 && blue <= 255) {
                    result.add("%s: #%02x%02x%02x".formatted(rgb.group(1), red, green, blue));
                }
            }
        }
        return result.length() == 0 ? null : result.toString();
    }

    private static String sanitizeImageSource(String value) {
        try {
            var uri = new URI(value);
            if (value.startsWith("/") && !value.startsWith("//")) {
                return value;
            }
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) {
                return value;
            }
        } catch (URISyntaxException e) {
            return null;
        }
        return null;
    }
}
