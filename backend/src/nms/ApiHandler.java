package nms;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * REST API handler implementing DFD processes 1.0 through 7.0.
 */
public final class ApiHandler implements HttpHandler {
    private final DataStore store;
    private final AuthService auth;

    public ApiHandler(DataStore store, AuthService auth) {
        this.store = store;
        this.auth = auth;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        addCorsHeaders(ex);
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(204, -1);
            return;
        }

        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod().toUpperCase(Locale.ROOT);

        try {
            // Public auth endpoints (DFD 1.0)
            if (path.equals("/api/auth/login") && method.equals("POST")) {
                handleLogin(ex);
                return;
            }
            if (path.equals("/api/health") && method.equals("GET")) {
                sendJson(ex, 200, DataStore.mapOf("status", "ok", "service", "Notice Management System"));
                return;
            }

            // All other endpoints require a valid session token
            String token = extractBearerToken(ex);
            Map<String, Object> user = auth.authenticate(token);
            if (user == null) {
                sendError(ex, 401, "Unauthorized: please log in");
                return;
            }

            if (path.equals("/api/auth/logout") && method.equals("POST")) {
                auth.logout(token);
                sendJson(ex, 200, DataStore.mapOf("message", "Logged out successfully"));
            } else if (path.equals("/api/auth/me") && method.equals("GET")) {
                sendJson(ex, 200, DataStore.mapOf("user", user));
            } else if (path.equals("/api/notices")) {
                if (method.equals("GET")) handleListNotices(ex, user);
                else if (method.equals("POST")) handleCreateNotice(ex, user);
                else sendError(ex, 405, "Method not allowed");
            } else if (path.startsWith("/api/notices/")) {
                handleNoticeById(ex, user, path, method);
            } else if (path.equals("/api/categories")) {
                if (method.equals("GET")) sendJson(ex, 200, DataStore.mapOf("categories", store.listCategories()));
                else if (method.equals("POST")) handleCreateCategory(ex, user);
                else sendError(ex, 405, "Method not allowed");
            } else if (path.startsWith("/api/categories/")) {
                handleCategoryById(ex, user, path, method);
            } else if (path.equals("/api/departments")) {
                if (method.equals("GET")) sendJson(ex, 200, DataStore.mapOf("departments", store.listDepartments()));
                else if (method.equals("POST")) handleCreateDepartment(ex, user);
                else sendError(ex, 405, "Method not allowed");
            } else if (path.startsWith("/api/departments/")) {
                handleDepartmentById(ex, user, path, method);
            } else if (path.equals("/api/users")) {
                if (method.equals("GET")) handleListUsers(ex, user);
                else if (method.equals("POST")) handleCreateUser(ex, user);
                else sendError(ex, 405, "Method not allowed");
            } else if (path.startsWith("/api/users/")) {
                handleUserById(ex, user, path, method);
            } else if (path.equals("/api/notifications") && method.equals("GET")) {
                sendJson(ex, 200, DataStore.mapOf("notifications", store.listNotificationsForUser(JsonUtil.str(user, "id"))));
            } else if (path.equals("/api/notifications/logs") && method.equals("GET")) {
                if (!AuthService.canAuthorNotices(user)) {
                    sendError(ex, 403, "Insufficient permission to view delivery logs");
                    return;
                }
                sendJson(ex, 200, DataStore.mapOf("logs", store.listAllNotificationLogs()));
            } else if (path.startsWith("/api/notifications/") && path.endsWith("/read") && method.equals("POST")) {
                String id = path.substring("/api/notifications/".length(), path.length() - "/read".length());
                boolean ok = store.markNotificationRead(id, JsonUtil.str(user, "id"));
                if (ok) sendJson(ex, 200, DataStore.mapOf("message", "Notification marked as read"));
                else sendError(ex, 404, "Notification not found");
            } else {
                sendError(ex, 404, "Endpoint not found");
            }
        } catch (SecurityException se) {
            sendError(ex, 401, se.getMessage());
        } catch (IllegalArgumentException iae) {
            sendError(ex, 400, iae.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            sendError(ex, 500, "Internal server error: " + e.getMessage());
        }
    }

    // ---- 1.0 User Management ----
    private void handleLogin(HttpExchange ex) throws IOException {
        Map<String, Object> body = readJsonBody(ex);
        String loginId = JsonUtil.str(body, "loginId");
        if (loginId == null) loginId = JsonUtil.str(body, "username");
        String password = JsonUtil.str(body, "password");
        Map<String, Object> result = auth.login(loginId, password);
        sendJson(ex, 200, result);
    }

