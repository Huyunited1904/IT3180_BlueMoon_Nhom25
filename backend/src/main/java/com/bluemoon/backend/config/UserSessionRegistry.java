package com.bluemoon.backend.config;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class UserSessionRegistry implements HttpSessionListener {

    private final ConcurrentHashMap<Long, ConcurrentHashMap<String, HttpSession>> sessionsByUser =
        new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> userBySessionId = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Object> userLocks = new ConcurrentHashMap<>();

    private Object lockFor(Long userId) {
        return userLocks.computeIfAbsent(userId, ignored -> new Object());
    }

    public void registerSession(Long userId, HttpSession session) {
        if (userId == null || session == null) {
            return;
        }
        synchronized (lockFor(userId)) {
            String sessionId = session.getId();
            Long previousUserId = userBySessionId.put(sessionId, userId);
            if (previousUserId != null && !previousUserId.equals(userId)) {
                removeFromUserMap(previousUserId, sessionId);
            }
            sessionsByUser
                .computeIfAbsent(userId, ignored -> new ConcurrentHashMap<>())
                .put(sessionId, session);
        }
    }

    public void unregisterSession(String sessionId) {
        if (sessionId == null) {
            return;
        }
        Long userId = userBySessionId.remove(sessionId);
        if (userId != null) {
            synchronized (lockFor(userId)) {
                removeFromUserMap(userId, sessionId);
            }
        }
    }

    public void revokeOtherSessions(Long userId, String keepSessionId) {
        if (userId == null) {
            return;
        }
        List<HttpSession> toInvalidate = new ArrayList<>();
        synchronized (lockFor(userId)) {
            ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUser.get(userId);
            if (userSessions == null) {
                return;
            }
            for (Map.Entry<String, HttpSession> entry : new ArrayList<>(userSessions.entrySet())) {
                String sessionId = entry.getKey();
                if (!sessionId.equals(keepSessionId)) {
                    userSessions.remove(sessionId);
                    userBySessionId.remove(sessionId);
                    toInvalidate.add(entry.getValue());
                }
            }
            if (userSessions.isEmpty()) {
                sessionsByUser.remove(userId);
            }
        }
        for (HttpSession session : toInvalidate) {
            try {
                session.invalidate();
            } catch (IllegalStateException ignored) {
                // Phien da het han hoac da bi huy truoc do
            }
        }
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        unregisterSession(se.getSession().getId());
    }

    private void removeFromUserMap(Long userId, String sessionId) {
        ConcurrentHashMap<String, HttpSession> userSessions = sessionsByUser.get(userId);
        if (userSessions != null) {
            userSessions.remove(sessionId);
            if (userSessions.isEmpty()) {
                sessionsByUser.remove(userId);
            }
        }
    }
}