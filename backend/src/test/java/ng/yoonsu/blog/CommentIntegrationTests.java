package ng.yoonsu.blog;

import jakarta.persistence.EntityManager;
import ng.yoonsu.blog.board.domain.Board;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.comment.domain.Comment;
import ng.yoonsu.blog.comment.repository.CommentRepository;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.domain.User;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static ng.yoonsu.blog.ApiIntegrationTestSupport.loggedInAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite::memory:",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class CommentIntegrationTests {
    private static final String ROUTE = "/api/boards/{boardSlug}/posts/{postId}/comments";
    private static final String BOARD_SLUG = "comment-board";
    private static final String ENDPOINT = ROUTE.replace("{boardSlug}", BOARD_SLUG);

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository users;
    @Autowired private BoardRepository boards;
    @Autowired private PostRepository posts;
    @Autowired private CommentRepository comments;
    @Autowired private EntityManager entityManager;

    private MockMvc mvc;
    private User author;
    private Post article;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        author = new User("comment-author", "test-hash");
        author.setNickname("게시글 작성자");
        users.save(author);
        var board = boards.save(new Board("게시판", BOARD_SLUG, author.getId(), true));
        article = posts.saveAndFlush(new Post(author, board, "게시글", "본문"));
    }

    @Test
    void signedInAuthorCanCommentWithContentOnly() throws Exception {
        mvc.perform(post(ENDPOINT, article.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"content":"작성자 댓글"}
                                """))
                .andExpect(status().isCreated());

        mvc.perform(get(ENDPOINT, article.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments.length()").value(1))
                .andExpect(jsonPath("$.data.comments[0].id").isNumber())
                .andExpect(jsonPath("$.data.comments[0].parentId").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].nickname").value("게시글 작성자"))
                .andExpect(jsonPath("$.data.comments[0].content").value("작성자 댓글"))
                .andExpect(jsonPath("$.data.comments[0].isGuest").value(false))
                .andExpect(jsonPath("$.data.comments[0].isPostAuthor").value(true))
                .andExpect(jsonPath("$.data.comments[0].createdAt").isString());
    }

    @Test
    void guestCommentExposesOnlyTheFirst16BitsOfTheIpAddress() throws Exception {
        mvc.perform(post(ENDPOINT, article.getId()).with(request -> {
                            request.setRemoteAddr("203.0.113.42");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nickname":"방문자","password":"guest-password","content":"비회원 댓글"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("guest-password", "203.0.113.42"));

        mvc.perform(get(ENDPOINT, article.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments[0].nickname").value("방문자"))
                .andExpect(jsonPath("$.data.comments[0].content").value("비회원 댓글"))
                .andExpect(jsonPath("$.data.comments[0].isGuest").value(true))
                .andExpect(jsonPath("$.data.comments[0].isPostAuthor").value(false))
                .andExpect(jsonPath("$.data.comments[0].ipPrefix").value("203.0"))
                .andExpect(jsonPath("$.data.comments[0].password").doesNotHaveJsonPath())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("guest-password", "203.0.113.42"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"password\":\"guest-password\",\"content\":\"댓글\"}",
            "{\"nickname\":\"방문자\",\"content\":\"댓글\"}"
    })
    void guestCommentRequiresNicknameAndPassword(String body) throws Exception {
        mvc.perform(post(ENDPOINT, article.getId()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(comments.count()).isZero();
    }

    @Test
    void replyToTopLevelCommentIsNestedUnderItsParent() throws Exception {
        var root = saveComment(null);
        mvc.perform(post(ENDPOINT, article.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"parent_id":%d,"content":"첫 번째 대댓글"}
                                """.formatted(root.getId())))
                .andExpect(status().isCreated());

        entityManager.flush();
        entityManager.clear();
        mvc.perform(get(ENDPOINT, article.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments.length()").value(1))
                .andExpect(jsonPath("$.data.comments[0].replies.length()").value(1))
                .andExpect(jsonPath("$.data.comments[0].replies[0].parentId").value(root.getId()))
                .andExpect(jsonPath("$.data.comments[0].replies[0].content").value("첫 번째 대댓글"))
                .andExpect(jsonPath("$.data.comments[0].replies[0].replies").doesNotHaveJsonPath());
        mvc.perform(get(ENDPOINT + "/{commentId}", article.getId(), root.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments[0].replies[0].content").value("첫 번째 대댓글"));
    }

    @Test
    void rejectsCommentRequestsWhenThePostBelongsToAnotherBoard() throws Exception {
        var otherBoard = boards.save(new Board("다른 게시판", "other-comment-board", author.getId(), true));
        var root = saveComment(null);

        mvc.perform(get(ROUTE, otherBoard.getUrl(), article.getId())).andExpect(status().isNotFound());
        mvc.perform(get(ROUTE + "/{commentId}", otherBoard.getUrl(), article.getId(), root.getId()))
                .andExpect(status().isNotFound());
        mvc.perform(post(ROUTE, otherBoard.getUrl(), article.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"다른 게시판 댓글\"}"))
                .andExpect(status().isNotFound());
        assertThat(comments.count()).isEqualTo(1);
    }

    @Test
    void rejectsReplyToAnotherReplyWithoutSaving() throws Exception {
        var reply = saveComment(saveComment(null));

        mvc.perform(post(ENDPOINT, article.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"parent_id":%d,"content":"두 번째 단계"}
                                """.formatted(reply.getId())))
                .andExpect(status().isBadRequest());

        assertThat(comments.count()).isEqualTo(2);
    }

    private Comment saveComment(Comment parent) {
        return comments.saveAndFlush(new Comment(parent, author, article, "기존 댓글", null, null, null, true));
    }
}
