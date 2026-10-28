package de.nave.perms.bungee;

public final class Dashboard {
    private Dashboard() {}

    public static final String HTML = """
<!DOCTYPE html>
<html lang="de">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>NavePerms Dashboard</title>
<link rel="stylesheet" href="/style.css">
</head>
<body>

<!-- LOGIN -->
<div id="login-screen" class="login-screen">
  <div class="login-card">
    <div class="login-logo">
      <div class="logo-icon">NP</div>
      <h1>NavePerms</h1>
      <p>Permission Management Dashboard</p>
    </div>
    <form id="login-form" onsubmit="doLogin(event)">
      <div class="input-group">
        <label for="login-user">Benutzername</label>
        <input type="text" id="login-user" placeholder="admin" autocomplete="username" required>
      </div>
      <div class="input-group">
        <label for="login-pass">Passwort</label>
        <input type="password" id="login-pass" placeholder="Passwort" autocomplete="current-password" required>
      </div>
      <button type="submit" class="btn btn-primary btn-full" id="login-btn">Anmelden</button>
      <p id="login-error" class="error-text" style="display:none"></p>
    </form>
  </div>
</div>

<!-- DASHBOARD -->
<div id="app" style="display:none">
  <nav class="sidebar">
    <div class="sidebar-header">
      <div class="logo-small">NP</div>
      <span>NavePerms</span>
    </div>
    <ul class="nav-list">
      <li class="nav-item active" data-page="dashboard" onclick="showPage('dashboard')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>
        Dashboard
      </li>
      <li class="nav-item" data-page="groups" onclick="showPage('groups')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/></svg>
        Gruppen
      </li>
      <li class="nav-item" data-page="players" onclick="showPage('players')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
        Spieler
      </li>
      <li class="nav-item" data-page="servers" onclick="showPage('servers')">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="2" y="2" width="20" height="8" rx="2"/><rect x="2" y="14" width="20" height="8" rx="2"/><line x1="6" y1="6" x2="6.01" y2="6"/><line x1="6" y1="18" x2="6.01" y2="18"/></svg>
        Server
      </li>
    </ul>
    <div class="sidebar-footer">
      <button class="btn btn-ghost btn-small" onclick="doLogout()">Abmelden</button>
    </div>
  </nav>

  <main class="content">
    <!-- DASHBOARD PAGE -->
    <div id="page-dashboard" class="page">
      <h2>Dashboard</h2>
      <div class="stats-row">
        <div class="stat-card"><div class="stat-value" id="stat-online">0</div><div class="stat-label">Spieler Online</div></div>
        <div class="stat-card"><div class="stat-value" id="stat-groups">0</div><div class="stat-label">Gruppen</div></div>
        <div class="stat-card"><div class="stat-value" id="stat-servers">0</div><div class="stat-label">Server</div></div>
        <div class="stat-card"><div class="stat-value" id="stat-cached">0</div><div class="stat-label">Gecachte Spieler</div></div>
      </div>
      <div class="card">
        <h3>Schnellzugriff</h3>
        <div class="quick-actions">
          <button class="btn btn-primary" onclick="showPage('groups')">Gruppen verwalten</button>
          <button class="btn btn-secondary" onclick="showPage('players')">Spieler verwalten</button>
          <button class="btn btn-ghost" onclick="syncAll()">Alle Server synchronisieren</button>
        </div>
      </div>
    </div>

    <!-- GROUPS PAGE -->
    <div id="page-groups" class="page" style="display:none">
      <div class="page-header">
        <h2>Gruppen</h2>
        <button class="btn btn-primary" onclick="openCreateGroup()">+ Neue Gruppe</button>
      </div>
      <div id="groups-list" class="groups-grid"></div>
    </div>

    <!-- PLAYERS PAGE -->
    <div id="page-players" class="page" style="display:none">
      <div class="page-header">
        <h2>Spieler</h2>
        <input type="text" id="player-search" class="search-input" placeholder="Spieler suchen..." oninput="filterPlayers()">
      </div>
      <div id="players-list" class="players-grid"></div>
    </div>

    <!-- SERVERS PAGE -->
    <div id="page-servers" class="page" style="display:none">
      <h2>Server</h2>
      <div id="servers-list"></div>
    </div>
  </main>
</div>

<!-- MODALS -->
<div id="modal-overlay" class="modal-overlay" style="display:none" onclick="closeModal(event)">
  <div class="modal" onclick="event.stopPropagation()">
    <div class="modal-header">
      <h3 id="modal-title"></h3>
      <button class="modal-close" onclick="closeModal()">&times;</button>
    </div>
    <div class="modal-body" id="modal-body"></div>
  </div>
</div>

<!-- TOAST -->
<div id="toast-container"></div>

<script src="/app.js"></script>
</body>
</html>
""";

