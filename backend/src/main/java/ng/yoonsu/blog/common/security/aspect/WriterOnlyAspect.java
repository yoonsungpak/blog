package ng.yoonsu.blog.common.security.aspect;

import ng.yoonsu.blog.auth.security.AuthenticatedUser;
import ng.yoonsu.blog.common.security.annotation.WriterOnly;
import ng.yoonsu.blog.common.security.exception.NotWriterException;
import ng.yoonsu.blog.user.service.UserService;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class WriterOnlyAspect {
    private final UserService userService;

    public WriterOnlyAspect(UserService userService) {
        this.userService = userService;
    }

    @Before(value = "@annotation(annotation)", argNames = "annotation")
    public void writerOnly(WriterOnly annotation) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() ||
                !(authentication.getPrincipal() instanceof AuthenticatedUser authenticatedUser)) {
            throw new NotWriterException();
        }

        if (!userService.isWriter(authenticatedUser.userId())) {
            throw new NotWriterException();
        }
    }
}
