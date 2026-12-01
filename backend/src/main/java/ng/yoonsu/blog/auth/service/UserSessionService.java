package ng.yoonsu.blog.auth.service;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

@Service
public class UserSessionService {
    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public UserSessionService(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    public void revokeOtherSessions(String username, String currentSessionId) {
        for (var id : sessions.findByPrincipalName(username).keySet()) {
            if (!id.equals(currentSessionId)) {
                sessions.deleteById(id);
            }
        }
    }
}
