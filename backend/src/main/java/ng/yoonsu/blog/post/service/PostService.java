package ng.yoonsu.blog.post.service;

import java.net.URI;
import java.net.URISyntaxException;

import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.board.exception.BoardErrorCode;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.dto.create.CreatePostRequestDto;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.stereotype.Service;

@Service
public class PostService {

    private static final PolicyFactory CONTENT_POLICY = new HtmlPolicyBuilder()
            .allowElements("p", "br", "h2", "h3", "strong", "em", "b", "i",
                    "ul", "ol", "li", "blockquote", "pre", "code", "a", "img")
            .allowAttributes("href").onElements("a")
            .allowAttributes("src").matching((element, attribute, value) -> sanitizeImageSource(value))
            .onElements("img")
            .allowUrlProtocols("http", "https")
            .toFactory();

    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final PostRepository postRepository;

    public PostService(UserRepository userRepository, BoardRepository boardRepository, PostRepository postRepository) {
        this.userRepository = userRepository;
        this.boardRepository = boardRepository;
        this.postRepository = postRepository;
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

    public void create(CreatePostRequestDto request, AuthenticatedUser authenticatedUser) {
        var user = userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));

        long boardId;
        try {
            boardId = Long.parseLong(request.rawBoardId());
        } catch (NumberFormatException e) {
            throw new BusinessException(BoardErrorCode.BOARD_NOT_FOUND);
        }

        var board = boardRepository.findById(boardId)
                .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));

        var content = CONTENT_POLICY.sanitize(request.content());
        if (content.isBlank()) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }

        Post post = new Post(user, board, request.title(), content);
        postRepository.save(post);
    }
}