    public static final String CSS = """
:root {
  --bg-dark: #0a0e17;
  --bg-card: #111827;
  --bg-input: #1a2234;
  --bg-hover: #1e293b;
  --bg-sidebar: #0f1623;
  --border: #1e293b;
  --border-light: #2d3a4f;
  --text: #e2e8f0;
  --text-dim: #94a3b8;
  --text-muted: #64748b;
  --primary: #6366f1;
  --primary-hover: #818cf8;
  --primary-bg: rgba(99,102,241,0.12);
  --success: #22c55e;
  --success-bg: rgba(34,197,94,0.12);
  --danger: #ef4444;
  --danger-bg: rgba(239,68,68,0.12);
  --warning: #f59e0b;
  --info: #3b82f6;
  --radius: 12px;
  --radius-sm: 8px;
  --shadow: 0 4px 24px rgba(0,0,0,0.4);
}
* { margin:0; padding:0; box-sizing:border-box; }
body { font-family:'Segoe UI',-apple-system,BlinkMacSystemFont,sans-serif; background:var(--bg-dark); color:var(--text); min-height:100vh; }

.login-screen { display:flex; align-items:center; justify-content:center; min-height:100vh; background:linear-gradient(135deg,#0a0e17 0%,#1a1040 50%,#0a0e17 100%); }
.login-card { background:var(--bg-card); border:1px solid var(--border); border-radius:20px; padding:48px 40px; width:100%; max-width:420px; box-shadow:var(--shadow); }
.login-logo { text-align:center; margin-bottom:36px; }
.logo-icon { width:64px; height:64px; background:linear-gradient(135deg,var(--primary),#a855f7); border-radius:16px; display:inline-flex; align-items:center; justify-content:center; font-size:24px; font-weight:800; color:#fff; margin-bottom:16px; }
.login-logo h1 { font-size:28px; font-weight:700; margin-bottom:4px; }
.login-logo p { color:var(--text-dim); font-size:14px; }
.input-group { margin-bottom:20px; }
.input-group label { display:block; font-size:13px; font-weight:500; color:var(--text-dim); margin-bottom:6px; }
.input-group input { width:100%; padding:12px 16px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:15px; transition:border-color .2s; }
.input-group input:focus { outline:none; border-color:var(--primary); }
.error-text { color:var(--danger); font-size:13px; text-align:center; margin-top:12px; }

.btn { padding:10px 20px; border:none; border-radius:var(--radius-sm); font-size:14px; font-weight:500; cursor:pointer; transition:all .2s; display:inline-flex; align-items:center; gap:6px; }
.btn-primary { background:var(--primary); color:#fff; }
.btn-primary:hover { background:var(--primary-hover); transform:translateY(-1px); }
.btn-secondary { background:var(--bg-input); color:var(--text); border:1px solid var(--border); }
.btn-secondary:hover { background:var(--bg-hover); border-color:var(--border-light); }
.btn-danger { background:var(--danger); color:#fff; }
.btn-danger:hover { background:#dc2626; }
.btn-ghost { background:transparent; color:var(--text-dim); border:1px solid var(--border); }
.btn-ghost:hover { color:var(--text); background:var(--bg-hover); }
.btn-small { padding:6px 12px; font-size:12px; }
.btn-full { width:100%; justify-content:center; padding:12px; font-size:15px; }

#app { display:flex; min-height:100vh; }
.sidebar { width:240px; background:var(--bg-sidebar); border-right:1px solid var(--border); display:flex; flex-direction:column; position:fixed; height:100vh; z-index:10; }
.sidebar-header { padding:20px; display:flex; align-items:center; gap:12px; font-size:18px; font-weight:700; border-bottom:1px solid var(--border); }
.logo-small { width:36px; height:36px; background:linear-gradient(135deg,var(--primary),#a855f7); border-radius:10px; display:flex; align-items:center; justify-content:center; font-size:14px; font-weight:800; color:#fff; flex-shrink:0; }
.nav-list { list-style:none; padding:12px; flex:1; }
.nav-item { padding:10px 14px; border-radius:var(--radius-sm); cursor:pointer; display:flex; align-items:center; gap:10px; color:var(--text-dim); font-size:14px; font-weight:500; transition:all .15s; margin-bottom:2px; }
.nav-item svg { width:18px; height:18px; flex-shrink:0; }
.nav-item:hover { background:var(--bg-hover); color:var(--text); }
.nav-item.active { background:var(--primary-bg); color:var(--primary-hover); }
.sidebar-footer { padding:16px; border-top:1px solid var(--border); }
.content { flex:1; margin-left:240px; padding:32px; max-width:1200px; }

.stats-row { display:grid; grid-template-columns:repeat(4,1fr); gap:16px; margin-bottom:24px; }
.stat-card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius); padding:24px; text-align:center; }
.stat-value { font-size:36px; font-weight:700; background:linear-gradient(135deg,var(--primary-hover),#a855f7); -webkit-background-clip:text; -webkit-text-fill-color:transparent; background-clip:text; }
.stat-label { font-size:13px; color:var(--text-dim); margin-top:4px; }

.card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius); padding:24px; margin-bottom:16px; }
.card h3 { font-size:16px; margin-bottom:16px; }
.quick-actions { display:flex; gap:12px; flex-wrap:wrap; }
.page-header { display:flex; justify-content:space-between; align-items:center; margin-bottom:24px; }
.page-header h2 { font-size:24px; }
.search-input { padding:10px 16px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:14px; width:300px; }
.search-input:focus { outline:none; border-color:var(--primary); }

.groups-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(320px,1fr)); gap:16px; }
.group-card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius); padding:20px; transition:all .2s; cursor:pointer; }
.group-card:hover { border-color:var(--primary); transform:translateY(-2px); box-shadow:0 8px 32px rgba(99,102,241,0.1); }
.group-card-header { display:flex; align-items:center; justify-content:space-between; margin-bottom:12px; }
.group-name { font-size:18px; font-weight:600; display:flex; align-items:center; gap:8px; }
.group-info { display:grid; grid-template-columns:1fr 1fr; gap:8px; font-size:13px; color:var(--text-dim); }
.group-info-item { display:flex; align-items:center; gap:6px; }
.group-info-item span { color:var(--text); font-weight:500; }
.color-dot { width:12px; height:12px; border-radius:50%; border:2px solid var(--border); flex-shrink:0; display:inline-block; }
.default-tag { font-size:11px; padding:2px 8px; border-radius:4px; background:var(--success-bg); color:var(--success); }

.players-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(300px,1fr)); gap:16px; }
.player-card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius); padding:16px; display:flex; align-items:center; gap:14px; cursor:pointer; transition:all .2s; }
.player-card:hover { border-color:var(--primary); transform:translateY(-1px); }
.player-avatar { width:44px; height:44px; border-radius:10px; background:var(--bg-input); overflow:hidden; flex-shrink:0; }
.player-avatar img { width:100%; height:100%; }
.player-info { flex:1; min-width:0; }
.player-name { font-weight:600; font-size:15px; }
.player-group { font-size:12px; color:var(--text-dim); margin-top:2px; }
.player-status { width:8px; height:8px; border-radius:50%; flex-shrink:0; }
.player-status.online { background:var(--success); box-shadow:0 0 8px var(--success); }
.player-status.offline { background:var(--text-muted); }

.server-card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius); padding:20px; margin-bottom:12px; display:flex; justify-content:space-between; align-items:center; }
.server-name { font-weight:600; font-size:16px; }
.server-detail { font-size:13px; color:var(--text-dim); margin-top:4px; }
.server-players { font-size:24px; font-weight:700; color:var(--primary-hover); }

.modal-overlay { position:fixed; inset:0; background:rgba(0,0,0,0.6); backdrop-filter:blur(4px); display:flex; align-items:center; justify-content:center; z-index:100; }
.modal { background:var(--bg-card); border:1px solid var(--border); border-radius:16px; width:100%; max-width:560px; max-height:85vh; overflow-y:auto; box-shadow:0 24px 64px rgba(0,0,0,0.5); }
.modal-header { display:flex; justify-content:space-between; align-items:center; padding:20px 24px; border-bottom:1px solid var(--border); position:sticky; top:0; background:var(--bg-card); border-radius:16px 16px 0 0; z-index:1; }
.modal-header h3 { font-size:18px; }
.modal-close { background:none; border:none; color:var(--text-dim); font-size:24px; cursor:pointer; width:32px; height:32px; display:flex; align-items:center; justify-content:center; border-radius:8px; }
.modal-close:hover { background:var(--bg-hover); color:var(--text); }
.modal-body { padding:24px; }
.form-group { margin-bottom:20px; }
.form-group label { display:block; font-size:13px; font-weight:500; color:var(--text-dim); margin-bottom:6px; }
.form-group input, .form-group select { width:100%; padding:10px 14px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:14px; }
.form-group input:focus, .form-group select:focus { outline:none; border-color:var(--primary); }
.form-row { display:grid; grid-template-columns:1fr 1fr; gap:16px; }
.form-hint { font-size:12px; color:var(--text-muted); margin-top:4px; }
.form-actions { display:flex; gap:12px; justify-content:flex-end; margin-top:24px; padding-top:16px; border-top:1px solid var(--border); }
.perm-list { margin-top:8px; }
.perm-item { display:flex; align-items:center; justify-content:space-between; padding:8px 12px; background:var(--bg-input); border-radius:var(--radius-sm); margin-bottom:6px; font-size:13px; font-family:monospace,monospace; }
.perm-item button { background:none; border:none; color:var(--danger); cursor:pointer; font-size:16px; padding:2px 6px; border-radius:4px; }
.perm-item button:hover { background:var(--danger-bg); }
.perm-add { display:flex; gap:8px; margin-top:8px; }
.perm-add input { flex:1; padding:8px 12px; background:var(--bg-input); border:1px solid var(--border); border-radius:var(--radius-sm); color:var(--text); font-size:13px; }
.perm-add input:focus { outline:none; border-color:var(--primary); }
.inherit-toggle { display:flex; align-items:center; justify-content:space-between; padding:10px 14px; background:var(--bg-input); border-radius:var(--radius-sm); margin-bottom:6px; cursor:pointer; transition:all .15s; border-left:3px solid transparent; }
.inherit-toggle:hover { background:var(--bg-hover); }
.inherit-toggle.active { border-left-color:var(--success); }
.toggle-dot { width:20px; height:20px; border-radius:50%; border:2px solid var(--border); transition:all .15s; }
.inherit-toggle.active .toggle-dot { background:var(--success); border-color:var(--success); }
.section-title { font-size:14px; font-weight:600; color:var(--text-dim); margin:20px 0 10px; text-transform:uppercase; letter-spacing:0.5px; }
.checkbox-label { display:flex; align-items:center; gap:8px; cursor:pointer; font-size:14px; }
.checkbox-label input[type=checkbox] { width:18px; height:18px; accent-color:var(--primary); }
.color-preview { display:inline-block; padding:2px 12px; border-radius:4px; background:var(--bg-input); margin-left:8px; font-weight:600; }

#toast-container { position:fixed; bottom:24px; right:24px; z-index:200; display:flex; flex-direction:column; gap:8px; }
.toast { padding:14px 20px; border-radius:var(--radius-sm); font-size:14px; font-weight:500; animation:slideIn .3s ease; min-width:280px; display:flex; align-items:center; gap:10px; box-shadow:var(--shadow); }
.toast.success { background:#065f46; color:#6ee7b7; border:1px solid #059669; }
.toast.error { background:#7f1d1d; color:#fca5a5; border:1px solid #b91c1c; }
.toast.info { background:#1e3a5f; color:#93c5fd; border:1px solid #2563eb; }
@keyframes slideIn { from { transform:translateX(100%); opacity:0; } to { transform:translateX(0); opacity:1; } }

@media (max-width: 900px) {
  .sidebar { width:60px; }
  .sidebar-header span, .sidebar-footer { display:none; }
  .sidebar-header { justify-content:center; padding:16px 8px; }
  .nav-item { justify-content:center; padding:12px; font-size:0; }
  .nav-item svg { width:20px; height:20px; }
  .content { margin-left:60px; padding:20px; }
  .stats-row { grid-template-columns:repeat(2,1fr); }
  .form-row { grid-template-columns:1fr; }
}
""";

