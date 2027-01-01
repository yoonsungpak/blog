package ng.yoonsu.blog.post.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.StringJoiner;
import java.util.regex.Pattern;

import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.attachment.service.AttachmentService;
import ng.yoonsu.blog.board.exception.BoardErrorCode;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.dto.create.CreatePostRequestDto;
import ng.yoonsu.blog.post.dto.get.GetPostListRequestDto;
import ng.yoonsu.blog.post.dto.get.GetPostListResponseDto;
import ng.yoonsu.blog.post.dto.get.GetPostResponseDto;
import ng.yoonsu.blog.post.dto.summery.PostSummary;
import ng.yoonsu.blog.post.dto.update.UpdatePostRequestDto;
import ng.yoonsu.blog.post.exception.PostErrorCode;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PostService {

    private static final int POST_LIST_SIZE = 10;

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

    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final PostRepository postRepository;
    private final AttachmentService attachmentService;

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

    private Post findReadablePost(long postId, AuthenticatedUser authenticatedUser) {
        var post = postRepository.findByIdAndDeletedAtIsNull(postId)
                .orElseThrow(() -> new BusinessException(PostErrorCode.POST_NOT_FOUND));

        if (!post.getBoard().isPublic() && (authenticatedUser == null
                || userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                        .filter(user -> user.getRole() == Role.ADMIN).isEmpty())) {
            throw new BusinessException(PostErrorCode.POST_NOT_FOUND);
        }

        return post;
    }

    @Transactional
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

        Post post = new Post(user, board, request.title(), sanitizePostContent(request.content()));
        postRepository.save(post);
        attachmentService.linkPostAttachments(post, request);
    }

    private static String sanitizePostContent(String content) {
        var sanitized = CONTENT_POLICY.sanitize(content);
        if (sanitized.isBlank()) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
        return sanitized;
    }

    @Transactional(readOnly = true)
    public GetPostResponseDto getPost(long postId, AuthenticatedUser authenticatedUser) {
        var post = findReadablePost(postId, authenticatedUser);
        return new GetPostResponseDto(PostSummary.from(post));
    }

    public GetPostListResponseDto getPostList(GetPostListRequestDto request) {
        long lastPostId;
        try {
            lastPostId = Long.parseLong(request.rawLastPostId());
        } catch (NumberFormatException e) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
        if (lastPostId < 1) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }

        var posts = postRepository.findByIdGreaterThanAndDeletedAtIsNullAndBoard_UrlNotAndBoard_IsPublicTrueOrderByIdAsc(
                lastPostId, "", PageRequest.of(0, POST_LIST_SIZE));
        var summaries = posts.map(PostSummary::from);
        return new GetPostListResponseDto(summaries.getContent(), summaries.hasNext());
    }

    @Transactional
    public void update(String rawPostId, UpdatePostRequestDto request, AuthenticatedUser authenticatedUser) {
        String rawBoardId = request.boardId();
        String title = request.title();
        String content = request.content();

        long postId;
        try {
            postId = Long.parseLong(rawPostId);
        } catch (NumberFormatException e) {
            throw new BusinessException(PostErrorCode.POST_NOT_FOUND);
        }

        var post = postRepository.findByIdAndDeletedAtIsNull(postId)
                .orElseThrow(() -> new BusinessException(PostErrorCode.POST_NOT_FOUND));
        var requestUser = userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));

        boolean admin = requestUser.getRole() == Role.ADMIN;
        if (!admin) {
            var author = post.getAuthor();
            if (requestUser.getRole() != Role.WRITER || author == null ||
                    !requestUser.getId().equals(author.getId()) || !post.getBoard().isPublic()) {
                throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
            }
        }

        boolean replaceAttachments = request.imageIds() != null || request.fileIds() != null
                || request.coverImageId() != null;
        if ((replaceAttachments && (request.imageIds() == null || request.fileIds() == null))
                || (!replaceAttachments && rawBoardId == null && title == null && content == null)
                || (title != null && title.isBlank())) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
        var sanitized = content == null ? null : sanitizePostContent(content);

        if (rawBoardId != null) {
            long boardId;
            try {
                boardId = Long.parseLong(rawBoardId);
            } catch (NumberFormatException e) {
                throw new BusinessException(BoardErrorCode.BOARD_NOT_FOUND);
            }

            var board = boardRepository.findById(boardId)
                    .orElseThrow(() -> new BusinessException(BoardErrorCode.BOARD_NOT_FOUND));

            if (!board.isPublic() && !admin)
                throw new BusinessException(CommonErrorCode.ACCESS_DENIED);

            post.setBoard(board);
        }

        if (title != null) {
            post.setTitle(title);
        }

        if (replaceAttachments) {
            attachmentService.replacePostAttachments(post, requestUser.getId(),
                    request.imageIds(), request.fileIds(), request.coverImageId());
        } else if (sanitized != null) {
            attachmentService.linkPostAttachments(post, sanitized, requestUser.getId());
        }
        if (sanitized != null) {
            post.setContent(sanitized);
        }
    }

    @Transactional
    public void delete(String rawPostId, AuthenticatedUser authenticatedUser) {
        long postId;
        try {
            postId = Long.parseLong(rawPostId);
        } catch (NumberFormatException e) {
            throw new BusinessException(PostErrorCode.POST_NOT_FOUND);
        }

        var post = postRepository.findByIdAndDeletedAtIsNull(postId)
                .orElseThrow(() -> new BusinessException(PostErrorCode.POST_NOT_FOUND));
        var user = userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));

        if (user.getRole() != Role.ADMIN) {
            var author = post.getAuthor();
            if (author == null || !user.getId().equals(author.getId())) {
                throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
            }
        }

        post.setDeletedAt(Instant.now());
    }
}
