package ng.yoonsu.blog;

import java.util.Map;
import ng.yoonsu.blog.auth.service.UserSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.MapSession;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserSessionServiceTests {
    @Test
    @SuppressWarnings("unchecked")
    void revokesOnlyTheIndexedPrincipalsOtherSessions() {
        var sessions = (FindByIndexNameSessionRepository<MapSession>) mock(FindByIndexNameSessionRepository.class);
        when(sessions.findByPrincipalName("actor")).thenReturn(Map.of(
                "current", new MapSession("current"), "other", new MapSession("other")));

        new UserSessionService(sessions).revokeOtherSessions("actor", "current");

        verify(sessions).deleteById("other");
        verify(sessions, never()).deleteById("current");
    }
}
