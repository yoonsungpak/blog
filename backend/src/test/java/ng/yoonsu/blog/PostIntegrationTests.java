package ng.yoonsu.blog;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import ng.yoonsu.blog.board.domain.Board;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static ng.yoonsu.blog.ApiIntegrationTestSupport.loggedInAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite::memory:",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@Transactional
class PostIntegrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BoardRepository boardRepository;

    @Autowired
    private PostRepository postRepository;

    @PersistenceContext
    private EntityManager entityManager;

    private MockMvc mvc;
    private Board board;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        board = boardRepository.save(new Board("게시판", "posts-test", "admin", true));
    }

    @Test
    void authorCanUpdateContentAndMovePostToPublicBoard() throws Exception {
        var author = saveUser(Role.WRITER);
        var target = boardRepository.save(new Board("공개 게시판", "target-board", "admin", true));
        var post = postRepository.saveAndFlush(new Post(author, board, "원래 제목", "원래 본문"));
        entityManager.clear();

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"board_id":"%d","title":"수정 제목","content":"<p>수정 본문</p><script>삭제</script>"}
                                """.formatted(target.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("POST_UPDATED"));

        entityManager.flush();
        entityManager.clear();
        var updated = postRepository.findById(post.getId()).orElseThrow();
        assertThat(updated.getBoard().getId()).isEqualTo(target.getId());
        assertThat(updated.getAuthor().getId()).isEqualTo(author.getId());
        assertThat(updated.getTitle()).isEqualTo("수정 제목");
        assertThat(updated.getContent()).isEqualTo("<p>수정 본문</p>");
    }

    @Test
    void postUpdatePreservesResizedImageDimensions() throws Exception {
        var author = saveUser(Role.WRITER);
        var post = postRepository.saveAndFlush(new Post(author, board, "이미지 크기", "원래 본문"));

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"<img src='https://example.com/image.png' width='320' height='180'><img src='https://example.com/other.png' width='75%' height='-5'>"}
                                """))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        var content = postRepository.findById(post.getId()).orElseThrow().getContent();
        assertThat(content).contains("width=\"320\"", "height=\"180\"")
                .doesNotContain("75%", "-5");
    }

    @Test
    void postUpdatePreservesLinkPreviewMarkup() throws Exception {
        var author = saveUser(Role.WRITER);
        var post = postRepository.saveAndFlush(new Post(author, board, "링크 미리보기", "원래 본문"));

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"<figure data-link-preview='true' onclick='alert(1)'><img src='https://example.com/cover.png'><figcaption><a href='https://example.com/'><strong>링크 제목</strong></a><span>설명</span><small>example.com</small></figcaption></figure><figure data-link-preview='true' data-youtube-id='M7lc1UVf-VE'><figcaption><a href='https://youtu.be/M7lc1UVf-VE'>YouTube</a></figcaption><iframe src='https://example.com/'></iframe></figure>"}
                                """))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        var content = postRepository.findById(post.getId()).orElseThrow().getContent();
        assertThat(content).contains("<figure data-link-preview=\"true\">", "<figcaption>",
                        "https://example.com/cover.png", "<strong>링크 제목</strong>", "<small>example.com</small>",
                        "data-youtube-id=\"M7lc1UVf-VE\"")
                .doesNotContain("onclick", "<iframe");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void adminCanUpdatePostsRegardlessOfAuthor(boolean hasAuthor) throws Exception {
        var admin = saveUser(Role.ADMIN);
        var author = hasAuthor ? saveUser(Role.WRITER) : null;
        var privateBoard = boardRepository.save(new Board("비공개 게시판", "private-update", "admin", false));
        var post = postRepository.saveAndFlush(new Post(author, privateBoard, "원래 제목", "원래 본문"));
        entityManager.clear();

        mvc.perform(patch("/api/posts/{id}", post.getId()).with(loggedInAs(admin.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"관리자가 수정한 제목\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("POST_UPDATED"));

        entityManager.flush();
        entityManager.clear();
        var updated = postRepository.findById(post.getId()).orElseThrow();
        assertThat(updated.getTitle()).isEqualTo("관리자가 수정한 제목");
        assertThat(updated.getContent()).isEqualTo("원래 본문");
        assertThat(updated.getBoard().getId()).isEqualTo(privateBoard.getId());
    }

    @Test
    void writerCannotUpdateAnotherAuthorsPostOrMoveOwnPostToPrivateBoard() throws Exception {
        var writer = saveUser(Role.WRITER);
        var other = saveUser(Role.ADMIN);
        var privateBoard = boardRepository.save(new Board("비공개 게시판", "private-destination", "admin", false));
        var ownPost = postRepository.save(new Post(writer, board, "본인 글", "본문"));
        var otherPost = postRepository.saveAndFlush(new Post(other, board, "다른 글", "본문"));
        entityManager.clear();

        mvc.perform(patch("/api/posts/{id}", otherPost.getId()).with(loggedInAs(writer.getId()))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"수정 시도\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(patch("/api/posts/{id}", ownPost.getId()).with(loggedInAs(writer.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"board_id\":\"%d\"}".formatted(privateBoard.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        assertThat(postRepository.findById(otherPost.getId()).orElseThrow().getTitle()).isEqualTo("다른 글");
        assertThat(postRepository.findById(ownPost.getId()).orElseThrow().getBoard().getId()).isEqualTo(board.getId());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void authorCanSoftDeleteOwnPostRegardlessOfRole(Role role) throws Exception {
        var author = saveUser(role);
        var post = postRepository.saveAndFlush(new Post(author, board, "삭제할 글", "본문"));
        entityManager.clear();

        mvc.perform(delete("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("POST_DELETED"));

        entityManager.flush();
        entityManager.clear();
        var deletedAt = postRepository.findById(post.getId()).orElseThrow().getDeletedAt();
        assertThat(deletedAt).isNotNull();

        mvc.perform(delete("/api/posts/{id}", post.getId()).with(loggedInAs(author.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
        assertThat(postRepository.findById(post.getId()).orElseThrow().getDeletedAt()).isEqualTo(deletedAt);
    }

    @Test
    void adminCanDeleteAnotherUsersPostAndPostWithoutAuthor() throws Exception {
        var author = saveUser(Role.WRITER);
        var admin = saveUser(Role.ADMIN);
        var authoredPost = postRepository.save(new Post(author, board, "작성자가 있는 글", "본문"));
        var anonymousPost = postRepository.saveAndFlush(new Post(null, board, "작성자가 없는 글", "본문"));
        entityManager.clear();

        for (var postId : new Long[]{authoredPost.getId(), anonymousPost.getId()}) {
            mvc.perform(delete("/api/posts/{id}", postId).with(loggedInAs(admin.getId())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("POST_DELETED"));
        }

        entityManager.flush();
        entityManager.clear();
        assertThat(postRepository.findAll()).hasSize(2).allSatisfy(post -> assertThat(post.getDeletedAt()).isNotNull());
    }

    @Test
    void anonymousAndNonOwnerCannotDeletePost() throws Exception {
        var author = saveUser(Role.VISITOR);
        var other = saveUser(Role.WRITER);
        var post = postRepository.saveAndFlush(new Post(author, board, "보호된 글", "본문"));
        entityManager.clear();

        mvc.perform(delete("/api/posts/{id}", post.getId()))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/posts/{id}", post.getId()).with(loggedInAs(other.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        assertThat(postRepository.findById(post.getId()).orElseThrow().getDeletedAt()).isNull();
    }

    @Test
    void anonymousUserCanReadPublicPost() throws Exception {
        var post = postRepository.save(new Post(null, board, "공개 글", "본문"));

        mvc.perform(get("/api/posts/{id}", post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.post.id").value(Math.toIntExact(post.getId())))
                .andExpect(jsonPath("$.data.post.title").value("공개 글"))
                .andExpect(jsonPath("$.data.post.content").value("본문"))
                .andExpect(jsonPath("$.data.post.createdAt").exists())
                .andExpect(jsonPath("$.data.post.boardUrl").value(board.getUrl()))
                .andExpect(jsonPath("$.data.post.boardName").value(board.getName()));
    }

    @Test
    void onlyAdminCanReadPrivatePost() throws Exception {
        var writer = saveUser(Role.WRITER);
        var admin = saveUser(Role.ADMIN);
        var privateBoard = boardRepository.save(new Board("비공개 게시판", "private-detail", "admin", false));
        var post = postRepository.save(new Post(writer, privateBoard, "비공개 글", "본문"));

        mvc.perform(get("/api/posts/{id}", post.getId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));

        mvc.perform(get("/api/posts/{id}", post.getId()).with(loggedInAs(writer.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));

        mvc.perform(get("/api/posts/{id}", post.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.post.title").value("비공개 글"));
    }

    @Test
    void missingAndDeletedPostsReturnNotFound() throws Exception {
        var admin = saveUser(Role.ADMIN);
        var deleted = new Post(null, board, "삭제된 글", "본문");
        deleted.setDeletedAt(Instant.now());
        postRepository.save(deleted);

        mvc.perform(get("/api/posts/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));

        mvc.perform(get("/api/posts/{id}", deleted.getId()).with(loggedInAs(admin.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    void anonymousUserListsOnlyPublicNonDeletedPostsAfterCursorInAscendingOrder() throws Exception {
        var author = saveUser(Role.WRITER);
        var privateBoard = boardRepository.save(new Board("비공개 게시판", "private-posts", "admin", false));
        postRepository.save(new Post(null, board, "커서 이전 글", "본문"));
        var cursor = postRepository.save(new Post(null, board, "커서 글", "본문"));
        var publicIds = new ArrayList<Integer>();
        for (int index = 0; index < 12; index++) {
            var post = postRepository.save(new Post(author, board, "공개 글 " + index, "본문"));
            publicIds.add(Math.toIntExact(post.getId()));
        }
        postRepository.save(new Post(null, privateBoard, "비공개 글", "본문"));
        var deleted = postRepository.saveAndFlush(new Post(null, board, "삭제한 글", "본문"));
        entityManager.createNativeQuery("update posts set deleted_at = :deletedAt where id = :id")
                .setParameter("deletedAt", Instant.now().toEpochMilli())
                .setParameter("id", deleted.getId())
                .executeUpdate();
        entityManager.clear();

        mvc.perform(get("/api/posts").param("last_id", cursor.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.posts[*].id").value(contains(publicIds.subList(0, 10).toArray(Integer[]::new))))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.posts[0].boardUrl").value(board.getUrl()))
                .andExpect(jsonPath("$.data.posts[0].boardName").value(board.getName()))
                .andExpect(jsonPath("$.data.posts[0].author").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.posts[0].authorId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.posts[0].board").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.data.posts[0].boardId").doesNotHaveJsonPath());

        mvc.perform(get("/api/posts").param("last_id", publicIds.get(9).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.posts[*].id").value(contains(publicIds.subList(10, 12).toArray(Integer[]::new))))
                .andExpect(jsonPath("$.data.hasNext").value(false));

        mvc.perform(get("/api/posts").param("last_id", publicIds.get(11).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.posts").isEmpty())
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "0", "-1", "9223372036854775808"})
    void invalidPostListCursorReturnsBadRequest(String cursor) throws Exception {
        mvc.perform(get("/api/posts").param("last_id", cursor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void missingPostListCursorReturnsBadRequest() throws Exception {
        mvc.perform(get("/api/posts"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"WRITER", "ADMIN"})
    void writerAndAdminCanCreatePost(Role role) throws Exception {
        var author = saveUser(role);

        mvc.perform(createPost("제목", "본문", board.getId().toString()).with(loggedInAs(author.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("POST_CREATED"));

        entityManager.flush();
        entityManager.clear();
        assertThat(postRepository.findAll()).singleElement().satisfies(post -> {
            assertThat(post.getId()).isNotNull();
            assertThat(post.getAuthor().getId()).isEqualTo(author.getId());
            assertThat(post.getBoard().getId()).isEqualTo(board.getId());
            assertThat(post.getTitle()).isEqualTo("제목");
            assertThat(post.getContent()).isEqualTo("본문");
            assertThat(post.getCreatedAt()).isNotNull();
            assertThat(post.getUpdatedAt()).isNotNull();
            assertThat(post.getDeletedAt()).isNull();
        });
    }

    @Test
    void anonymousRequestRequiresAuthentication() throws Exception {
        mvc.perform(createPost("제목", "본문", board.getId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        assertThat(postRepository.count()).isZero();
    }

    @Test
    void visitorCannotCreatePost() throws Exception {
        var visitor = saveUser(Role.VISITOR);

        mvc.perform(createPost("제목", "본문", board.getId().toString()).with(loggedInAs(visitor.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        assertThat(postRepository.count()).isZero();
    }

    @Test
    void deletedWriterCannotCreatePost() throws Exception {
        var writer = saveUser(Role.WRITER);
        writer.setDeletedAt(Instant.now());
        userRepository.save(writer);

        mvc.perform(createPost("제목", "본문", board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        assertThat(postRepository.count()).isZero();
    }

    @Test
    void writerCannotCreateBoard() throws Exception {
        var writer = saveUser(Role.WRITER);

        mvc.perform(post("/api/boards").with(loggedInAs(writer.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"새 게시판","url":"writer-board"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));

        assertThat(boardRepository.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"' ',본문,board", "제목,' ',board", "제목,본문,' '"})
    void blankRequiredFieldIsRejected(String title, String content, String boardId) throws Exception {
        var writer = saveUser(Role.WRITER);
        var rawBoardId = "board".equals(boardId) ? board.getId().toString() : boardId;

        mvc.perform(createPost(title, content, rawBoardId).with(loggedInAs(writer.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertThat(postRepository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-a-number", "-1"})
    void invalidOrMissingBoardIsRejected(String boardId) throws Exception {
        var writer = saveUser(Role.WRITER);

        mvc.perform(createPost("제목", "본문", boardId).with(loggedInAs(writer.getId())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOARD_NOT_FOUND"));

        assertThat(postRepository.count()).isZero();
    }

    @Test
    void storesOnlyAllowedPostContent() throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<p title='제거'><strong>본문</strong> "
                + "<a href='https://example.com'>링크</a> <a href='ftp://example.com'>FTP</a></p>"
                + "<script type='text/plain'>제거</script>";

        mvc.perform(createPost("제목", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isCreated());

        entityManager.clear();
        assertThat(postRepository.findAll()).singleElement().satisfies(post ->
                assertThat(post.getContent())
                        .isEqualTo("<p><strong>본문</strong> <a href=\"https://example.com\">링크</a> FTP</p>"));
    }

    @Test
    void storesOnlyAllowedTextStylesOnSpans() throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<p style='color:#123456'><span style='font-size: 20px; color: rgb(40, 83, 60);"
                + " background-color: #ffff99; position: fixed; font-size: 100px;"
                + " color: rgb(999, 0, 0); background-image: url(https://example.com/image.png)'"
                + " onclick='alert(1)'>본문</span></p>";

        mvc.perform(createPost("제목", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isCreated());

        entityManager.clear();
        assertThat(postRepository.findAll()).singleElement().satisfies(post ->
                assertThat(post.getContent()).isEqualTo(
                        "<p><span style=\"font-size: 20px; color: #28533c; background-color: #ffff99\">본문</span></p>"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/images/photo.png", "https://example.com/photo.png"})
    void storesAllowedImageSource(String source) throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<img src='%s' width='100'>".formatted(source);

        mvc.perform(createPost("제목", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isCreated());

        entityManager.clear();
        assertThat(postRepository.findAll()).singleElement().satisfies(post ->
                assertThat(post.getContent()).isEqualTo("<img src=\"%s\" width=\"100\" />".formatted(source)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"//example.com/photo.png", "http://example.com/photo.png", "photo.png"})
    void removesImagesWithDisallowedSources(String source) throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<p>본문</p><img src='%s'>".formatted(source);

        mvc.perform(createPost("제목", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isCreated());

        entityManager.clear();
        assertThat(postRepository.findAll()).singleElement().satisfies(post ->
                assertThat(post.getContent()).isEqualTo("<p>본문</p>"));
    }

    @Test
    void rejectsPostWhenSanitizationRemovesAllContent() throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<script type='text/plain'>제거</script>";

        mvc.perform(createPost("제목", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertThat(postRepository.count()).isZero();
    }

    @Test
    void postContentIsStoredAsTextWithoutTheVarcharLengthLimit() throws Exception {
        var writer = saveUser(Role.WRITER);
        var content = "<p>" + "긴 본문 ".repeat(300) + "끝</p>";

        mvc.perform(createPost("긴 글", content, board.getId().toString()).with(loggedInAs(writer.getId())))
                .andExpect(status().isCreated());

        entityManager.flush();
        entityManager.clear();
        var columnType = entityManager.createNativeQuery(
                "select type from pragma_table_info('posts') where name = 'content'").getSingleResult();
        assertThat(columnType).isEqualTo("TEXT");
        assertThat(postRepository.findAll()).singleElement()
                .satisfies(post -> assertThat(post.getContent()).isEqualTo(content));
    }

    @Test
    void postCanBePersistedWithoutAuthor() {
        var saved = postRepository.saveAndFlush(new Post(null, board, "제목", "본문"));

        assertThat(saved.getId()).isNotNull();
        entityManager.clear();
        assertThat(postRepository.findById(saved.getId()).orElseThrow().getAuthor()).isNull();
    }

    private User saveUser(Role role) {
        var user = new User(role.name(), "test-hash");
        user.setRole(role);
        return userRepository.save(user);
    }

    private static MockHttpServletRequestBuilder createPost(String title, String content, String boardId) {
        return post("/api/posts").contentType(MediaType.APPLICATION_JSON).content("""
                {"title":"%s","content":"%s","board_id":"%s"}
                """.formatted(title, content, boardId));
    }
}
