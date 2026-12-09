package ng.yoonsu.blog.sitemap.service;

import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.post.domain.Post;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriUtils;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SitemapService {
    private static final String CACHE_KEY = "blog:sitemap";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;
    private final Object mutex = new Object();
    private final BoardRepository boardRepository;

    @Value("${BASE_URL:http://localhost:3000}")
    private String baseUrl;

    @Value("#{'${BLOG_DEBUG:}' == 'true'}")
    private boolean isDebug;

    public String getSitemap() throws XMLStreamException {
        String sitemap = redisTemplate.opsForValue().get(CACHE_KEY);

        if (sitemap != null && !isDebug) {
            return sitemap;
        }

        synchronized (mutex) {
            sitemap = redisTemplate.opsForValue().get(CACHE_KEY);

            if (sitemap == null || isDebug) {
                sitemap = generateSitemap();

                redisTemplate.opsForValue().set(CACHE_KEY, sitemap,
                        CACHE_TTL);
            }

            return sitemap;
        }
    }

    private String generateSitemap() throws XMLStreamException {
        var boards = boardRepository.findAllWithPostsByOrderByCreatedAtAsc().stream()
                .filter(board -> board.isPublic())
                .toList();
        Instant latestPostUpdate = boards.stream()
                .flatMap(board -> board.getPosts().stream())
                .filter(post -> post.getDeletedAt() == null)
                .map(SitemapService::postLastModified)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);

        StringWriter output = new StringWriter();
        XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(output);
        try {
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeCharacters("\n");
            xml.writeStartElement("urlset");
            xml.writeDefaultNamespace("http://www.sitemaps.org/schemas/sitemap/0.9");

            String siteUrl = baseUrl.replaceFirst("/+$", "");
            writeUrl(xml, siteUrl + "/", latestPostUpdate, 4);
            writeUrl(xml, siteUrl + "/login", null, 4);
            writeUrl(xml, siteUrl + "/register", null, 4);
            xml.writeCharacters("\n");

            for (var board : boards) {
                String boardUrl = siteUrl + "/" + UriUtils.encodePathSegment(board.getUrl(), StandardCharsets.UTF_8);
                var posts = board.getPosts().stream()
                        .filter(post -> post.getDeletedAt() == null)
                        .toList();
                Instant boardLastModified = posts.stream()
                        .map(SitemapService::postLastModified)
                        .filter(Objects::nonNull)
                        .max(Comparator.naturalOrder())
                        .orElse(board.getCreatedAt());
                writeUrl(xml, boardUrl, boardLastModified, 4);

                for (var post : posts) {
                    writeUrl(xml, boardUrl + "/" + post.getId(), postLastModified(post), 8);
                }
            }

            xml.writeCharacters("\n");
            xml.writeEndElement();
            xml.writeEndDocument();
            return output.toString();
        } finally {
            xml.close();
        }
    }

    private static Instant postLastModified(Post post) {
        return post.getUpdatedAt() == null ? post.getCreatedAt() : post.getUpdatedAt();
    }

    private static void writeUrl(XMLStreamWriter xml, String url, Instant lastModified, int spaces)
            throws XMLStreamException {
        String entryIndent = "\n" + " ".repeat(spaces);
        String fieldIndent = entryIndent + "    ";
        xml.writeCharacters(entryIndent);
        xml.writeStartElement("url");
        xml.writeCharacters(fieldIndent);
        xml.writeStartElement("loc");
        xml.writeCharacters(url);
        xml.writeEndElement();

        if (lastModified != null) {
            xml.writeCharacters(fieldIndent);
            xml.writeStartElement("lastmod");
            xml.writeCharacters(lastModified.toString());
            xml.writeEndElement();
        }

        xml.writeCharacters(entryIndent);
        xml.writeEndElement();
    }
}
