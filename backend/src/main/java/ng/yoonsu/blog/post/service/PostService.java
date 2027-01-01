package ng.yoonsu.blog.post.service;

import java.time.Instant;

import lombok.RequiredArgsConstructor;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.attachment.service.AttachmentService;
import ng.yoonsu.blog.board.exception.BoardErrorCode;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.common.security.HtmlContentSanitizer;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PostService {

    private static final int POST_LIST_SIZE = 10;

    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final PostRepository postRepository;
    private final AttachmentService attachmentService;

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
        var sanitized = HtmlContentSanitizer.sanitize(content);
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
