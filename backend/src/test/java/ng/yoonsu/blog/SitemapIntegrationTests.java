package ng.yoonsu.blog;

import jakarta.persistence.EntityManagerFactory;
import ng.yoonsu.blog.board.domain.Board;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.repository.PostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

@TestPropertySource(properties = {
        "BASE_URL=https://blog.example/",
        "BLOG_DEBUG=false",
        "spring.jpa.open-in-view=false"
})
class SitemapIntegrationTests extends ApiIntegrationTestSupport {
    private static final Map<String, String> NAMESPACES =
            Map.of("s", "http://www.sitemaps.org/schemas/sitemap/0.9");

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private StringRedisTemplate redisTemplate;

    private ValueOperations<String, String> cache;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void mockCache() {
        cache = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(cache);
    }

    @Test
    void loadsPostsAndPublishesOnlyPublicLiveUrls() throws Exception {
        var publicBoard = boardRepository.save(new Board("Public", "public-board", "admin", true));
        var privateBoard = boardRepository.save(new Board("Private", "private-board", "admin", false));
        var live = postRepository.save(new Post(null, publicBoard, "Live", "Content"));
        var deleted = new Post(null, publicBoard, "Deleted", "Content");
        deleted.setDeletedAt(Instant.now());
        postRepository.save(deleted);
        postRepository.save(new Post(null, privateBoard, "Private", "Content"));
        jdbcTemplate.update("update posts set updated_at = null where id = ?", live.getId());

        var loadedBoard = boardRepository.findAllWithPostsByOrderByCreatedAtAsc().stream()
                .filter(board -> board.getId().equals(publicBoard.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(entityManagerFactory.getPersistenceUnitUtil().isLoaded(loadedBoard, "posts")).isTrue();
        assertThat(loadedBoard.getPosts()).extracting(Post::getId).containsExactly(live.getId(), deleted.getId());
        String lastModified = loadedBoard.getPosts().get(0).getCreatedAt().toString();

        var response = mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(xpath("/s:urlset/s:url", NAMESPACES).nodeCount(5))
                .andExpect(xpath("/s:urlset/s:url[1]/s:loc", NAMESPACES).string("https://blog.example/"))
                .andExpect(xpath("/s:urlset/s:url[1]/s:lastmod", NAMESPACES).string(lastModified))
                .andExpect(xpath("/s:urlset/s:url[4]/s:loc", NAMESPACES)
                        .string("https://blog.example/public-board"))
                .andExpect(xpath("/s:urlset/s:url[5]/s:loc", NAMESPACES)
                        .string("https://blog.example/public-board/" + live.getId()))
                .andExpect(xpath("/s:urlset/s:url[5]/s:lastmod", NAMESPACES).string(lastModified))
                .andReturn()
                .getResponse();

        assertThat(response.getContentAsString()).contains(
                "\n    </url>\n\n    <url>\n        <loc>https://blog.example/public-board</loc>",
                "\n        <url>\n            <loc>https://blog.example/public-board/"
                        + live.getId() + "</loc>\n            <lastmod>" + lastModified
                        + "</lastmod>\n        </url>");

        verify(cache).set(eq("blog:sitemap"), anyString(), eq(Duration.ofMinutes(10)));
    }

    @Test
    void returnsCachedXml() throws Exception {
        String cachedXml = "<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\"/>";
        when(cache.get("blog:sitemap")).thenReturn(cachedXml);

        mvc.perform(get("/sitemap.xml"))
                .andExpect(status().isOk())
                .andExpect(content().string(cachedXml));
    }
}
