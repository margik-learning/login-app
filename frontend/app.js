// All the frontend's JavaScript. Each page has <body data-page="..."> and runs one function below.
// Rule used everywhere: show text with textContent, never innerHTML, so a name like <script> stays plain text.

const API = window.API_BASE || "";

// Ask the backend for a CSRF token. The backend refuses any POST, PUT or DELETE without it.
async function csrfHeader() {
  const res = await fetch(API + "/api/auth/csrf", { credentials: "include" });
  const data = await res.json();
  return { [data.headerName]: data.token };
}

// One helper for every call. credentials: "include" makes the browser send the session cookie.
async function api(path, { method = "GET", json, form } = {}) {
  const headers = {};
  let body;
  if (method !== "GET") Object.assign(headers, await csrfHeader());
  if (json !== undefined) { headers["Content-Type"] = "application/json"; body = JSON.stringify(json); }
  if (form !== undefined) { body = new URLSearchParams(form); }   // sent as a normal HTML form
  const res = await fetch(API + path, { method, headers, body, credentials: "include" });
  let data = null;
  const text = await res.text();
  if (text) { try { data = JSON.parse(text); } catch { data = null; } }
  return { status: res.status, data };
}

function $(id) { return document.getElementById(id); }

function showMessage(text, kind = "error") {
  const box = $("message");
  box.textContent = text;
  box.className = "message " + kind;
  box.hidden = !text;
}

// Shows the backend's per-field messages under each input.
function showFieldErrors(fields = {}) {
  document.querySelectorAll(".field-error").forEach(el => { el.textContent = ""; });
  for (const [name, msg] of Object.entries(fields)) {
    const el = $(name + "-error");
    if (el) el.textContent = msg;
  }
}

function formValues(form) {
  return Object.fromEntries(new FormData(form).entries());
}

const ERRORS = {
  email_taken: "An account with this email already exists. Try logging in.",
  bad_credentials: "Email or password is wrong.",
  too_many_attempts: "Too many tries. Please wait and try again.",
  invalid_or_expired_token: "This link has expired or was already used. Ask for a new one.",
  not_logged_in: "Please log in first.",
};
function explain(data) {
  return (data && ERRORS[data.error]) || "Something went wrong. Please try again.";
}

const pages = {
  async home() {
    const { status, data } = await api("/api/me");
    if (status === 200) {
      $("greeting").textContent = "Hello, " + data.displayName + ".";
      $("logged-in").hidden = false;
    } else {
      $("logged-out").hidden = false;
    }
  },

  signup() {
    $("signup-form").addEventListener("submit", async (e) => {
      e.preventDefault();
      showMessage(""); showFieldErrors();
      const { status, data } = await api("/api/auth/signup", { method: "POST", json: formValues(e.target) });
      if (status === 201) { window.location.href = "login.html?new=1"; return; }
      if (status === 400 && data && data.fields) { showFieldErrors(data.fields); return; }
      showMessage(explain(data));
    });
  },

  login() {
    if (new URLSearchParams(location.search).has("new")) showMessage("Account created. Now log in.", "ok");
    if (new URLSearchParams(location.search).has("reset")) showMessage("Password changed. Log in with the new one.", "ok");
    $("login-form").addEventListener("submit", async (e) => {
      e.preventDefault();
      showMessage("");
      const { status, data } = await api("/api/auth/login", { method: "POST", form: formValues(e.target) });
      if (status === 200) { window.location.href = "profile.html"; return; }
      if (status === 429 && data) {
        showMessage("Too many tries. Try again in " + Math.ceil(data.retryAfterSeconds / 60) + " minute(s).");
        return;
      }
      showMessage(explain(data));
    });
  },

  async profile() {
    const { status, data } = await api("/api/me");
    if (status !== 200) { window.location.href = "login.html"; return; }
    $("email").textContent = data.email;
    $("display-name").textContent = data.displayName;
    $("since").textContent = new Date(data.createdAt).toLocaleDateString();
    $("name-form").displayName.value = data.displayName;
    $("profile").hidden = false;

    $("name-form").addEventListener("submit", async (e) => {
      e.preventDefault();
      showMessage(""); showFieldErrors();
      const r = await api("/api/me", { method: "PUT", json: formValues(e.target) });
      if (r.status === 200) { $("display-name").textContent = r.data.displayName; showMessage("Saved.", "ok"); return; }
      if (r.status === 400 && r.data && r.data.fields) { showFieldErrors(r.data.fields); return; }
      showMessage(explain(r.data));
    });

    $("logout").addEventListener("click", async () => {
      await api("/api/auth/logout", { method: "POST" });
      window.location.href = "index.html";
    });
  },

  forgot() {
    $("forgot-form").addEventListener("submit", async (e) => {
      e.preventDefault();
      const { status, data } = await api("/api/auth/forgot-password", { method: "POST", json: formValues(e.target) });
      if (status === 202) {
        showMessage("If that email has an account, a reset link is on its way. It works for 30 minutes.", "ok");
        return;
      }
      showMessage(explain(data));
    });
  },

  reset() {
    const token = new URLSearchParams(location.search).get("token") || "";
    $("reset-form").addEventListener("submit", async (e) => {
      e.preventDefault();
      showMessage(""); showFieldErrors();
      const body = { token, newPassword: formValues(e.target).newPassword };
      const { status, data } = await api("/api/auth/reset-password", { method: "POST", json: body });
      if (status === 204) { window.location.href = "login.html?reset=1"; return; }
      if (status === 400 && data && data.fields) { showFieldErrors({ password: data.fields.newPassword || data.fields.password }); return; }
      showMessage(explain(data));
    });
  },
};

const page = document.body.dataset.page;
if (pages[page]) pages[page]();
