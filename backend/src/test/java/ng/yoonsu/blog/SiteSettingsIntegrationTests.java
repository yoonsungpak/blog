package ng.yoonsu.blog;

import java.util.Optional;
import ng.yoonsu.blog.sitesettings.repository.SiteSettingsRepository;
import ng.yoonsu.blog.sitesettings.service.SiteSettingsService;
import ng.yoonsu.blog.user.domain.Role;
import ng.yoonsu.blog.user.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SiteSettingsIntegrationTests extends ApiIntegrationTestSupport {
    @Autowired
    private SiteSettingsRepository repository;

    @Autowired
    private SiteSettingsService siteSettingsService;

    @Test
    @Transactional
    void publicAboutEndpointOnlyExposesContentWhenEnabled() throws Exception {
        siteSettingsService.updateAbout("소개 본문");

        mvc.perform(get("/api/about"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        mvc.perform(put("/api/admin/site-settings").with(mockAdmin()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","aboutEnabled":true}
                                """))
                .andExpect(status().isOk());

        mvc.perform(get("/api/about"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("소개 본문"));

        siteSettingsService.updateAbout(null);
        mvc.perform(get("/api/about"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").hasJsonPath())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void aboutPageDefaultsToDisabledAndCanBeToggled() throws Exception {
        var endpoint = "/api/admin/site-settings";
        var admin = mockAdmin();
        assertThat(repository.findById(1).orElseThrow()).extracting("aboutEnabled").isEqualTo(false);

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","aboutEnabled":true}
                                """))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("aboutEnabled").isEqualTo(true);

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog"}
                                """))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("aboutEnabled").isEqualTo(true);

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","aboutEnabled":false}
                                """))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("aboutEnabled").isEqualTo(false);
    }

    @Test
    void savesAndRemovesSiteImagesIndependently() throws Exception {
        var endpoint = "/api/admin/site-settings";
        var admin = mockAdmin();
        var png = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jR2QAAAAASUVORK5CYII=";

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","faviconImage":"%s","profileImage":"%s"}
                                """.formatted(png, png)))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("faviconImage", "profileImage")
                .containsExactly(png, png);

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","faviconImage":"","profileImage":"data:image/svg+xml;base64,PHN2Zz4="}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(repository.findById(1).orElseThrow()).extracting("faviconImage", "profileImage")
                .containsExactly(png, png);

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","faviconImage":""}
                                """))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("faviconImage", "profileImage")
                .containsExactly(null, png);
    }

    @Test
    void onlyAnAdminCanUpdateTheInitializedSingletonSettings() throws Exception {
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findById(1).orElseThrow()).extracting("siteTitle", "themeColor")
                .containsExactly("Blog", "#28533c");
        var writer = new User("writer", "test-hash");
        writer.setRole(Role.WRITER);
        when(userRepository.findByIdAndDeletedAtIsNull("writer")).thenReturn(Optional.of(writer));
        var endpoint = "/api/admin/site-settings";
        var request = """
                {"siteTitle":" 개발 기록 ","siteDescription":" 사이트 소개 ",
                 "profileName":" 운영자 ","profileBio":" 자기소개 ","themeColor":"#3E61B4",
                 "githubUrl":"https://github.com/octocat"}
                """;

        mvc.perform(put(endpoint).with(loggedInAs("writer")).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isForbidden());

        var admin = mockAdmin();
        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SITE_SETTINGS_UPDATED"));
        assertThat(repository.findById(1).orElseThrow())
                .extracting("siteTitle", "siteDescription", "profileName", "profileBio", "themeColor", "githubUrl")
                .containsExactly("개발 기록", "사이트 소개", "운영자", "자기소개", "#3e61b4",
                        "https://github.com/octocat");

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteTitle\":\"   \"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteTitle\":\"새 제목\",\"themeColor\":\"#1234\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteTitle\":\"새 제목\",\"githubUrl\":\"https://github.com.example.org/user\"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteTitle\":\"새 제목\"}"))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow())
                .extracting("siteTitle", "profileBio", "themeColor", "githubUrl")
                .containsExactly("새 제목", "", "#3e61b4", "https://github.com/octocat");

        mvc.perform(put(endpoint).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"siteTitle\":\"새 제목\",\"githubUrl\":\"\"}"))
                .andExpect(status().isOk());
        assertThat(repository.findById(1).orElseThrow()).extracting("githubUrl").isEqualTo("");
    }
}