    private void handleListUsers(HttpExchange ex, Map<String, Object> user) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can manage users");
            return;
        }
        sendJson(ex, 200, DataStore.mapOf("users", store.listUsersSanitized()));
    }

    private void handleCreateUser(HttpExchange ex, Map<String, Object> user) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can create users");
            return;
        }
        Map<String, Object> body = readJsonBody(ex);
        String username = requireNonBlank(body, "username", "Username is required");
        String email = requireNonBlank(body, "email", "Email is required");
        String password = requireNonBlank(body, "password", "Password is required");
        String role = requireNonBlank(body, "role", "Role is required");
        String phone = JsonUtil.str(body, "phone");
        String department = JsonUtil.str(body, "department");
        String classGroup = JsonUtil.str(body, "classGroup");

        Map<String, Object> created = store.createUser(username, email, phone, password, role, department, classGroup);
        sendJson(ex, 201, DataStore.mapOf("user", created, "message", "User created successfully"));
    }

    private void handleUserById(HttpExchange ex, Map<String, Object> user, String path, String method) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can modify users");
            return;
        }
        String id = path.substring("/api/users/".length());
        if (!method.equals("PUT") && !method.equals("PATCH")) {
            sendError(ex, 405, "Method not allowed");
            return;
        }
        Map<String, Object> body = readJsonBody(ex);
        Map<String, Object> updated = store.updateUser(id, body);
        if (updated == null) {
            sendError(ex, 404, "User not found");
            return;
        }
        sendJson(ex, 200, DataStore.mapOf("user", updated, "message", "User updated successfully"));
    }

    // ---- 2.0, 3.0, 4.0, 5.0 Notice Lifecycle ----
    private void handleListNotices(HttpExchange ex, Map<String, Object> user) throws IOException {
        Map<String, String> q = parseQuery(ex.getRequestURI().getRawQuery());
        String keyword = q.getOrDefault("q", "").trim().toLowerCase(Locale.ROOT);
        String category = q.getOrDefault("category", "").trim();
        String department = q.getOrDefault("department", "").trim();
        String date = q.getOrDefault("date", "").trim();
        String statusFilter = q.getOrDefault("status", "").trim();

        boolean isPrivileged = AuthService.canAuthorNotices(user);
        boolean isAdmin = AuthService.isAdmin(user);
        String userId = JsonUtil.str(user, "id");

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> n : store.listNotices()) {
            String status = JsonUtil.str(n, "status");
            boolean isPublished = "Published".equalsIgnoreCase(status);

            // Visibility rules:
            // - Students only see Published notices matching their audience/department/class
            // - Teachers/Staff see Published notices + their own Drafts
            // - Administrators see all notices
            if (!isPublished) {
                if (!isPrivileged) continue;
                if (!isAdmin && !userId.equals(JsonUtil.str(n, "authorId"))) continue;
            } else if (!isPrivileged) {
                if (!DataStore.matchesAudience(user,
                        JsonUtil.str(n, "targetAudience"),
                        JsonUtil.str(n, "department"),
                        JsonUtil.str(n, "classGroup"))) {
                    continue;
                }
            }

            if (!statusFilter.isEmpty() && !statusFilter.equalsIgnoreCase("All") && !statusFilter.equalsIgnoreCase(status)) {
                continue;
            }
            if (!category.isEmpty() && !category.equalsIgnoreCase("All")
                    && !category.equalsIgnoreCase(JsonUtil.str(n, "categoryId"))
                    && !category.equalsIgnoreCase(JsonUtil.str(n, "categoryName"))) {
                continue;
            }
            if (!department.isEmpty() && !department.equalsIgnoreCase("All")
                    && !department.equalsIgnoreCase(JsonUtil.str(n, "department"))) {
                continue;
            }
            if (!date.isEmpty() && !date.equals(JsonUtil.str(n, "publicationDate"))) {
                continue;
            }
            if (!keyword.isEmpty()) {
                String hay = (JsonUtil.str(n, "title") + " " + JsonUtil.str(n, "description") + " "
                        + JsonUtil.str(n, "categoryName") + " " + JsonUtil.str(n, "department")).toLowerCase(Locale.ROOT);
                if (!hay.contains(keyword)) continue;
            }
            filtered.add(n);
        }

        sendJson(ex, 200, DataStore.mapOf("notices", filtered, "total", filtered.size()));
    }

    private void handleCreateNotice(HttpExchange ex, Map<String, Object> user) throws IOException {
        if (!AuthService.canAuthorNotices(user)) {
            sendError(ex, 403, "Insufficient permission: only Administrators, Teachers, or Staff can create notices");
            return;
        }
        Map<String, Object> body = readJsonBody(ex);
        String title = requireNonBlank(body, "title", "Notice title is required");
        String description = requireNonBlank(body, "description", "Notice description is required");
        String categoryId = requireNonBlank(body, "categoryId", "Category is required");
        String department = Optional.ofNullable(JsonUtil.str(body, "department")).filter(s -> !s.isBlank()).orElse("All Departments");
        String targetAudience = Optional.ofNullable(JsonUtil.str(body, "targetAudience")).filter(s -> !s.isBlank()).orElse("All");
        String classGroup = Optional.ofNullable(JsonUtil.str(body, "classGroup")).filter(s -> !s.isBlank()).orElse("All");
        String priority = Optional.ofNullable(JsonUtil.str(body, "priority")).filter(s -> !s.isBlank()).orElse("Normal");
        String publicationDate = JsonUtil.str(body, "publicationDate");
        String status = Optional.ofNullable(JsonUtil.str(body, "status")).filter(s -> !s.isBlank()).orElse("Draft");
        if (!"Published".equalsIgnoreCase(status)) status = "Draft";
        else status = "Published";

        Map<String, Object> created = store.createNotice(
                title, description, categoryId, department, targetAudience, classGroup, priority, publicationDate, status, user
        );

        int notifCount = 0;
        if ("Published".equals(status)) {
            notifCount = store.dispatchNotificationsForNotice(created).size();
        }
        sendJson(ex, 201, DataStore.mapOf(
                "notice", created,
                "notificationsDispatched", notifCount,
                "message", "Published".equals(status)
                        ? "Notice created and published successfully"
                        : "Notice saved as draft"
        ));
    }

    private void handleNoticeById(HttpExchange ex, Map<String, Object> user, String path, String method) throws IOException {
        String rest = path.substring("/api/notices/".length());
        if (rest.endsWith("/publish") && method.equals("POST")) {
            // Level 2 DFD: 3.1 Receive Publish Request -> 3.2 Validate -> 3.3 Publish -> 3.4 Status
            String id = rest.substring(0, rest.length() - "/publish".length());
            handlePublishNotice(ex, user, id);
            return;
        }

        String id = rest;
        Map<String, Object> existing = store.findNoticeById(id);
        if (existing == null) {
            sendError(ex, 404, "Notice not found");
            return;
        }

        if (method.equals("GET")) {
            boolean isPublished = "Published".equalsIgnoreCase(JsonUtil.str(existing, "status"));
            if (!isPublished && !AuthService.canManageNotice(user, existing)) {
                sendError(ex, 403, "Insufficient permission to view draft notice");
                return;
            }
            sendJson(ex, 200, DataStore.mapOf("notice", existing));
        } else if (method.equals("PUT") || method.equals("PATCH")) {
            if (!AuthService.canManageNotice(user, existing)) {
                sendError(ex, 403, "Unauthorized action: you can only update your own notices");
                return;
            }
            Map<String, Object> body = readJsonBody(ex);
            Map<String, Object> updated = store.updateNotice(id, body);
            sendJson(ex, 200, DataStore.mapOf("notice", updated, "message", "Notice updated successfully"));
        } else if (method.equals("DELETE")) {
            if (!AuthService.canManageNotice(user, existing)) {
                sendError(ex, 403, "Unauthorized action: you can only delete your own notices");
                return;
            }
            store.deleteNotice(id);
            sendJson(ex, 200, DataStore.mapOf("message", "Notice deleted successfully"));
        } else {
            sendError(ex, 405, "Method not allowed");
        }
    }

    private void handlePublishNotice(HttpExchange ex, Map<String, Object> user, String id) throws IOException {
        // 3.1 Receive Publish Request
        Map<String, Object> body = readJsonBodySafe(ex);
        Map<String, Object> existing = store.findNoticeById(id);

        // 3.2 Validate Notice Details & Permissions
        if (existing == null) {
            sendError(ex, 404, "Notice not found");
            return;
        }
        if (!AuthService.canManageNotice(user, existing)) {
            sendError(ex, 403, "Insufficient permission to publish this notice");
            return;
        }
        if ("Published".equalsIgnoreCase(JsonUtil.str(existing, "status"))) {
            sendError(ex, 400, "Notice is already published");
            return;
        }
        String title = JsonUtil.str(existing, "title");
        String desc = JsonUtil.str(existing, "description");
        if (title == null || title.isBlank() || desc == null || desc.isBlank()) {
            sendError(ex, 400, "Invalid notice details: title and description must not be empty");
            return;
        }

        // 3.3 Publish Notice (update D2 + trigger 6.0 Notification)
        Map<String, Object> updates = new LinkedHashMap<>();
        updates.put("status", "Published");
        if (JsonUtil.str(body, "publicationDate") != null) {
            updates.put("publicationDate", JsonUtil.str(body, "publicationDate"));
        }
        if (JsonUtil.str(body, "targetAudience") != null) {
            updates.put("targetAudience", JsonUtil.str(body, "targetAudience"));
        }
        Map<String, Object> published = store.updateNotice(id, updates);
        List<Map<String, Object>> dispatched = store.dispatchNotificationsForNotice(published);

        // 3.4 Display Publication Status
        sendJson(ex, 200, DataStore.mapOf(
                "notice", published,
                "notificationsDispatched", dispatched.size(),
                "status", "Published",
                "message", "Notice " + id + " published and " + dispatched.size() + " notifications dispatched"
        ));
    }

    // ---- 7.0 Category & Department Management ----
    private void handleCreateCategory(HttpExchange ex, Map<String, Object> user) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can manage categories");
            return;
        }
        Map<String, Object> body = readJsonBody(ex);
        String name = requireNonBlank(body, "name", "Category name is required");
        String desc = JsonUtil.str(body, "description");
        Map<String, Object> cat = store.createCategory(name, desc);
        sendJson(ex, 201, DataStore.mapOf("category", cat, "message", "Category added successfully"));
    }

    private void handleCategoryById(HttpExchange ex, Map<String, Object> user, String path, String method) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can manage categories");
            return;
        }
        String id = path.substring("/api/categories/".length());
        if (method.equals("PUT")) {
            Map<String, Object> body = readJsonBody(ex);
            Map<String, Object> updated = store.updateCategory(id, JsonUtil.str(body, "name"), JsonUtil.str(body, "description"));
            if (updated == null) sendError(ex, 404, "Category not found");
            else sendJson(ex, 200, DataStore.mapOf("category", updated, "message", "Category updated"));
        } else if (method.equals("DELETE")) {
            if (store.deleteCategory(id)) sendJson(ex, 200, DataStore.mapOf("message", "Category deleted"));
            else sendError(ex, 404, "Category not found");
        } else {
            sendError(ex, 405, "Method not allowed");
        }
    }

    private void handleCreateDepartment(HttpExchange ex, Map<String, Object> user) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can manage departments");
            return;
        }
        Map<String, Object> body = readJsonBody(ex);
        String name = requireNonBlank(body, "name", "Department name is required");
        String classesRaw = Optional.ofNullable(JsonUtil.str(body, "classes")).orElse("All");
        List<String> classes = new ArrayList<>();
        for (String c : classesRaw.split(",")) {
            if (!c.isBlank()) classes.add(c.trim());
        }
        if (classes.isEmpty()) classes.add("All");
        Map<String, Object> dept = store.createDepartment(name, classes);
        sendJson(ex, 201, DataStore.mapOf("department", dept, "message", "Department added successfully"));
    }

    private void handleDepartmentById(HttpExchange ex, Map<String, Object> user, String path, String method) throws IOException {
        if (!AuthService.isAdmin(user)) {
            sendError(ex, 403, "Only Administrators can manage departments");
            return;
        }
        String id = path.substring("/api/departments/".length());
        if (method.equals("DELETE")) {
            if (store.deleteDepartment(id)) sendJson(ex, 200, DataStore.mapOf("message", "Department deleted"));
            else sendError(ex, 404, "Department not found");
        } else {
            sendError(ex, 405, "Method not allowed");
        }
    }

    // ---- HTTP Helpers ----
    private static String extractBearerToken(HttpExchange ex) {
        String authHeader = ex.getRequestHeaders().getFirst("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7).trim();
        }
        return null;
    }

    private static Map<String, Object> readJsonBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (raw.isBlank()) throw new IllegalArgumentException("Request body is required");
            return JsonUtil.parseObject(raw);
        }
    }

    private static Map<String, Object> readJsonBodySafe(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String raw = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (raw.isBlank()) return new LinkedHashMap<>();
            return JsonUtil.parseObject(raw);
        }
    }

    private static String requireNonBlank(Map<String, Object> map, String key, String errMsg) {
        String val = JsonUtil.str(map, key);
        if (val == null || val.isBlank()) throw new IllegalArgumentException(errMsg);
        return val.trim();
    }

    private static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> map = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return map;
        for (String pair : rawQuery.split("&")) {
            int idx = pair.indexOf('=');
            if (idx > 0) {
                String k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                map.put(k, v);
            }
        }
        return map;
    }

    private static void addCorsHeaders(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private static void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = JsonUtil.stringify(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, DataStore.mapOf("error", message));
    }
}
