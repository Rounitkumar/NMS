const state = {
  token: localStorage.getItem("nms_token") || null,
  user: null,
  categories: [],
  departments: [],
  notices: [],
  notifications: []
};

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

function esc(str) {
  return String(str ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function toast(msg, type = "info") {
  const el = document.createElement("div");
  el.className = `toast ${type}`;
  el.textContent = msg;
  $("#toast-container").appendChild(el);
  setTimeout(() => el.remove(), 3500);
}

async function api(path, options = {}) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (state.token) headers["Authorization"] = `Bearer ${state.token}`;

  // Use in-memory static mode automatically if hosted on GitHub Pages / file://
  if (window.location.hostname.endsWith("github.io") || window.location.protocol === "file:") {
    return staticFallbackApi(path, options);
  }

  try {
    const res = await fetch(path, { ...options, headers });
    const ct = res.headers.get("content-type") || "";
    if (!ct.includes("application/json") && (res.status === 404 || res.status === 405)) {
      return staticFallbackApi(path, options);
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      if (res.status === 401 && path !== "/api/auth/login") {
        clearSession();
      }
      throw new Error(data.error || `Request failed (${res.status})`);
    }
    return data;
  } catch (err) {
    if (err instanceof TypeError) {
      return staticFallbackApi(path, options);
    }
    throw err;
  }
}

// ---- In-Memory Static Fallback (for GitHub Pages without Java backend) ----
const memDb = (() => {
  const today = new Date().toISOString().slice(0, 10);
  return {
    sessions: {},
    users: [
      { id: "USR-ADMIN1", username: "admin", email: "admin@college.edu", pass: "admin123", role: "Administrator", department: "Administration", classGroup: "All", active: true },
      { id: "USR-TEACH1", username: "teacher", email: "prof.sharma@college.edu", pass: "teacher123", role: "Teacher", department: "Computer Science", classGroup: "CSE-3rd Year", active: true },
      { id: "USR-STAFF1", username: "staff", email: "office.staff@college.edu", pass: "staff123", role: "Staff", department: "Administration", classGroup: "All", active: true },
      { id: "USR-STUD1", username: "student", email: "rounit.kumar@college.edu", pass: "student123", role: "Student", department: "Computer Science", classGroup: "CSE-3rd Year", active: true }
    ],
    categories: [
      { id: "CAT-EXAM", name: "Examination", description: "Exam schedules, admit cards, and results" },
      { id: "CAT-HOL", name: "Holiday", description: "Institutional holidays and vacation notices" },
      { id: "CAT-EVT", name: "Event", description: "Seminars, workshops, and cultural fests" },
      { id: "CAT-ASN", name: "Assignment", description: "Coursework deadlines and lab submissions" },
      { id: "CAT-ADM", name: "Admission", description: "Enrollment, registration, and fee notices" },
      { id: "CAT-GEN", name: "General", description: "General campus announcements" }
    ],
    departments: [
      { id: "DEPT-ALL", name: "All Departments" },
      { id: "DEPT-CSE", name: "Computer Science" },
      { id: "DEPT-ECE", name: "Electronics" },
      { id: "DEPT-ME", name: "Mechanical" },
      { id: "DEPT-ADM", name: "Administration" }
    ],
    notices: [
      { id: "NTC-1004", title: "Winter Break & Campus Maintenance Schedule (Draft)", description: "Draft notice regarding winter recess dates and library timing adjustments. Pending final approval.", categoryId: "CAT-HOL", categoryName: "Holiday", department: "All Departments", targetAudience: "All", classGroup: "All", priority: "Normal", status: "Draft", publicationDate: today, authorId: "USR-TEACH1", authorName: "teacher (Teacher)" },
      { id: "NTC-1003", title: "Annual Tech Fest 'Innovate 2026' Registration Open", description: "Registrations are open for Hackathon, Robotics, and Paper Presentation events.", categoryId: "CAT-EVT", categoryName: "Event", department: "All Departments", targetAudience: "All", classGroup: "All", priority: "Normal", status: "Published", publicationDate: today, authorId: "USR-STAFF1", authorName: "staff (Staff)" },
      { id: "NTC-1002", title: "Software Engineering Lab Assignment #4 Submission", description: "All CSE 3rd Year students must submit their SRS & DFD prototype project report before Friday 5:00 PM.", categoryId: "CAT-ASN", categoryName: "Assignment", department: "Computer Science", targetAudience: "Students", classGroup: "CSE-3rd Year", priority: "Important", status: "Published", publicationDate: today, authorId: "USR-TEACH1", authorName: "teacher (Teacher)" },
      { id: "NTC-1001", title: "End-Semester Examination Schedule Released", description: "The end-semester theory and practical examination timetable for all departments is now finalized.", categoryId: "CAT-EXAM", categoryName: "Examination", department: "All Departments", targetAudience: "Students", classGroup: "All", priority: "Urgent", status: "Published", publicationDate: today, authorId: "USR-ADMIN1", authorName: "admin (Administrator)" }
    ],
    notifications: [
      { id: "NOTIF-2001", noticeId: "NTC-1001", noticeTitle: "End-Semester Examination Schedule Released", priority: "Urgent", recipientId: "USR-STUD1", recipientName: "student", recipientEmail: "rounit.kumar@college.edu", channel: "In-App", deliveryStatus: "Delivered", read: false }
    ]
  };
})();

async function staticFallbackApi(fullPath, options = {}) {
  const [path, queryStr] = fullPath.split("?");
  const method = (options.method || "GET").toUpperCase();
  const body = options.body ? JSON.parse(options.body) : {};

  if (path === "/api/auth/login" && method === "POST") {
    const u = memDb.users.find((x) => x.username.toLowerCase() === (body.loginId || "").toLowerCase() || x.email.toLowerCase() === (body.loginId || "").toLowerCase());
    if (!u) throw new Error("Invalid username or email ID");
    if (!u.active) throw new Error("Account is disabled. Contact Administrator.");
    if (u.pass !== body.password) throw new Error("Incorrect password");
    const token = "demo-" + Math.random().toString(36).slice(2);
    memDb.sessions[token] = u.id;
    const { pass, ...safeUser } = u;
    return { token, user: safeUser };
  }

  const uid = memDb.sessions[state.token];
  const currentUser = memDb.users.find((u) => u.id === uid && u.active);
  if (!currentUser) {
    clearSession();
    throw new Error("Unauthorized: please log in");
  }

  if (path === "/api/auth/me") { const { pass, ...safeUser } = currentUser; return { user: safeUser }; }
  if (path === "/api/auth/logout") { delete memDb.sessions[state.token]; return { message: "Logged out" }; }
  if (path === "/api/categories" && method === "GET") return { categories: memDb.categories };
  if (path === "/api/categories" && method === "POST") {
    const c = { id: "CAT-" + Date.now().toString().slice(-4), name: body.name, description: body.description || "" };
    memDb.categories.push(c);
    return { category: c, message: "Category added successfully" };
  }
  if (path.startsWith("/api/categories/") && method === "DELETE") {
    const id = path.split("/").pop();
    memDb.categories = memDb.categories.filter((c) => c.id !== id);
    return { message: "Category deleted" };
  }
  if (path === "/api/departments" && method === "GET") return { departments: memDb.departments };
  if (path === "/api/departments" && method === "POST") {
    const d = { id: "DEPT-" + Date.now().toString().slice(-4), name: body.name };
    memDb.departments.push(d);
    return { department: d, message: "Department added successfully" };
  }
  if (path.startsWith("/api/departments/") && method === "DELETE") {
    const id = path.split("/").pop();
    memDb.departments = memDb.departments.filter((d) => d.id !== id);
    return { message: "Department deleted" };
  }
  if (path === "/api/users" && method === "GET") return { users: memDb.users.map(({ pass, ...u }) => u) };
  if (path === "/api/users" && method === "POST") {
    const u = { id: "USR-" + Date.now().toString().slice(-4), username: body.username, email: body.email, pass: body.password, role: body.role, department: body.department || "All Departments", classGroup: body.classGroup || "All", active: true };
    memDb.users.push(u);
    return { user: u, message: "User created successfully" };
  }
  if (path.startsWith("/api/users/") && method === "PUT") {
    const id = path.split("/").pop();
    const u = memDb.users.find((x) => x.id === id);
    if (u && typeof body.active === "boolean") u.active = body.active;
    return { user: u, message: "User updated" };
  }
  if (path === "/api/notifications" && method === "GET") {
    return { notifications: memDb.notifications.filter((n) => n.recipientId === currentUser.id && n.channel === "In-App") };
  }
  if (path === "/api/notifications/logs" && method === "GET") return { logs: memDb.notifications };
  if (path.startsWith("/api/notifications/") && path.endsWith("/read")) {
    const id = path.split("/")[3];
    const n = memDb.notifications.find((x) => x.id === id);
    if (n) n.read = true;
    return { message: "Marked as read" };
  }
  if (path === "/api/notices" && method === "GET") {
    const p = new URLSearchParams(queryStr || "");
    const q = (p.get("q") || "").toLowerCase();
    const cat = p.get("category") || "";
    const dept = p.get("department") || "";
    const date = p.get("date") || "";
    const status = p.get("status") || "";
    const list = memDb.notices.filter((n) => {
      if (status && status !== "All" && n.status !== status) return false;
      if (cat && cat !== "All" && n.categoryId !== cat && n.categoryName !== cat) return false;
      if (dept && dept !== "All" && n.department !== dept) return false;
      if (date && n.publicationDate !== date) return false;
      if (q && !(n.title + " " + n.description).toLowerCase().includes(q)) return false;
      return true;
    });
    return { notices: list, total: list.length };
  }
  if (path === "/api/notices" && method === "POST") {
    const cat = memDb.categories.find((c) => c.id === body.categoryId);
    const n = {
      id: "NTC-" + Date.now().toString().slice(-4),
      title: body.title, description: body.description, categoryId: body.categoryId,
      categoryName: cat ? cat.name : "General", department: body.department || "All Departments",
      targetAudience: body.targetAudience || "All", classGroup: body.classGroup || "All",
      priority: body.priority || "Normal", status: body.status === "Published" ? "Published" : "Draft",
      publicationDate: body.publicationDate || new Date().toISOString().slice(0, 10),
      authorId: currentUser.id, authorName: `${currentUser.username} (${currentUser.role})`
    };
    memDb.notices.unshift(n);
    return { notice: n, message: n.status === "Published" ? "Notice created and published successfully" : "Notice saved as draft" };
  }
  if (path.startsWith("/api/notices/") && path.endsWith("/publish") && method === "POST") {
    const id = path.split("/")[3];
    const n = memDb.notices.find((x) => x.id === id);
    if (!n) throw new Error("Notice not found");
    n.status = "Published";
    n.publicationDate = body.publicationDate || n.publicationDate;
    memDb.users.forEach((u) => {
      memDb.notifications.unshift({ id: "NOTIF-" + Math.random().toString(36).slice(2, 6).toUpperCase(), noticeId: n.id, noticeTitle: n.title, priority: n.priority, recipientId: u.id, recipientName: u.username, recipientEmail: u.email, channel: "In-App", deliveryStatus: "Delivered", read: false });
    });
    return { notice: n, status: "Published", message: `Notice ${n.id} published successfully` };
  }
  if (path.startsWith("/api/notices/") && method === "GET") {
    const id = path.split("/").pop();
    return { notice: memDb.notices.find((x) => x.id === id) };
  }
  if (path.startsWith("/api/notices/") && method === "PUT") {
    const id = path.split("/").pop();
    const n = memDb.notices.find((x) => x.id === id);
    if (n) Object.assign(n, body);
    return { notice: n, message: "Notice updated successfully" };
  }
  if (path.startsWith("/api/notices/") && method === "DELETE") {
    const id = path.split("/").pop();
    memDb.notices = memDb.notices.filter((x) => x.id !== id);
    return { message: "Notice deleted successfully" };
  }
  throw new Error("Unsupported endpoint in static mode: " + path);
}

// ---- Session & Auth (DFD 1.0) ----
function clearSession() {
  state.token = null;
  state.user = null;
  localStorage.removeItem("nms_token");
  $("#app-view").classList.add("hidden");
  $("#login-view").classList.remove("hidden");
}

async function initSession() {
  if (!state.token) {
    clearSession();
    return;
  }
  try {
    const res = await api("/api/auth/me");
    enterApp(res.user);
  } catch {
    clearSession();
  }
}

function enterApp(user) {
  state.user = user;
  $("#login-view").classList.add("hidden");
  $("#app-view").classList.remove("hidden");

  $("#user-name-label").textContent = user.username;
  $("#user-role-badge").textContent = user.role;
  $("#user-context-label").textContent = `${user.department || "All"} • ${user.classGroup || "All"}`;

  const isAuthor = ["Administrator", "Teacher", "Staff"].includes(user.role);
  const isAdmin = user.role === "Administrator";
  $$(".author-only").forEach((el) => el.classList.toggle("hidden", !isAuthor));
  $$(".admin-only").forEach((el) => el.classList.toggle("hidden", !isAdmin));

  // Default date for notice creation
  $("#nc-date").value = new Date().toISOString().slice(0, 10);

  switchTab("board");
  loadReferenceData().then(() => {
    loadPublishedBoard();
    loadNotifications();
  });
}

// ---- Reference Data (D3) ----
async function loadReferenceData() {
  const [catRes, deptRes] = await Promise.all([api("/api/categories"), api("/api/departments")]);
  state.categories = catRes.categories || [];
  state.departments = deptRes.departments || [];

  const catOptions = state.categories.map((c) => `<option value="${esc(c.id)}">${esc(c.name)}</option>`).join("");
  $("#filter-category").innerHTML = `<option value="All">All Categories</option>` + catOptions;
  $("#nc-category").innerHTML = catOptions;
  $("#edit-category").innerHTML = catOptions;

  const deptOptions = state.departments.map((d) => `<option value="${esc(d.name)}">${esc(d.name)}</option>`).join("");
  const filterDeptOptions = state.departments
    .filter((d) => d.name !== "All Departments")
    .map((d) => `<option value="${esc(d.name)}">${esc(d.name)}</option>`)
    .join("");
  $("#filter-department").innerHTML = `<option value="All">All Departments</option>` + filterDeptOptions;
  $("#nc-department").innerHTML = deptOptions;
}

// ---- Notice Board (DFD 4.0) ----
async function loadPublishedBoard() {
  const params = new URLSearchParams({ status: "Published" });
  const q = $("#search-keyword").value.trim();
  const cat = $("#filter-category").value;
  const dept = $("#filter-department").value;
  const date = $("#filter-date").value;
  if (q) params.set("q", q);
  if (cat && cat !== "All") params.set("category", cat);
  if (dept && dept !== "All") params.set("department", dept);
  if (date) params.set("date", date);

  const res = await api(`/api/notices?${params.toString()}`);
  const list = res.notices || [];
  $("#notice-count-pill").textContent = `${list.length} notice${list.length === 1 ? "" : "s"}`;

  const grid = $("#notice-grid");
  if (list.length === 0) {
    grid.innerHTML = `<div class="card span-2"><p class="muted">No matching notices found for the selected filters.</p></div>`;
    return;
  }

  grid.innerHTML = list.map((n) => `
    <article class="notice-card" data-id="${esc(n.id)}">
      <div class="badge-row">
        <span class="badge badge-${esc((n.priority || "Normal").toLowerCase())}">${esc(n.priority)}</span>
        <span class="badge badge-cat">${esc(n.categoryName)}</span>
      </div>
      <h3>${esc(n.title)}</h3>
      <p class="notice-excerpt">${esc(n.description)}</p>
      <div class="notice-meta">
        <span>${esc(n.department)} • ${esc(n.targetAudience)}</span>
        <span>${esc(n.publicationDate)}</span>
      </div>
    </article>
  `).join("");

  grid.querySelectorAll(".notice-card").forEach((card) => {
    card.addEventListener("click", () => openDetailModal(card.dataset.id));
  });
}

async function openDetailModal(id) {
  try {
    const res = await api(`/api/notices/${encodeURIComponent(id)}`);
    const n = res.notice;
    $("#detail-badges").innerHTML = `
      <span class="badge badge-${esc((n.priority || "Normal").toLowerCase())}">${esc(n.priority)}</span>
      <span class="badge badge-cat">${esc(n.categoryName)}</span>
      <span class="badge badge-${esc((n.status || "Draft").toLowerCase())}">${esc(n.status)}</span>
    `;
    $("#detail-title").textContent = n.title;
    $("#detail-meta").textContent = `ID: ${n.id} • Published: ${n.publicationDate} • Dept: ${n.department} • Audience: ${n.targetAudience} (${n.classGroup}) • By: ${n.authorName}`;
    $("#detail-body").textContent = n.description;
    $("#detail-modal").classList.remove("hidden");
  } catch (err) {
    toast(err.message, "error");
  }
}

// ---- Manage & Publish (DFD 3.0 & 5.0) ----
async function loadManageTable() {
  const res = await api("/api/notices");
  state.notices = res.notices || [];
  const tbody = $("#manage-notices-tbody");

  if (state.notices.length === 0) {
    tbody.innerHTML = `<tr><td colspan="8" class="muted">No notices available.</td></tr>`;
    return;
  }

  tbody.innerHTML = state.notices.map((n) => {
    const canEdit = state.user.role === "Administrator" || n.authorId === state.user.id;
    const isDraft = n.status === "Draft";
    return `
      <tr>
        <td><code>${esc(n.id)}</code></td>
        <td><strong>${esc(n.title)}</strong></td>
        <td>${esc(n.categoryName)}</td>
        <td>${esc(n.targetAudience)} / ${esc(n.department)}</td>
        <td><span class="badge badge-${esc(n.priority.toLowerCase())}">${esc(n.priority)}</span></td>
        <td><span class="badge badge-${esc(n.status.toLowerCase())}">${esc(n.status)}</span></td>
        <td>${esc(n.publicationDate)}</td>
        <td>
          <div class="action-group">
            ${isDraft && canEdit ? `<button class="btn btn-success btn-sm" data-publish="${esc(n.id)}">Publish</button>` : ""}
            ${canEdit ? `<button class="btn btn-outline btn-sm" data-edit="${esc(n.id)}">Edit</button>` : ""}
            ${canEdit ? `<button class="btn btn-danger btn-sm" data-delete="${esc(n.id)}">Delete</button>` : ""}
          </div>
        </td>
      </tr>
    `;
  }).join("");

  tbody.querySelectorAll("[data-publish]").forEach((btn) =>
    btn.addEventListener("click", () => publishNotice(btn.dataset.publish))
  );
  tbody.querySelectorAll("[data-edit]").forEach((btn) =>
    btn.addEventListener("click", () => openEditModal(btn.dataset.edit))
  );
  tbody.querySelectorAll("[data-delete]").forEach((btn) =>
    btn.addEventListener("click", () => deleteNotice(btn.dataset.delete))
  );
}

async function publishNotice(id) {
  try {
    const res = await api(`/api/notices/${encodeURIComponent(id)}/publish`, {
      method: "POST",
      body: JSON.stringify({ publicationDate: new Date().toISOString().slice(0, 10) })
    });
    toast(res.message, "success");
    await Promise.all([loadManageTable(), loadPublishedBoard(), loadNotifications()]);
  } catch (err) {
    toast(err.message, "error");
  }
}

function openEditModal(id) {
  const n = state.notices.find((x) => x.id === id);
  if (!n) return;
  $("#edit-id").value = n.id;
  $("#edit-title").value = n.title;
  $("#edit-category").value = n.categoryId;
  $("#edit-priority").value = n.priority;
  $("#edit-description").value = n.description;
  $("#edit-modal").classList.remove("hidden");
}

async function deleteNotice(id) {
  if (!confirm(`Delete notice ${id}? This action cannot be undone.`)) return;
  try {
    const res = await api(`/api/notices/${encodeURIComponent(id)}`, { method: "DELETE" });
    toast(res.message, "success");
    await Promise.all([loadManageTable(), loadPublishedBoard()]);
  } catch (err) {
    toast(err.message, "error");
  }
}

// ---- Notifications (DFD 6.0) ----
async function loadNotifications() {
  try {
    const res = await api("/api/notifications");
    state.notifications = res.notifications || [];
    const unread = state.notifications.filter((n) => !n.read).length;
    const badge = $("#notif-badge");
    badge.textContent = unread;
    badge.classList.toggle("hidden", unread === 0);

    const listEl = $("#notif-list");
    if (state.notifications.length === 0) {
      listEl.innerHTML = `<div class="notif-item muted">No notifications yet.</div>`;
      return;
    }
    listEl.innerHTML = state.notifications.map((n) => `
      <div class="notif-item ${n.read ? "" : "unread"}" data-notif="${esc(n.id)}" data-notice="${esc(n.noticeId)}">
        <div><strong>[${esc(n.priority)}]</strong> ${esc(n.noticeTitle)}</div>
        <div class="muted small">${esc(n.channel)} • ${n.read ? "Read" : "New Alert"}</div>
      </div>
    `).join("");

    listEl.querySelectorAll(".notif-item[data-notif]").forEach((item) => {
      item.addEventListener("click", async () => {
        await api(`/api/notifications/${encodeURIComponent(item.dataset.notif)}/read`, { method: "POST" });
        $("#notif-dropdown").classList.add("hidden");
        loadNotifications();
        openDetailModal(item.dataset.notice);
      });
    });
  } catch { /* ignore */ }
}

async function loadNotificationLogs() {
  try {
    const res = await api("/api/notifications/logs");
    const logs = res.logs || [];
    const tbody = $("#notif-logs-tbody");
    tbody.innerHTML = logs.map((l) => `
      <tr>
        <td><code>${esc(l.id)}</code></td>
        <td><code>${esc(l.noticeId)}</code></td>
        <td>${esc(l.noticeTitle)}</td>
        <td>${esc(l.recipientName)} (${esc(l.recipientEmail)})</td>
        <td>${esc(l.channel)}</td>
        <td><span class="badge badge-${esc((l.priority || "Normal").toLowerCase())}">${esc(l.priority)}</span></td>
        <td><span class="badge badge-published">${esc(l.deliveryStatus)}</span></td>
      </tr>
    `).join("");
  } catch (err) {
    toast(err.message, "error");
  }
}

// ---- Admin Console (DFD 1.0 & 7.0) ----
async function loadAdminConsole() {
  if (state.user.role !== "Administrator") return;
  const [usersRes] = await Promise.all([api("/api/users"), loadReferenceData()]);

  const usersTbody = $("#admin-users-tbody");
  usersTbody.innerHTML = (usersRes.users || []).map((u) => `
    <tr>
      <td><strong>${esc(u.username)}</strong><div class="muted small">${esc(u.email)}</div></td>
      <td>${esc(u.role)}</td>
      <td>${esc(u.department)}</td>
      <td><span class="badge ${u.active ? "badge-published" : "badge-urgent"}">${u.active ? "Active" : "Disabled"}</span></td>
      <td>
        <button class="btn btn-outline btn-sm" data-toggle-user="${esc(u.id)}" data-active="${u.active}">
          ${u.active ? "Disable" : "Enable"}
        </button>
      </td>
    </tr>
  `).join("");

  usersTbody.querySelectorAll("[data-toggle-user]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      const nextActive = btn.dataset.active !== "true";
      try {
        await api(`/api/users/${encodeURIComponent(btn.dataset.toggleUser)}`, {
          method: "PUT",
          body: JSON.stringify({ active: nextActive })
        });
        toast(`User ${nextActive ? "enabled" : "disabled"}`, "success");
        loadAdminConsole();
      } catch (err) {
        toast(err.message, "error");
      }
    });
  });

  $("#admin-cat-list").innerHTML = state.categories.map((c) => `
    <li>
      <span><strong>${esc(c.name)}</strong> <span class="muted small">${esc(c.description)}</span></span>
      <button class="btn btn-danger btn-sm" data-del-cat="${esc(c.id)}">Delete</button>
    </li>
  `).join("");

  $$("[data-del-cat]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await api(`/api/categories/${encodeURIComponent(btn.dataset.delCat)}`, { method: "DELETE" });
        toast("Category deleted", "success");
        loadAdminConsole();
      } catch (err) {
        toast(err.message, "error");
      }
    });
  });

  $("#admin-dept-list").innerHTML = state.departments.map((d) => `
    <li>
      <span><strong>${esc(d.name)}</strong></span>
      <button class="btn btn-danger btn-sm" data-del-dept="${esc(d.id)}">Delete</button>
    </li>
  `).join("");

  $$("[data-del-dept]").forEach((btn) => {
    btn.addEventListener("click", async () => {
      try {
        await api(`/api/departments/${encodeURIComponent(btn.dataset.delDept)}`, { method: "DELETE" });
        toast("Department deleted", "success");
        loadAdminConsole();
      } catch (err) {
        toast(err.message, "error");
      }
    });
  });
}

