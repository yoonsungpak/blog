package ng.yoonsu.blog.post.service;

import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.board.exception.BoardErrorCode;
import ng.yoonsu.blog.board.repository.BoardRepository;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.post.domain.Post;
import ng.yoonsu.blog.post.dto.create.CreatePostRequestDto;
import ng.yoonsu.blog.post.repository.PostRepository;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import ng.yoonsu.blog.user.service.UserService;
import org.springframework.stereotype.Service;

@Service
public class PostService {

    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final PostRepository postRepository;

    public PostService(UserRepository userRepository, BoardRepository boardRepository, PostRepository postRepository) {
        this.userRepository = userRepository;
        this.boardRepository = boardRepository;
        this.postRepository = postRepository;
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

        Post post = new Post(user, board, request.title(), request.content());
        postRepository.save(post);
    }
}
