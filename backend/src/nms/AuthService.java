package nms;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles user authentication, session tokens, and role-based access control (DFD 1.0).
 */
public final class AuthService {
    private final DataStore store;
    private final ConcurrentHashMap<String, String> sessions = new ConcurrentHashMap<>();

    public AuthService(DataStore store) {
        this.store = store;
    }

    public Map<String, Object> login(String loginId, String password) {
        if (loginId == null || loginId.isBlank() || password == null || password.isBlank()) {
            throw new SecurityException("Username/email and password are required");
        }
        Map<String, Object> user = store.findUserByLogin(loginId.trim());
        if (user == null) {
            throw new SecurityException("Invalid username or email ID");
        }
        if (!JsonUtil.bool(user, "active", true)) {
            throw new SecurityException("Account is disabled. Contact Administrator.");
        }
        String salt = JsonUtil.str(user, "passwordSalt");
        String expectedHash = JsonUtil.str(user, "passwordHash");
        String actualHash = store.hashPassword(password, salt);
        if (!expectedHash.equals(actualHash)) {
            throw new SecurityException("Incorrect password");
        }
        String token = UUID.randomUUID().toString();
        sessions.put(token, JsonUtil.str(user, "id"));
        return DataStore.mapOf("token", token, "user", DataStore.sanitizeUser(user));
    }

    public void logout(String token) {
        if (token != null) sessions.remove(token);
    }

    public Map<String, Object> authenticate(String token) {
        if (token == null || token.isBlank()) return null;
        String userId = sessions.get(token);
        if (userId == null) return null;
        Map<String, Object> user = store.findUserById(userId);
        if (user == null || !JsonUtil.bool(user, "active", true)) {
            sessions.remove(token);
            return null;
        }
        return DataStore.sanitizeUser(user);
    }

    public static boolean isAdmin(Map<String, Object> user) {
        return "Administrator".equalsIgnoreCase(JsonUtil.str(user, "role"));
    }

    public static boolean canAuthorNotices(Map<String, Object> user) {
        String role = JsonUtil.str(user, "role");
        return "Administrator".equalsIgnoreCase(role)
                || "Teacher".equalsIgnoreCase(role)
                || "Staff".equalsIgnoreCase(role);
    }

    public static boolean canManageNotice(Map<String, Object> user, Map<String, Object> notice) {
        if (isAdmin(user)) return true;
        if (!canAuthorNotices(user)) return false;
        String userId = JsonUtil.str(user, "id");
        return userId != null && userId.equals(JsonUtil.str(notice, "authorId"));
    }
}