// ---- Navigation & Events ----
function switchTab(tabName) {
  $$(".nav-item").forEach((b) => b.classList.toggle("active", b.dataset.tab === tabName));
  $$(".tab-panel").forEach((p) => {
    const match = p.id === `tab-${tabName}`;
    p.classList.toggle("hidden", !match);
    p.classList.toggle("active", match);
  });

  if (tabName === "board") loadPublishedBoard();
  if (tabName === "manage") loadManageTable();
  if (tabName === "notifications") loadNotificationLogs();
  if (tabName === "admin") loadAdminConsole();
}

document.addEventListener("DOMContentLoaded", () => {
  // Login form
  $("#login-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const errBox = $("#login-error");
    errBox.classList.add("hidden");
    try {
      const res = await api("/api/auth/login", {
        method: "POST",
        body: JSON.stringify({
          loginId: $("#login-id").value.trim(),
          password: $("#login-password").value
        })
      });
      state.token = res.token;
      localStorage.setItem("nms_token", res.token);
      enterApp(res.user);
      toast(`Welcome back, ${res.user.username}!`, "success");
    } catch (err) {
      errBox.textContent = err.message;
      errBox.classList.remove("hidden");
    }
  });

  // Demo quick-fill buttons
  $$(".btn-chip").forEach((btn) => {
    btn.addEventListener("click", () => {
      $("#login-id").value = btn.dataset.user;
      $("#login-password").value = btn.dataset.pass;
    });
  });

  $("#logout-btn").addEventListener("click", async () => {
    try { await api("/api/auth/logout", { method: "POST" }); } catch { /* ignore */ }
    clearSession();
    toast("Logged out");
  });

  // Sidebar navigation
  $$("#sidebar-nav .nav-item").forEach((btn) => {
    btn.addEventListener("click", () => switchTab(btn.dataset.tab));
  });

  // Search & Filters
  $("#search-keyword").addEventListener("input", loadPublishedBoard);
  $("#filter-category").addEventListener("change", loadPublishedBoard);
  $("#filter-department").addEventListener("change", loadPublishedBoard);
  $("#filter-date").addEventListener("change", loadPublishedBoard);
  $("#clear-filters-btn").addEventListener("click", () => {
    $("#search-keyword").value = "";
    $("#filter-category").value = "All";
    $("#filter-department").value = "All";
    $("#filter-date").value = "";
    loadPublishedBoard();
  });

  // Create Notice (handles Draft vs Published submitter)
  let pendingCreateStatus = "Draft";
  $$("#create-notice-form button[type='submit']").forEach((btn) => {
    btn.addEventListener("click", () => {
      pendingCreateStatus = btn.dataset.status || "Draft";
    });
  });
  $("#create-notice-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      const res = await api("/api/notices", {
        method: "POST",
        body: JSON.stringify({
          title: $("#nc-title").value.trim(),
          categoryId: $("#nc-category").value,
          priority: $("#nc-priority").value,
          department: $("#nc-department").value,
          targetAudience: $("#nc-audience").value,
          classGroup: $("#nc-class").value.trim() || "All",
          publicationDate: $("#nc-date").value,
          description: $("#nc-description").value.trim(),
          status: pendingCreateStatus
        })
      });
      toast(res.message, "success");
      $("#create-notice-form").reset();
      $("#nc-class").value = "All";
      $("#nc-date").value = new Date().toISOString().slice(0, 10);
      loadNotifications();
      switchTab(pendingCreateStatus === "Published" ? "board" : "manage");
    } catch (err) {
      toast(err.message, "error");
    }
  });

  // Edit Notice
  $("#edit-notice-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const id = $("#edit-id").value;
    try {
      const res = await api(`/api/notices/${encodeURIComponent(id)}`, {
        method: "PUT",
        body: JSON.stringify({
          title: $("#edit-title").value.trim(),
          categoryId: $("#edit-category").value,
          priority: $("#edit-priority").value,
          description: $("#edit-description").value.trim()
        })
      });
      toast(res.message, "success");
      $("#edit-modal").classList.add("hidden");
      loadManageTable();
      loadPublishedBoard();
    } catch (err) {
      toast(err.message, "error");
    }
  });

  // Notification Bell
  $("#notif-bell-btn").addEventListener("click", (e) => {
    e.stopPropagation();
    $("#notif-dropdown").classList.toggle("hidden");
  });
  document.addEventListener("click", (e) => {
    if (!e.target.closest(".notif-wrapper")) {
      $("#notif-dropdown").classList.add("hidden");
    }
  });
  $("#refresh-logs-btn").addEventListener("click", loadNotificationLogs);

  // Admin: Create User, Category, Department
  $("#create-user-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      const res = await api("/api/users", {
        method: "POST",
        body: JSON.stringify({
          username: $("#nu-username").value.trim(),
          email: $("#nu-email").value.trim(),
          password: $("#nu-password").value,
          role: $("#nu-role").value,
          department: $("#nu-dept").value.trim(),
          classGroup: $("#nu-class").value.trim()
        })
      });
      toast(res.message, "success");
      $("#create-user-form").reset();
      loadAdminConsole();
    } catch (err) {
      toast(err.message, "error");
    }
  });

  $("#create-cat-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      const res = await api("/api/categories", {
        method: "POST",
        body: JSON.stringify({
          name: $("#cat-name").value.trim(),
          description: $("#cat-desc").value.trim()
        })
      });
      toast(res.message, "success");
      $("#create-cat-form").reset();
      loadAdminConsole();
    } catch (err) {
      toast(err.message, "error");
    }
  });

  $("#create-dept-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
      const res = await api("/api/departments", {
        method: "POST",
        body: JSON.stringify({
          name: $("#dept-name").value.trim(),
          classes: $("#dept-classes").value.trim()
        })
      });
      toast(res.message, "success");
      $("#create-dept-form").reset();
      loadAdminConsole();
    } catch (err) {
      toast(err.message, "error");
    }
  });

  // Modals & Print
  $$("[data-close-modal]").forEach((el) => {
    el.addEventListener("click", () => {
      document.getElementById(el.dataset.closeModal).classList.add("hidden");
    });
  });
  $("#print-notice-btn").addEventListener("click", () => window.print());

  initSession();
});
