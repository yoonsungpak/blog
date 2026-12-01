package ng.yoonsu.blog;

import java.util.Optional;
import ng.yoonsu.blog.auth.service.UserSessionService;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserIntegrationTests extends ApiIntegrationTestSupport {

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UserSessionService userSessionService;

    @Test
    void withdrawalRequiresAuthenticationAndCurrentPassword() throws Exception {
        var actor = new User("actor", passwordEncoder.encode("current_password"));
        when(userRepository.findByIdAndDeletedAtIsNull("actor")).thenReturn(Optional.of(actor));
        var endpoint = "/api/users/me";
        var session = new MockHttpSession();

        mvc.perform(delete(endpoint).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"current_password\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(endpoint).session(session).with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"wrong_password\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));

        assertThat(actor.getDeletedAt()).isNull();
        assertThat(session.isInvalid()).isFalse();
        verifyNoInteractions(userSessionService);

        mvc.perform(delete(endpoint).session(session).with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"current_password\"}"))
                .andExpect(status().isNoContent());

        assertThat(actor.getDeletedAt()).isNotNull();
        verify(userSessionService).revokeOtherSessions("actor", session.getId());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void anonymousUserCannotAccessAdminUpdate() throws Exception {
        mvc.perform(patch("/api/users/target").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"WRITER\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        verifyNoInteractions(userRepository);
    }

    @Test
    void nonAdminCannotChangeUserRole() throws Exception {
        when(userRepository.findByIdAndDeletedAtIsNull("actor"))
                .thenReturn(Optional.of(new User("actor", "test-hash")));

        mvc.perform(patch("/api/users/target").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void adminCanChangeRoleUsingDatabaseRoleAndLosesAccessAfterDemotion() throws Exception {
        var actor = new User("actor", "test-hash");
        actor.setRole(Role.ADMIN);
        var target = new User("target", "test-hash");
        when(userRepository.findByIdAndDeletedAtIsNull("actor")).thenReturn(Optional.of(actor));
        when(userRepository.findByIdAndDeletedAtIsNull("target")).thenReturn(Optional.of(target));

        var sessionAuthentication = loggedInAs("actor");
        mvc.perform(patch("/api/users/target").with(sessionAuthentication)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"WRITER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));
        assertThat(target.getRole()).isEqualTo(Role.WRITER);

        actor.setRole(Role.VISITOR);
        mvc.perform(patch("/api/users/target").with(sessionAuthentication)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden());
        assertThat(target.getRole()).isEqualTo(Role.WRITER);
    }

    @Test
    void userCanChangeOwnNicknameAndPasswordWithCurrentPassword() throws Exception {
        var actor = new User("actor", passwordEncoder.encode("old_password"));
        when(userRepository.findByIdAndDeletedAtIsNull("actor")).thenReturn(Optional.of(actor));

        var currentSession = new MockHttpSession();
        mvc.perform(patch("/api/users/me").session(currentSession).with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":" 새 닉네임 ","oldPassword":"old_password","password":"new_password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));

        assertThat(actor.getNickname()).isEqualTo("새 닉네임");
        assertThat(passwordEncoder.matches("new_password", actor.getPassword())).isTrue();
        verify(userSessionService).revokeOtherSessions("actor", currentSession.getId());
    }

    @Test
    void selfUpdateRejectsIncorrectPasswordAndRoleChanges() throws Exception {
        var actor = new User("actor", passwordEncoder.encode("old_password"));
        when(userRepository.findByIdAndDeletedAtIsNull("actor")).thenReturn(Optional.of(actor));

        mvc.perform(patch("/api/users/me").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"oldPassword":"wrong_password","password":"new_password"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"));

        mvc.perform(patch("/api/users/me").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        assertThat(actor.getRole()).isEqualTo(Role.VISITOR);
        assertThat(passwordEncoder.matches("old_password", actor.getPassword())).isTrue();
    }

    @Test
    void currentNicknameIsAcceptedAndAnotherUsersNicknameIsRejected() throws Exception {
        var actor = new User("actor", "test-hash");
        when(userRepository.findByIdAndDeletedAtIsNull("actor")).thenReturn(Optional.of(actor));
        when(userRepository.existsUserByNickname("actor")).thenReturn(true);
        when(userRepository.existsUserByNickname("taken")).thenReturn(true);

        mvc.perform(patch("/api/users/me").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"actor\"}"))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/users/me").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\" taken \"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
        assertThat(actor.getNickname()).isEqualTo("actor");
    }

    @Test
    void loggedInUserCannotLogInOrRegisterAgain() throws Exception {
        for (String action : new String[]{"login", "register"}) {
            mvc.perform(post("/api/auth/" + action).with(loggedInAs("actor"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"actor\",\"password\":\"test_password\"}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        verifyNoInteractions(userRepository);
    }

    @Test
    void registrationRejectsUsernameAlreadyUsedAsDefaultNickname() throws Exception {
        when(userRepository.existsUserByNickname("taken")).thenReturn(true);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"taken\",\"password\":\"test_password\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }
}
