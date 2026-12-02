package ng.yoonsu.blog.user.service;

import java.time.Instant;
import jakarta.transaction.Transactional;
import ng.yoonsu.blog.auth.dto.register.RegisterRequestDto;
import ng.yoonsu.blog.auth.dto.register.RegisterResponseDto;
import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.auth.service.UserSessionService;
import ng.yoonsu.blog.common.exception.BusinessException;
import ng.yoonsu.blog.common.exception.CommonErrorCode;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import ng.yoonsu.blog.user.dto.update.UpdateUserRequestDto;
import ng.yoonsu.blog.user.dto.update.UpdateUserResponseDto;
import ng.yoonsu.blog.user.exception.UserErrorCode;
import ng.yoonsu.blog.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserSessionService userSessionService;

    UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, UserSessionService userSessionService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userSessionService = userSessionService;
    }

    public RegisterResponseDto register(RegisterRequestDto request) {
        String username = request.username();
        String password = request.password();
        String nickname = request.nickname() == null ? username : request.nickname().strip();

        if (username.equals("me")) {
            throw new BusinessException(UserErrorCode.RESERVED_USERNAME);
        }

        if (nickname.isBlank()) {
            throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
        }

        boolean exists = userRepository.existsUserByUsername(username);
        if (exists) {
            throw new BusinessException(UserErrorCode.DUPLICATE_USERNAME);
        }
        if (userRepository.existsUserByNickname(nickname)) {
            throw new BusinessException(UserErrorCode.DUPLICATE_NICKNAME);
        }

        var hashed = passwordEncoder.encode(password);
        var user = new User(username, hashed);
        user.setNickname(nickname);
        // Open the write transaction after the duplicate checks to avoid upgrading a SQLite read lock.
        userRepository.save(user);

        return new RegisterResponseDto(user.getUsername());
    }

    public User getUserById(String userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new BusinessException(UserErrorCode.USER_NOT_FOUND));
    }

    public boolean isAdmin(String userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .filter(user -> user.getRole() == Role.ADMIN)
                .isPresent();
    }

    public boolean isWriter(String userId) {
        return userRepository.findByIdAndDeletedAtIsNull(userId)
                .filter(user -> user.getRole() == Role.WRITER || user.getRole() == Role.ADMIN)
                .isPresent();
    }

    @Transactional
    public void withdraw(String userId, String password, String currentSessionId) {
        var user = getUserById(userId);
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BusinessException(UserErrorCode.INVALID_PASSWORD);
        }

        user.setDeletedAt(Instant.now());
        userSessionService.revokeOtherSessions(user.getUsername(), currentSessionId);
    }

    @Transactional
    public UpdateUserResponseDto update(
            String userId,
            UpdateUserRequestDto request,
            AuthenticatedUser authenticatedUser,
            String currentSessionId
    ) {
        var requestUser = userRepository.findByIdAndDeletedAtIsNull(authenticatedUser.userId())
                .orElseThrow(() -> new BusinessException(UserErrorCode.INVALID_USER));

        boolean selfUpdate = "me".equals(userId);
        if ((!selfUpdate && requestUser.getRole() != Role.ADMIN) || (selfUpdate && request.role() != null)) {
            throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
        }

        var user = selfUpdate ? requestUser : getUserById(userId);
        String newPassword = request.password();

        if (newPassword != null) {
            if (newPassword.isBlank()) {
                throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
            }
            if (selfUpdate) {
                String oldPassword = request.oldPassword();

                if (oldPassword == null || oldPassword.isBlank()) {
                    throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
                }

                if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
                    throw new BusinessException(UserErrorCode.INVALID_PASSWORD);
                }
            }

            user.changePassword(passwordEncoder.encode(newPassword));
        }

        if (request.role() != null) {
            user.setRole(request.role());
        }

        if (request.nickname() != null) {
            String nickname = request.nickname().strip();
            if (nickname.isBlank()) {
                throw new BusinessException(CommonErrorCode.INVALID_REQUEST);
            }

            if (!nickname.equals(user.getNickname())) {
                if (userRepository.existsUserByNickname(nickname)) {
                    throw new BusinessException(UserErrorCode.DUPLICATE_NICKNAME);
                }
                user.setNickname(nickname);
            }
        }

        if (selfUpdate && newPassword != null) {
            userSessionService.revokeOtherSessions(requestUser.getUsername(), currentSessionId);
        }
        return new UpdateUserResponseDto(true);
    }
}
