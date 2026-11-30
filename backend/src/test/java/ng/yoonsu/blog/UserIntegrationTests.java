package ng.yoonsu.blog;

import java.util.Optional;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserIntegrationTests extends ApiIntegrationTestSupport {

    @Autowired
    private PasswordEncoder passwordEncoder;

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

        mvc.perform(patch("/api/users/me").with(loggedInAs("actor"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nickname":" 새 닉네임 ","oldPassword":"old_password","password":"new_password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.success").value(true));

        assertThat(actor.getNickname()).isEqualTo("새 닉네임");
        assertThat(passwordEncoder.matches("new_password", actor.getPassword())).isTrue();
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
    void registrationRejectsUsernameAlreadyUsedAsDefaultNickname() throws Exception {
        when(userRepository.existsUserByNickname("taken")).thenReturn(true);

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"taken\",\"password\":\"test_password\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }
}
