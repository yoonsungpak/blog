package ng.yoonsu.blog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Transactional
class AboutIntegrationTests extends ApiIntegrationTestSupport {
    private static final String ENDPOINT = "/api/about";
    private static final String CONTENT = """
            {"content":"소개 본문"}
            """;

    @Test
    void disabledAboutRejectsEvenAnAdminUpdate() throws Exception {
        mvc.perform(patch(ENDPOINT).with(mockAdmin()).contentType(MediaType.APPLICATION_JSON).content(CONTENT))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void onlyAdminCanUpdateAboutAndAnyoneCanReadIt() throws Exception {
        var admin = mockAdmin();
        enableAbout(admin);

        mvc.perform(patch(ENDPOINT).contentType(MediaType.APPLICATION_JSON).content(CONTENT))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(ENDPOINT).with(loggedInAs("member")).contentType(MediaType.APPLICATION_JSON).content(CONTENT))
                .andExpect(status().isForbidden());
        mvc.perform(patch(ENDPOINT).with(admin).contentType(MediaType.APPLICATION_JSON).content(CONTENT))
                .andExpect(status().isOk());

        mvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("소개 본문"));
    }

    @Test
    void storesOnlyAllowedHtmlInAboutContent() throws Exception {
        var admin = mockAdmin();
        enableAbout(admin);

        mvc.perform(patch(ENDPOINT).with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"<section><p id='intro'>소개 <strong>본문</strong></p></section>"}
                                """))
                .andExpect(status().isOk());

        mvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").value("<p>소개 <strong>본문</strong></p>"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"content\":null}", "{\"content\":\"\"}", "{\"content\":\"   \"}"})
    void nullOrBlankContentClearsTheStoredAbout(String payload) throws Exception {
        var admin = mockAdmin();
        enableAbout(admin);
        mvc.perform(patch(ENDPOINT).with(admin).contentType(MediaType.APPLICATION_JSON).content(CONTENT))
                .andExpect(status().isOk());

        mvc.perform(patch(ENDPOINT).with(admin).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk());

        mvc.perform(get(ENDPOINT))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").hasJsonPath())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    private void enableAbout(RequestPostProcessor admin) throws Exception {
        mvc.perform(put("/api/admin/site-settings").with(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"siteTitle":"Blog","aboutEnabled":true}
                                """))
                .andExpect(status().isOk());
    }
}