    public static final String JS = """
let allGroups=[], allPlayers=[], allServers=[];

async function checkAuth() {
  try {
    const r = await fetch('/api/auth-check');
    if (r.ok) { showApp(); loadAll(); }
  } catch(e) {}
}

async function doLogin(e) {
  e.preventDefault();
  const btn = document.getElementById('login-btn');
  btn.disabled = true; btn.textContent = 'Wird angemeldet...';
  try {
    const r = await fetch('/login', {
      method:'POST', headers:{'Content-Type':'application/json'},
      body:JSON.stringify({
        username:document.getElementById('login-user').value,
        password:document.getElementById('login-pass').value
      })
    });
    if (r.ok) { showApp(); loadAll(); }
    else {
      const d = await r.json();
      document.getElementById('login-error').textContent = d.error || 'Anmeldung fehlgeschlagen';
      document.getElementById('login-error').style.display = 'block';
    }
  } catch(err) {
    document.getElementById('login-error').textContent = 'Verbindung fehlgeschlagen';
    document.getElementById('login-error').style.display = 'block';
  }
  btn.disabled = false; btn.textContent = 'Anmelden';
}

async function doLogout() {
  await fetch('/logout',{method:'POST'});
  document.getElementById('app').style.display='none';
  document.getElementById('login-screen').style.display='flex';
  document.getElementById('login-pass').value='';
}

function showApp() {
  document.getElementById('login-screen').style.display='none';
  document.getElementById('app').style.display='flex';
}

async function api(path, method, body) {
  const opts = { method: method||'GET', headers:{'Content-Type':'application/json'} };
  if (body) opts.body = JSON.stringify(body);
  const r = await fetch('/api/'+path, opts);
  if (r.status === 401) { doLogout(); throw new Error('Session abgelaufen'); }
  return r.json();
}

async function loadAll() {
  try {
    const [info, groups, players, servers] = await Promise.all([
      api('info'), api('groups'), api('players'), api('servers')
    ]);
    document.getElementById('stat-online').textContent = info.online;
    document.getElementById('stat-groups').textContent = info.groups;
    document.getElementById('stat-servers').textContent = info.servers;
    document.getElementById('stat-cached').textContent = info.players;
    allGroups = groups || [];
    allPlayers = players || [];
    allServers = servers || [];
    renderGroups();
    renderPlayers();
    renderServers();
  } catch(e) { console.error(e); }
}

function showPage(page) {
  document.querySelectorAll('.page').forEach(function(p){p.style.display='none';});
  document.getElementById('page-'+page).style.display='block';
  document.querySelectorAll('.nav-item').forEach(function(n){n.classList.toggle('active', n.dataset.page===page);});
}

function mcColor(code) {
  if (!code) return '#aaa';
  var map = {'&0':'#000','&1':'#0000aa','&2':'#00aa00','&3':'#00aaaa','&4':'#aa0000','&5':'#aa00aa',
    '&6':'#ffaa00','&7':'#aaaaaa','&8':'#555555','&9':'#5555ff','&a':'#55ff55','&b':'#55ffff',
    '&c':'#ff5555','&d':'#ff55ff','&e':'#ffff55','&f':'#ffffff'};
  if (code.startsWith('&#') && code.length >= 8) return '#' + code.substring(2,8);
  var key = code.substring(0,2);
  return map[key] || '#aaa';
}

function esc(s) {
  if (!s) return '';
  return s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
}

function renderGroups() {
  var el = document.getElementById('groups-list');
  if (!allGroups.length) { el.innerHTML='<div class="card"><p style="color:var(--text-dim)">Keine Gruppen. Warte auf Sync von Spigot-Servern...</p></div>'; return; }
  var html = '';
  for (var i=0; i<allGroups.length; i++) {
    var g = allGroups[i];
    var color = mcColor(g.color || '&7');
    var perms = g.permissions ? g.permissions.length : 0;
    var inherit = g.inherit ? g.inherit.length : 0;
    html += '<div class="group-card" onclick="openGroupEdit(\\'' + esc(g.name) + '\\')">' +
      '<div class="group-card-header">' +
        '<div class="group-name"><div class="color-dot" style="background:'+color+'"></div>'+esc(g.name)+'</div>' +
        (g['default'] ? '<span class="default-tag">Default</span>' : '') +
      '</div>' +
      '<div class="group-info">' +
        '<div class="group-info-item">Prefix: <span>'+esc(g.prefix||'-')+'</span></div>' +
        '<div class="group-info-item">Weight: <span>'+(g.weight||0)+'</span></div>' +
        '<div class="group-info-item">Perms: <span>'+perms+'</span></div>' +
        '<div class="group-info-item">Erbt: <span>'+inherit+'</span></div>' +
      '</div></div>';
  }
  el.innerHTML = html;
}

function openCreateGroup() {
  openModal('Neue Gruppe erstellen',
    '<div class="form-group"><label>Name</label><input id="new-group-name" placeholder="z.B. supporter"></div>' +
    '<div class="form-row"><div class="form-group"><label>Prefix</label><input id="new-group-prefix" placeholder="&a[VIP] "></div>' +
    '<div class="form-group"><label>Farbe</label><input id="new-group-color" value="&7" placeholder="&a"></div></div>' +
    '<div class="form-row"><div class="form-group"><label>Weight</label><input id="new-group-weight" type="number" value="0"></div>' +
    '<div class="form-group"><label>Default</label><select id="new-group-default"><option value="false">Nein</option><option value="true">Ja</option></select></div></div>' +
    '<div class="form-actions"><button class="btn btn-ghost" onclick="closeModal()">Abbrechen</button>' +
    '<button class="btn btn-primary" onclick="createGroup()">Erstellen</button></div>'
  );
}

async function createGroup() {
  var name = document.getElementById('new-group-name').value.trim().toLowerCase();
  if (!name) { toast('Name eingeben!','error'); return; }
  await api('groups','POST',{
    name: name,
    prefix: document.getElementById('new-group-prefix').value,
    color: document.getElementById('new-group-color').value,
    weight: parseInt(document.getElementById('new-group-weight').value)||0,
    'default': document.getElementById('new-group-default').value==='true'
  });
  toast('Gruppe "'+name+'" erstellt!','success');
  closeModal(); setTimeout(loadAll, 500);
}

function openGroupEdit(name) {
  var g = null;
  for (var i=0; i<allGroups.length; i++) { if (allGroups[i].name===name) { g=allGroups[i]; break; } }
  if (!g) return;
  var perms = g.permissions || [];
  var inherit = g.inherit || [];
  var color = mcColor(g.color || '&7');

  var html = '<div class="form-row">' +
    '<div class="form-group"><label>Prefix</label><input id="edit-prefix" value="'+esc(g.prefix||'')+'">' +
    '<div class="form-hint">z.B. &amp;c[Admin]&nbsp;</div></div>' +
    '<div class="form-group"><label>Suffix</label><input id="edit-suffix" value="'+esc(g.suffix||'')+'"></div></div>' +

    '<div class="form-row">' +
    '<div class="form-group"><label>Farbe</label><input id="edit-color" value="'+esc(g.color||'&7')+'" oninput="updateColorPreview()">' +
    '<div class="form-hint">Vorschau: <span id="color-preview" class="color-preview" style="color:'+color+'">'+esc(name)+'</span></div></div>' +
    '<div class="form-group"><label>Weight (Prioritaet)</label><input id="edit-weight" type="number" value="'+(g.weight||0)+'">' +
    '<div class="form-hint">Hoeher = wichtiger</div></div></div>' +

    '<div class="form-group"><label class="checkbox-label"><input type="checkbox" id="edit-default"'+(g['default']?' checked':'')+'> Standard-Gruppe (jeder neue Spieler)</label></div>' +

    '<div class="section-title">Permissions ('+perms.length+')</div><div class="perm-list" id="edit-perms">';
  for (var j=0; j<perms.length; j++) {
    html += '<div class="perm-item"><span>'+esc(perms[j])+'</span><button onclick="removeGroupPerm(\\''+esc(name)+'\\',\\''+esc(perms[j])+'\\')">x</button></div>';
  }
  html += '</div><div class="perm-add"><input id="new-perm" placeholder="z.B. nave.fly oder *"><button class="btn btn-small btn-primary" onclick="addGroupPerm(\\''+esc(name)+'\\')">+</button></div>';

  html += '<div class="section-title">Vererbung</div><div id="edit-inherit">';
  for (var k=0; k<allGroups.length; k++) {
    var og = allGroups[k];
    if (og.name === name) continue;
    var active = inherit.indexOf(og.name) >= 0;
    html += '<div class="inherit-toggle'+(active?' active':'')+'" onclick="toggleInherit(\\''+esc(name)+'\\',\\''+esc(og.name)+'\\','+(active?'false':'true')+')">' +
      '<span>'+esc(og.name)+' <span style="color:var(--text-muted)">(W:'+og.weight+')</span></span><div class="toggle-dot"></div></div>';
  }
  html += '</div>';

  html += '<div class="form-actions">' +
    '<button class="btn btn-danger btn-small" onclick="deleteGroup(\\''+esc(name)+'\\')">Gruppe loeschen</button>' +
    '<div style="flex:1"></div>' +
    '<button class="btn btn-ghost" onclick="closeModal()">Abbrechen</button>' +
    '<button class="btn btn-primary" onclick="saveGroup(\\''+esc(name)+'\\')">Speichern</button></div>';

  openModal('Gruppe: ' + name, html);
}

function updateColorPreview() {
  var v = document.getElementById('edit-color').value;
  var el = document.getElementById('color-preview');
  if (el) el.style.color = mcColor(v);
}

async function saveGroup(name) {
  await api('groups/'+encodeURIComponent(name), 'PUT', {
    prefix: document.getElementById('edit-prefix').value,
    suffix: document.getElementById('edit-suffix').value,
    color: document.getElementById('edit-color').value,
    weight: parseInt(document.getElementById('edit-weight').value)||0,
    'default': document.getElementById('edit-default').checked
  });
  toast('Gruppe gespeichert!','success');
  closeModal(); setTimeout(loadAll, 500);
}

async function deleteGroup(name) {
  if (!confirm('Gruppe "'+name+'" wirklich loeschen?')) return;
  await api('groups/'+encodeURIComponent(name), 'DELETE');
  toast('Gruppe geloescht!','success');
  closeModal(); setTimeout(loadAll, 500);
}

async function addGroupPerm(name) {
  var input = document.getElementById('new-perm');
  var perm = input.value.trim();
  if (!perm) return;
  await api('groups/'+encodeURIComponent(name)+'/permissions','POST',{permission:perm});
  input.value='';
  toast('Permission hinzugefuegt!','success');
  setTimeout(function(){ loadAll().then(function(){ openGroupEdit(name); }); }, 500);
}

async function removeGroupPerm(name, perm) {
  await api('groups/'+encodeURIComponent(name)+'/permissions/'+encodeURIComponent(perm),'DELETE');
  toast('Permission entfernt!','success');
  setTimeout(function(){ loadAll().then(function(){ openGroupEdit(name); }); }, 500);
}

async function toggleInherit(name, other, add) {
  if (add) await api('groups/'+encodeURIComponent(name)+'/inherit/'+encodeURIComponent(other),'POST');
  else await api('groups/'+encodeURIComponent(name)+'/inherit/'+encodeURIComponent(other),'DELETE');
  toast(add ? 'Vererbung hinzugefuegt!' : 'Vererbung entfernt!','success');
  setTimeout(function(){ loadAll().then(function(){ openGroupEdit(name); }); }, 500);
}

function renderPlayers() {
  var el = document.getElementById('players-list');
  var q = '';
  var searchEl = document.getElementById('player-search');
  if (searchEl) q = searchEl.value.toLowerCase();
  var list = allPlayers;
  if (q) {
    list = [];
    for (var i=0; i<allPlayers.length; i++) {
      if ((allPlayers[i].name||'').toLowerCase().indexOf(q) >= 0) list.push(allPlayers[i]);
    }
  }
  if (!list.length) { el.innerHTML='<div class="card"><p style="color:var(--text-dim)">'+(q?'Keine Treffer.':'Keine Spieler im Cache.')+'</p></div>'; return; }
  var html = '';
  for (var i=0; i<list.length; i++) {
    var p = list[i];
    var online = p.online === true;
    var groups = p.groups || [];
    var primary = groups.length ? groups[0] : 'default';
    var gObj = null;
    for (var j=0; j<allGroups.length; j++) { if (allGroups[j].name===primary) { gObj=allGroups[j]; break; } }
    var color = gObj ? mcColor(gObj.color) : '#aaa';
    var prefix = gObj ? (gObj.prefix||'') : '';
    html += '<div class="player-card" onclick="openPlayerEdit(\\''+esc(p.uuid)+'\\')">' +
      '<div class="player-avatar"><img src="https://mc-heads.net/avatar/'+esc(p.uuid)+'/44" alt="" onerror="this.style.display=\\'none\\'"></div>' +
      '<div class="player-info"><div class="player-name">'+esc(p.name)+'</div>' +
      '<div class="player-group" style="color:'+color+'">'+esc(prefix+primary)+'</div></div>' +
      '<div class="player-status '+(online?'online':'offline')+'"></div></div>';
  }
  el.innerHTML = html;
}

function filterPlayers() { renderPlayers(); }

function openPlayerEdit(uuid) {
  var p = null;
  for (var i=0; i<allPlayers.length; i++) { if (allPlayers[i].uuid===uuid) { p=allPlayers[i]; break; } }
  if (!p) return;
  var groups = p.groups || [];
  var perms = p.extraPermissions || [];

  var html = '<div style="display:flex;align-items:center;gap:14px;margin-bottom:20px">' +
    '<img src="https://mc-heads.net/avatar/'+esc(uuid)+'/48" style="border-radius:10px" onerror="this.style.display=\\'none\\'">' +
    '<div><div style="font-size:18px;font-weight:600">'+esc(p.name)+'</div>' +
    '<div style="font-size:12px;color:var(--text-muted)">'+esc(uuid)+'</div>' +
    '<div style="margin-top:4px"><span class="player-status '+(p.online?'online':'offline')+'" style="display:inline-block;vertical-align:middle;margin-right:4px"></span>' +
    '<span style="font-size:12px;color:var(--text-dim)">'+(p.online?'Online'+(p.server?' auf '+esc(p.server):''):'Offline')+'</span></div></div></div>';

  html += '<div class="section-title">Gruppen</div><div id="player-groups">';
  for (var j=0; j<allGroups.length; j++) {
    var g = allGroups[j];
    var has = groups.indexOf(g.name) >= 0;
    html += '<div class="inherit-toggle'+(has?' active':'')+'" onclick="togglePlayerGroup(\\''+esc(uuid)+'\\',\\''+esc(g.name)+'\\','+(has?'false':'true')+')">' +
      '<span><span class="color-dot" style="background:'+mcColor(g.color)+';vertical-align:middle;margin-right:6px"></span>'+esc(g.name)+' <span style="color:var(--text-muted)">(W:'+g.weight+')</span></span>' +
      '<div class="toggle-dot"></div></div>';
  }
  html += '</div>';

  html += '<div class="section-title">Extra-Permissions ('+perms.length+')</div><div class="perm-list" id="player-perms">';
  for (var k=0; k<perms.length; k++) {
    html += '<div class="perm-item"><span>'+esc(perms[k])+'</span><button onclick="removePlayerPerm(\\''+esc(uuid)+'\\',\\''+esc(perms[k])+'\\')">x</button></div>';
  }
  html += '</div><div class="perm-add"><input id="new-player-perm" placeholder="z.B. nave.fly"><button class="btn btn-small btn-primary" onclick="addPlayerPerm(\\''+esc(uuid)+'\\')">+</button></div>';

  html += '<div class="form-actions"><button class="btn btn-ghost" onclick="closeModal()">Schliessen</button></div>';
  openModal('Spieler: ' + p.name, html);
}

async function togglePlayerGroup(uuid, group, add) {
  if (add) await api('players/'+uuid+'/groups/'+encodeURIComponent(group),'POST');
  else await api('players/'+uuid+'/groups/'+encodeURIComponent(group),'DELETE');
  toast(add ? 'Gruppe hinzugefuegt!' : 'Gruppe entfernt!','success');
  setTimeout(function(){ loadAll().then(function(){ openPlayerEdit(uuid); }); }, 500);
}

async function addPlayerPerm(uuid) {
  var input = document.getElementById('new-player-perm');
  var perm = input.value.trim();
  if (!perm) return;
  await api('players/'+uuid+'/permissions','POST',{permission:perm});
  input.value='';
  toast('Permission hinzugefuegt!','success');
  setTimeout(function(){ loadAll().then(function(){ openPlayerEdit(uuid); }); }, 500);
}

async function removePlayerPerm(uuid, perm) {
  await api('players/'+uuid+'/permissions/'+encodeURIComponent(perm),'DELETE');
  toast('Permission entfernt!','success');
  setTimeout(function(){ loadAll().then(function(){ openPlayerEdit(uuid); }); }, 500);
}

function renderServers() {
  var el = document.getElementById('servers-list');
  if (!allServers.length) { el.innerHTML='<div class="card"><p style="color:var(--text-dim)">Keine Server gefunden.</p></div>'; return; }
  var html = '';
  for (var i=0; i<allServers.length; i++) {
    var s = allServers[i];
    html += '<div class="server-card"><div><div class="server-name">'+esc(s.name)+'</div>' +
      '<div class="server-detail">'+esc(s.address)+'</div></div>' +
      '<div class="server-players">'+s.players+'</div></div>';
  }
  el.innerHTML = html;
}

async function syncAll() {
  await api('sync','POST');
  toast('Synchronisierung gestartet!','info');
  setTimeout(loadAll, 1000);
}

function openModal(title, body) {
  document.getElementById('modal-title').textContent = title;
  document.getElementById('modal-body').innerHTML = body;
  document.getElementById('modal-overlay').style.display = 'flex';
}

function closeModal(e) {
  if (e && e.target !== e.currentTarget) return;
  document.getElementById('modal-overlay').style.display = 'none';
}

function toast(msg, type) {
  var el = document.createElement('div');
  el.className = 'toast ' + (type||'info');
  el.textContent = msg;
  document.getElementById('toast-container').appendChild(el);
  setTimeout(function(){ el.remove(); }, 4000);
}

document.addEventListener('keydown', function(e) {
  if (e.key === 'Escape') closeModal();
});

checkAuth();
setInterval(loadAll, 10000);
""";
}
