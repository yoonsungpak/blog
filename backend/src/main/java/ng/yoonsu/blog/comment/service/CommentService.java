package ng.yoonsu.blog.comment.service;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.comment.domain.Comment;
import ng.yoonsu.blog.comment.dto.CommentSummery;
import ng.yoonsu.blog.comment.dto.create.CreateCommentRequestDto;
import ng.yoonsu.blog.comment.dto.create.CreateCommentResponseDto;
import ng.yoonsu.blog.comment.dto.delete.DeleteCommentRequestDto;
import ng.yoonsu.blog.comment.dto.get.GetCommentResponseDto;
import ng.yoonsu.blog.comment.dto.update.UpdateCommentRequestDto;
import ng.yoonsu.blog.comment.exception.CommentErrorCode;
import ng.yoonsu.blog.comment.repository.CommentRepository;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.common.exception.ErrorCode;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.exception.PostErrorCode;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommentService {
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final PasswordEncoder passwordEncoder;
    private final PostRepository postRepository;

    public CommentService(UserRepository userRepository, CommentRepository commentRepository,
                          PasswordEncoder passwordEncoder, PostRepository postRepository) {
        this.userRepository = userRepository;
        this.commentRepository = commentRepository;
        this.passwordEncoder = passwordEncoder;
        this.postRepository = postRepository;
    }

    @Transactional
    public CreateCommentResponseDto create(String boardSlug, String rawPostId, CreateCommentRequestDto request, String ip,
                                           AuthenticatedUser authenticatedUser) {
        var post = findPost(boardSlug, rawPostId);
        var user = authenticatedUser == null ? null
                : userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                        .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));
        if (!post.getBoard().isPublic() && (user == null || user.getRole() != Role.ADMIN)) {
            throw new BusinessException(PostErrorCode.POST_NOT_FOUND);
        }

        Comment parent = null;
        if (request.parentId() != null) {
            var parentId = parseId(request.parentId(), CommentErrorCode.COMMENT_NOT_FOUND);
            parent = commentRepository.findByIdAndDeletedAtIsNull(parentId)
                    .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));
            if (!post.getId().equals(parent.getPost().getId())) {
                throw new BusinessException(CommentErrorCode.PARENT_COMMENT_POST_MISMATCH);
            }
            if (parent.getParent() != null) {
                throw new BusinessException(CommentErrorCode.COMMENT_DEPTH_EXCEEDED);
            }
        }

        String nickname = null;
        String ipPrefix = null;
        String hashedPassword = null;
        if (user == null) {
            if (request.nickname() == null || request.nickname().isBlank()
                    || request.password() == null || request.password().isBlank()) {
                throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
            }
            nickname = request.nickname().strip();
            ipPrefix = sliceFirst16Bits(ip);
            hashedPassword = passwordEncoder.encode(request.password());
        } else if (request.nickname() != null || request.password() != null) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }

        boolean isPostAuthor = user != null && post.getAuthor() != null
                && user.getId().equals(post.getAuthor().getId());
        var comment = commentRepository.save(new Comment(parent, user, post, request.content().strip(),
                nickname, ipPrefix, hashedPassword, isPostAuthor));
        return new CreateCommentResponseDto(toSummary(comment));
    }

    @Transactional(readOnly = true)
    public GetCommentResponseDto getFromId(String boardSlug, String rawPostId, String rawCommentId,
                                           AuthenticatedUser authenticatedUser) {
        var comment = findReadableComment(boardSlug, rawPostId, rawCommentId, authenticatedUser);
        return new GetCommentResponseDto(List.of(toSummary(comment)));
    }

    @Transactional(readOnly = true)
    public GetCommentResponseDto getFromPostId(String boardSlug, String rawPostId, AuthenticatedUser authenticatedUser) {
        var post = findReadablePost(boardSlug, rawPostId, authenticatedUser);
        var comments = commentRepository.findByPostIdAndParentIsNullAndDeletedAtIsNullOrderByIdAsc(post.getId());
        return new GetCommentResponseDto(comments.stream().map(CommentService::toSummary).toList());
    }

    private Post findPost(String boardSlug, String rawPostId) {
        var postId = parseId(rawPostId, PostErrorCode.POST_NOT_FOUND);
        return postRepository.findByIdAndBoard_UrlAndDeletedAtIsNull(postId, boardSlug)
                .orElseThrow(() -> new BusinessException(PostErrorCode.POST_NOT_FOUND));
    }

    private Post findReadablePost(String boardSlug, String rawPostId, AuthenticatedUser authenticatedUser) {
        var post = findPost(boardSlug, rawPostId);
        if (!post.getBoard().isPublic() && (authenticatedUser == null
                || userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                        .filter(user -> user.getRole() == Role.ADMIN).isEmpty())) {
            throw new BusinessException(PostErrorCode.POST_NOT_FOUND);
        }
        return post;
    }

    private static long parseId(String rawId, ErrorCode error) {
        try {
            long id = Long.parseLong(rawId);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
        }
        throw new BusinessException(error);
    }

    private static CommentSummery toSummary(Comment comment) {
        var parent = comment.getParent();
        var author = comment.getAuthor();
        var replies = parent == null ? comment.getReplies().stream()
                .filter(reply -> !reply.isDeleted())
                .map(CommentService::toSummary)
                .toList() : null;
        return new CommentSummery(comment.getId(), parent == null ? null : parent.getId(), replies,
                comment.getNickname(), comment.getContent(), author == null ? null : author.getId(),
                comment.isGuest(), comment.getIpPrefix(), comment.isPostAuthor(), comment.getCreatedAt());
    }

    public static String sliceFirst16Bits(String ip) {
        if (ip == null || !ip.matches("[0-9a-fA-F:.]+") || (!ip.contains(":") && !ip.contains("."))) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
        try {
            byte[] bytes = InetAddress.getByName(ip).getAddress();
            int first = bytes[0] & 0xff;
            int second = bytes[1] & 0xff;
            return bytes.length == 4 ? first + "." + second : Integer.toHexString((first << 8) | second);
        } catch (UnknownHostException e) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }
    }

    @Transactional
    public void update(String boardSlug, String postId, String commentId,
                       UpdateCommentRequestDto request, AuthenticatedUser authenticatedUser) {
        var comment = findReadableComment(boardSlug, postId, commentId, authenticatedUser);
        requireCommentMutationPermission(comment, request.password(), authenticatedUser);
        comment.setContent(request.content().strip());
    }

    @Transactional
    public void delete(String boardSlug, String postId, String commentId,
                       DeleteCommentRequestDto request, AuthenticatedUser authenticatedUser) {
        var comment = findReadableComment(boardSlug, postId, commentId, authenticatedUser);
        requireCommentMutationPermission(comment, request == null ? null : request.password(), authenticatedUser);
        comment.delete();
    }

    private Comment findReadableComment(String boardSlug, String postId, String commentId,
                                        AuthenticatedUser authenticatedUser) {
        var post = findReadablePost(boardSlug, postId, authenticatedUser);
        var id = parseId(commentId, CommentErrorCode.COMMENT_NOT_FOUND);
        return commentRepository.findByIdAndPostIdAndDeletedAtIsNull(id, post.getId())
                .filter(item -> item.getParent() == null || !item.getParent().isDeleted())
                .orElseThrow(() -> new BusinessException(CommentErrorCode.COMMENT_NOT_FOUND));
    }

    private void requireCommentMutationPermission(Comment comment, String password, AuthenticatedUser authenticatedUser) {
        User user = authenticatedUser == null ? null
                : userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                        .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));
        if (user != null && user.getRole() == Role.ADMIN) return;

        if (comment.isGuest()) {
            if (password == null || password.isBlank()) {
                throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
            }
            if (!passwordEncoder.matches(password, comment.getPassword())) {
                throw new BusinessException(CommonErrorCode.PASSWORD_MISMATCH);
            }
        } else if (user == null || comment.getAuthor() == null
                || !user.getId().equals(comment.getAuthor().getId())) {
            throw new BusinessException(CommonErrorCode.PASSWORD_MISMATCH);
        }
    }
}
