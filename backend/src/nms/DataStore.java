package nms;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * In-memory data store (no database) for Users, Notices,
 * Categories & Departments, and Notifications.
 */
public final class DataStore {
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final SecureRandom random = new SecureRandom();

    private final List<Map<String, Object>> users = new ArrayList<>();
    private final List<Map<String, Object>> notices = new ArrayList<>();
    private final List<Map<String, Object>> categories = new ArrayList<>();
    private final List<Map<String, Object>> departments = new ArrayList<>();
    private final List<Map<String, Object>> notifications = new ArrayList<>();

    public DataStore() {
        seedDefaults();
    }

    private void saveList(String filename, List<Map<String, Object>> data) {
        // No-op: pure in-memory store without database persistence.
    }

    // ---- Password Hashing ----
    public String hashPassword(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public String newSalt() {
        byte[] b = new byte[12];
        random.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public String newId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    // ---- Seed Data ----
    private void seedDefaults() {
        String now = Instant.now().toString();
        String today = LocalDate.now().toString();
        String yesterday = LocalDate.now().minusDays(1).toString();
        String twoDaysAgo = LocalDate.now().minusDays(2).toString();

        // D1: Users
        addSeedUser("USR-ADMIN1", "admin", "admin@college.edu", "+91-9876543210", "admin123", "Administrator", "Administration", "All", true, now);
        addSeedUser("USR-TEACH1", "teacher", "prof.sharma@college.edu", "+91-9876543211", "teacher123", "Teacher", "Computer Science", "CSE-3rd Year", true, now);
        addSeedUser("USR-STAFF1", "staff", "office.staff@college.edu", "+91-9876543212", "staff123", "Staff", "Administration", "All", true, now);
        addSeedUser("USR-STUD1", "student", "rounit.kumar@college.edu", "+91-9876543213", "student123", "Student", "Computer Science", "CSE-3rd Year", true, now);
        addSeedUser("USR-STUD2", "ananya", "ananya.roy@college.edu", "+91-9876543214", "student123", "Student", "Electronics", "ECE-2nd Year", true, now);

        // D3: Categories
        categories.add(mapOf("id", "CAT-EXAM", "name", "Examination", "description", "Exam schedules, admit cards, and results"));
        categories.add(mapOf("id", "CAT-HOL", "name", "Holiday", "description", "Institutional holidays and vacation notices"));
        categories.add(mapOf("id", "CAT-EVT", "name", "Event", "description", "Seminars, workshops, and cultural fests"));
        categories.add(mapOf("id", "CAT-ASN", "name", "Assignment", "description", "Coursework deadlines and lab submissions"));
        categories.add(mapOf("id", "CAT-ADM", "name", "Admission", "description", "Enrollment, registration, and fee notices"));
        categories.add(mapOf("id", "CAT-GEN", "name", "General", "description", "General campus announcements"));

        // D3: Departments & Classes
        departments.add(mapOf("id", "DEPT-ALL", "name", "All Departments", "classes", List.of("All")));
        departments.add(mapOf("id", "DEPT-CSE", "name", "Computer Science", "classes", List.of("CSE-1st Year", "CSE-2nd Year", "CSE-3rd Year", "CSE-4th Year")));
        departments.add(mapOf("id", "DEPT-ECE", "name", "Electronics", "classes", List.of("ECE-1st Year", "ECE-2nd Year", "ECE-3rd Year", "ECE-4th Year")));
        departments.add(mapOf("id", "DEPT-ME", "name", "Mechanical", "classes", List.of("ME-1st Year", "ME-2nd Year", "ME-3rd Year", "ME-4th Year")));
        departments.add(mapOf("id", "DEPT-ADM", "name", "Administration", "classes", List.of("All")));

        // D2: Notices (Published + Drafts)
        notices.add(mapOf(
                "id", "NTC-1001",
                "title", "End-Semester Examination Schedule Released",
                "description", "The end-semester theory and practical examination timetable for all B.Tech departments is now finalized. Students must carry their valid college ID card and admit card to the examination hall 15 minutes prior to reporting time.",
                "categoryId", "CAT-EXAM",
                "categoryName", "Examination",
                "department", "All Departments",
                "targetAudience", "Students",
                "classGroup", "All",
                "priority", "Urgent",
                "status", "Published",
                "publicationDate", today,
                "authorId", "USR-ADMIN1",
                "authorName", "admin (Administrator)",
                "createdAt", now,
                "updatedAt", now
        ));
        notices.add(mapOf(
                "id", "NTC-1002",
                "title", "Software Engineering Lab Assignment #4 Submission",
                "description", "All CSE 3rd Year students are required to submit their SRS & DFD prototype project report and executable demo before Friday 5:00 PM via the department portal.",
                "categoryId", "CAT-ASN",
                "categoryName", "Assignment",
                "department", "Computer Science",
                "targetAudience", "Students",
                "classGroup", "CSE-3rd Year",
                "priority", "Important",
                "status", "Published",
                "publicationDate", yesterday,
                "authorId", "USR-TEACH1",
                "authorName", "teacher (Teacher)",
                "createdAt", now,
                "updatedAt", now
        ));
        notices.add(mapOf(
                "id", "NTC-1003",
                "title", "Annual Tech Fest 'Innovate 2026' Registration Open",
                "description", "Registrations are open for Hackathon, Robotics, and Paper Presentation events. Faculty coordinators and student volunteers should attend the briefing in Auditorium B at 3:00 PM.",
                "categoryId", "CAT-EVT",
                "categoryName", "Event",
                "department", "All Departments",
                "targetAudience", "All",
                "classGroup", "All",
                "priority", "Normal",
                "status", "Published",
                "publicationDate", twoDaysAgo,
                "authorId", "USR-STAFF1",
                "authorName", "staff (Staff)",
                "createdAt", now,
                "updatedAt", now
        ));
        notices.add(mapOf(
                "id", "NTC-1004",
                "title", "Winter Break & Campus Maintenance Schedule (Draft)",
                "description", "Draft notice regarding winter recess dates and library timing adjustments during the maintenance window. Pending final approval before publication.",
                "categoryId", "CAT-HOL",
                "categoryName", "Holiday",
                "department", "All Departments",
                "targetAudience", "All",
                "classGroup", "All",
                "priority", "Normal",
                "status", "Draft",
                "publicationDate", today,
                "authorId", "USR-TEACH1",
                "authorName", "teacher (Teacher)",
                "createdAt", now,
                "updatedAt", now
        ));

        // D4: Notifications for initial published notices
        notifications.add(mapOf(
                "id", "NOTIF-2001",
                "noticeId", "NTC-1001",
                "noticeTitle", "End-Semester Examination Schedule Released",
                "priority", "Urgent",
                "recipientId", "USR-STUD1",
                "recipientName", "student",
                "recipientEmail", "rounit.kumar@college.edu",
                "channel", "In-App",
                "deliveryStatus", "Delivered",
                "read", false,
                "createdAt", now
        ));
        notifications.add(mapOf(
                "id", "NOTIF-2002",
                "noticeId", "NTC-1001",
                "noticeTitle", "End-Semester Examination Schedule Released",
                "priority", "Urgent",
                "recipientId", "USR-STUD1",
                "recipientName", "student",
                "recipientEmail", "rounit.kumar@college.edu",
                "channel", "Email",
                "deliveryStatus", "Delivered",
                "read", true,
                "createdAt", now
        ));
        notifications.add(mapOf(
                "id", "NOTIF-2003",
                "noticeId", "NTC-1002",
                "noticeTitle", "Software Engineering Lab Assignment #4 Submission",
                "priority", "Important",
                "recipientId", "USR-STUD1",
                "recipientName", "student",
                "recipientEmail", "rounit.kumar@college.edu",
                "channel", "In-App",
                "deliveryStatus", "Delivered",
                "read", false,
                "createdAt", now
        ));
    }

    private void addSeedUser(String id, String username, String email, String phone, String rawPassword,
                             String role, String department, String classGroup, boolean active, String createdAt) {
        String salt = newSalt();
        String hash = hashPassword(rawPassword, salt);
        users.add(mapOf(
                "id", id,
                "username", username,
                "email", email,
                "phone", phone,
                "passwordSalt", salt,
                "passwordHash", hash,
                "role", role,
                "department", department,
                "classGroup", classGroup,
                "active", active,
                "createdAt", createdAt
        ));
    }

    public static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    // ---- D1: User Operations (DFD 1.0) ----
    public Map<String, Object> findUserByLogin(String loginId) {
        lock.readLock().lock();
        try {
            for (Map<String, Object> u : users) {
                if (loginId.equalsIgnoreCase(JsonUtil.str(u, "username")) ||
                    loginId.equalsIgnoreCase(JsonUtil.str(u, "email"))) {
                    return new LinkedHashMap<>(u);
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, Object> findUserById(String id) {
        lock.readLock().lock();
        try {
            for (Map<String, Object> u : users) {
                if (id.equals(JsonUtil.str(u, "id"))) {
                    return new LinkedHashMap<>(u);
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Map<String, Object>> listUsersSanitized() {
        lock.readLock().lock();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> u : users) {
                out.add(sanitizeUser(u));
            }
            return out;
        } finally {
            lock.readLock().unlock();
        }
    }

    public static Map<String, Object> sanitizeUser(Map<String, Object> u) {
        Map<String, Object> copy = new LinkedHashMap<>(u);
        copy.remove("passwordHash");
        copy.remove("passwordSalt");
        return copy;
    }

    public Map<String, Object> createUser(String username, String email, String phone, String password,
                                          String role, String department, String classGroup) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> existing : users) {
                if (username.equalsIgnoreCase(JsonUtil.str(existing, "username")) ||
                    email.equalsIgnoreCase(JsonUtil.str(existing, "email"))) {
                    throw new IllegalArgumentException("Username or email already exists");
                }
            }
            String salt = newSalt();
            String hash = hashPassword(password, salt);
            Map<String, Object> user = mapOf(
                    "id", newId("USR"),
                    "username", username,
                    "email", email,
                    "phone", phone == null ? "" : phone,
                    "passwordSalt", salt,
                    "passwordHash", hash,
                    "role", role,
                    "department", department == null ? "All Departments" : department,
                    "classGroup", classGroup == null ? "All" : classGroup,
                    "active", true,
                    "createdAt", Instant.now().toString()
            );
            users.add(user);
            saveList("users.json", users);
            return sanitizeUser(user);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Map<String, Object> updateUser(String id, Map<String, Object> updates) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> u : users) {
                if (id.equals(JsonUtil.str(u, "id"))) {
                    if (updates.containsKey("role") && JsonUtil.str(updates, "role") != null) {
                        u.put("role", JsonUtil.str(updates, "role"));
                    }
                    if (updates.containsKey("department") && JsonUtil.str(updates, "department") != null) {
                        u.put("department", JsonUtil.str(updates, "department"));
                    }
                    if (updates.containsKey("classGroup") && JsonUtil.str(updates, "classGroup") != null) {
                        u.put("classGroup", JsonUtil.str(updates, "classGroup"));
                    }
                    if (updates.containsKey("phone") && JsonUtil.str(updates, "phone") != null) {
                        u.put("phone", JsonUtil.str(updates, "phone"));
                    }
                    if (updates.containsKey("active") && updates.get("active") instanceof Boolean b) {
                        u.put("active", b);
                    }
                    String newPass = JsonUtil.str(updates, "password");
                    if (newPass != null && !newPass.isBlank()) {
                        String salt = newSalt();
                        u.put("passwordSalt", salt);
                        u.put("passwordHash", hashPassword(newPass, salt));
                    }
                    saveList("users.json", users);
                    return sanitizeUser(u);
                }
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ---- D2: Notice Operations (DFD 2.0, 3.0, 4.0, 5.0) ----
    public List<Map<String, Object>> listNotices() {
        lock.readLock().lock();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> n : notices) {
                out.add(new LinkedHashMap<>(n));
            }
            // Most recent first
            Collections.reverse(out);
            return out;
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, Object> findNoticeById(String id) {
        lock.readLock().lock();
        try {
            for (Map<String, Object> n : notices) {
                if (id.equals(JsonUtil.str(n, "id"))) {
                    return new LinkedHashMap<>(n);
                }
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, Object> createNotice(String title, String description, String categoryId,
                                            String department, String targetAudience, String classGroup,
                                            String priority, String publicationDate, String status,
                                            Map<String, Object> author) throws IOException {
        lock.writeLock().lock();
        try {
            String categoryName = resolveCategoryName(categoryId);
            String now = Instant.now().toString();
            Map<String, Object> notice = mapOf(
                    "id", newId("NTC"),
                    "title", title,
                    "description", description,
                    "categoryId", categoryId,
                    "categoryName", categoryName,
                    "department", department,
                    "targetAudience", targetAudience,
                    "classGroup", classGroup == null || classGroup.isBlank() ? "All" : classGroup,
                    "priority", priority,
                    "status", status,
                    "publicationDate", publicationDate == null || publicationDate.isBlank() ? LocalDate.now().toString() : publicationDate,
                    "authorId", JsonUtil.str(author, "id"),
                    "authorName", JsonUtil.str(author, "username") + " (" + JsonUtil.str(author, "role") + ")",
                    "createdAt", now,
                    "updatedAt", now
            );
            notices.add(notice);
            saveList("notices.json", notices);
            return new LinkedHashMap<>(notice);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Map<String, Object> updateNotice(String id, Map<String, Object> updates) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> n : notices) {
                if (id.equals(JsonUtil.str(n, "id"))) {
                    copyIfPresent(updates, n, "title");
                    copyIfPresent(updates, n, "description");
                    copyIfPresent(updates, n, "department");
                    copyIfPresent(updates, n, "targetAudience");
                    copyIfPresent(updates, n, "classGroup");
                    copyIfPresent(updates, n, "priority");
                    copyIfPresent(updates, n, "publicationDate");
                    copyIfPresent(updates, n, "status");
                    String catId = JsonUtil.str(updates, "categoryId");
                    if (catId != null && !catId.isBlank()) {
                        n.put("categoryId", catId);
                        n.put("categoryName", resolveCategoryName(catId));
                    }
                    n.put("updatedAt", Instant.now().toString());
                    saveList("notices.json", notices);
                    return new LinkedHashMap<>(n);
                }
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean deleteNotice(String id) throws IOException {
        lock.writeLock().lock();
        try {
            boolean removed = notices.removeIf(n -> id.equals(JsonUtil.str(n, "id")));
            if (removed) {
                saveList("notices.json", notices);
            }
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    private String resolveCategoryName(String categoryId) {
        for (Map<String, Object> c : categories) {
            if (categoryId.equals(JsonUtil.str(c, "id"))) {
                return JsonUtil.str(c, "name");
            }
        }
        return "General";
    }

    private static void copyIfPresent(Map<String, Object> src, Map<String, Object> dst, String key) {
        String val = JsonUtil.str(src, key);
        if (val != null && !val.isBlank()) {
            dst.put(key, val);
        }
    }

    // ---- D3: Categories & Departments (DFD 7.0) ----
    public List<Map<String, Object>> listCategories() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(categories);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, Object> createCategory(String name, String description) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> c : categories) {
                if (name.equalsIgnoreCase(JsonUtil.str(c, "name"))) {
                    throw new IllegalArgumentException("Category already exists");
                }
            }
            Map<String, Object> cat = mapOf("id", newId("CAT"), "name", name, "description", description == null ? "" : description);
            categories.add(cat);
            saveList("categories.json", categories);
            return new LinkedHashMap<>(cat);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Map<String, Object> updateCategory(String id, String name, String description) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> c : categories) {
                if (id.equals(JsonUtil.str(c, "id"))) {
                    if (name != null && !name.isBlank()) c.put("name", name);
                    if (description != null) c.put("description", description);
                    saveList("categories.json", categories);
                    return new LinkedHashMap<>(c);
                }
            }
            return null;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean deleteCategory(String id) throws IOException {
        lock.writeLock().lock();
        try {
            boolean removed = categories.removeIf(c -> id.equals(JsonUtil.str(c, "id")));
            if (removed) saveList("categories.json", categories);
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<Map<String, Object>> listDepartments() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(departments);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Map<String, Object> createDepartment(String name, List<String> classes) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> d : departments) {
                if (name.equalsIgnoreCase(JsonUtil.str(d, "name"))) {
                    throw new IllegalArgumentException("Department already exists");
                }
            }
            Map<String, Object> dept = mapOf("id", newId("DEPT"), "name", name, "classes", classes);
            departments.add(dept);
            saveList("departments.json", departments);
            return new LinkedHashMap<>(dept);
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean deleteDepartment(String id) throws IOException {
        lock.writeLock().lock();
        try {
            boolean removed = departments.removeIf(d -> id.equals(JsonUtil.str(d, "id")));
            if (removed) saveList("departments.json", departments);
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ---- D4: Notifications (DFD 6.0) ----
    public List<Map<String, Object>> dispatchNotificationsForNotice(Map<String, Object> notice) throws IOException {
        lock.writeLock().lock();
        try {
            List<Map<String, Object>> created = new ArrayList<>();
            String targetAudience = JsonUtil.str(notice, "targetAudience");
            String noticeDept = JsonUtil.str(notice, "department");
            String noticeClass = JsonUtil.str(notice, "classGroup");
            String now = Instant.now().toString();

            for (Map<String, Object> user : users) {
                if (!JsonUtil.bool(user, "active", true)) continue;
                if (!matchesAudience(user, targetAudience, noticeDept, noticeClass)) continue;

                // Simulated Notification Service channels: In-App + Email (plus SMS for Urgent)
                List<String> channels = new ArrayList<>(List.of("In-App", "Email"));
                if ("Urgent".equalsIgnoreCase(JsonUtil.str(notice, "priority"))) {
                    channels.add("SMS");
                }
                for (String channel : channels) {
                    Map<String, Object> notif = mapOf(
                            "id", newId("NOTIF"),
                            "noticeId", JsonUtil.str(notice, "id"),
                            "noticeTitle", JsonUtil.str(notice, "title"),
                            "priority", JsonUtil.str(notice, "priority"),
                            "recipientId", JsonUtil.str(user, "id"),
                            "recipientName", JsonUtil.str(user, "username"),
                            "recipientEmail", JsonUtil.str(user, "email"),
                            "channel", channel,
                            "deliveryStatus", "Delivered",
                            "read", false,
                            "createdAt", now
                    );
                    notifications.add(notif);
                    created.add(notif);
                }
            }
            saveList("notifications.json", notifications);
            return created;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public static boolean matchesAudience(Map<String, Object> user, String targetAudience, String noticeDept, String noticeClass) {
        String role = JsonUtil.str(user, "role");
        String userDept = JsonUtil.str(user, "department");
        String userClass = JsonUtil.str(user, "classGroup");

        if ("Administrator".equalsIgnoreCase(role)) return true;

        boolean audienceOk = "All".equalsIgnoreCase(targetAudience)
                || ("Students".equalsIgnoreCase(targetAudience) && "Student".equalsIgnoreCase(role))
                || ("Teachers".equalsIgnoreCase(targetAudience) && "Teacher".equalsIgnoreCase(role))
                || ("Staff".equalsIgnoreCase(targetAudience) && ("Staff".equalsIgnoreCase(role) || "Teacher".equalsIgnoreCase(role)));

        if (!audienceOk) return false;

        boolean deptOk = noticeDept == null || noticeDept.isBlank()
                || "All Departments".equalsIgnoreCase(noticeDept)
                || noticeDept.equalsIgnoreCase(userDept);

        boolean classOk = noticeClass == null || noticeClass.isBlank()
                || "All".equalsIgnoreCase(noticeClass)
                || noticeClass.equalsIgnoreCase(userClass);

        return deptOk && classOk;
    }

    public List<Map<String, Object>> listNotificationsForUser(String userId) {
        lock.readLock().lock();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> n : notifications) {
                if (userId.equals(JsonUtil.str(n, "recipientId")) && "In-App".equalsIgnoreCase(JsonUtil.str(n, "channel"))) {
                    out.add(new LinkedHashMap<>(n));
                }
            }
            Collections.reverse(out);
            return out;
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Map<String, Object>> listAllNotificationLogs() {
        lock.readLock().lock();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Map<String, Object> n : notifications) {
                out.add(new LinkedHashMap<>(n));
            }
            Collections.reverse(out);
            return out;
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean markNotificationRead(String notifId, String userId) throws IOException {
        lock.writeLock().lock();
        try {
            for (Map<String, Object> n : notifications) {
                if (notifId.equals(JsonUtil.str(n, "id")) && userId.equals(JsonUtil.str(n, "recipientId"))) {
                    n.put("read", true);
                    saveList("notifications.json", notifications);
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }
}
