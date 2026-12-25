/* ============================================================
   融智云考题库导出 · 本地题库  —  单页应用逻辑（原生 JS，无外部依赖）
   ============================================================ */
(function () {
  'use strict';

  let DATA = { questions: [], practices: [], meta: {} };
  let ALL = [];
  let QMAP = new Map();
  let PRACTICES = [];
  let PMAP = new Map();
  let TYPE_ORDER = [];
  let LESSONS = [];
  let TITLE = '融智云考 · 在线刷题';
  let dataSig = '';
  let statusRev = '';
  let LAN_URLS = [];
  let LAN_ENABLED = true;
  let pendingRefresh = false;
  let pendingToastShown = false;
  const PREFERRED_TYPES = ['单选题', '多选题', '判断题', '填空题', '名词解释', '简答及计算题', '综合题', '论述题', '计算题'];
  const TYPE_BADGE = { '单选题': 'blue', '多选题': 'purple', '判断题': 'green', '填空题': 'amber', '名词解释': 'amber', '简答及计算题': 'amber', '综合题': 'purple' };
  const STORAGE_KEY = 'cctr_web_v1';

  function computeTypeOrder(practices, questions) {
    const present = new Set();
    practices.forEach(p => (p.types || []).forEach(t => present.add(t)));
    questions.forEach(q => { if (q.type) present.add(q.type); });
    const ordered = PREFERRED_TYPES.filter(t => present.has(t));
    [...present].forEach(t => { if (!ordered.includes(t)) ordered.push(t); });
    return ordered.filter(t => questions.some(q => q.type === t));
  }

  function applyData(data) {
    DATA = (data && typeof data === 'object') ? data : { questions: [], practices: [], meta: {} };
    ALL = Array.isArray(DATA.questions) ? DATA.questions : [];
    QMAP = new Map(ALL.map(q => [String(q.id), q]));
    PRACTICES = (Array.isArray(DATA.practices) ? DATA.practices : []).slice().sort((a, b) => Number(a.id) - Number(b.id));
    PMAP = new Map(PRACTICES.map(p => [String(p.id), p]));
    TYPE_ORDER = computeTypeOrder(PRACTICES, ALL);
    LESSONS = [...new Set(PRACTICES.map(p => p.lesson).filter(Boolean))];
    TITLE = LESSONS.length === 1 ? `${LESSONS[0]} · 在线刷题` : (LESSONS.length > 1 ? '融智云考 · 多课程刷题' : '本地题库 · 在线刷题');
    if (db.session && db.session.qids.some(id => !QMAP.has(String(id)))) { db.session = null; }
    if (db.last && !PMAP.has(String(db.last.pid))) db.last = null;
    if (db.records) Object.keys(db.records).forEach(id => { if (!QMAP.has(String(id))) delete db.records[id]; });
    if (db.picks) Object.keys(db.picks).forEach(id => { if (!PMAP.has(String(id))) delete db.picks[id]; });
    if (db.favorites) db.favorites = db.favorites.filter(id => QMAP.has(String(id)));
    document.title = `融智云考题库导出 · ${LESSONS.join(' / ') || '本地题库'}`;
  }

  const isMulti = q => !!(q && q.options && q.options.length && (q.correct || []).length > 1);

  const app = document.getElementById('app');
  const toastEl = document.getElementById('toast');

  /* ---------------- 工具 ---------------- */
  const esc = s => String(s == null ? '' : s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  const pad2 = n => String(n).padStart(2, '0');
  function fmtDur(ms) {
    const s = Math.max(0, Math.floor(ms / 1000));
    const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), sec = s % 60;
    return h > 0 ? `${h}:${pad2(m)}:${pad2(sec)}` : `${pad2(m)}:${pad2(sec)}`;
  }
  function fmtDate(ts) {
    const d = new Date(ts || Date.now());
    return `${d.getMonth() + 1}月${d.getDate()}日 ${pad2(d.getHours())}:${pad2(d.getMinutes())}`;
  }
  function shuffle(arr) {
    const a = arr.slice();
    for (let i = a.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [a[i], a[j]] = [a[j], a[i]];
    }
    return a;
  }
  function plainText(html) {
    const div = document.createElement('div');
    div.innerHTML = html || '';
    return (div.textContent || '').replace(/\s+/g, ' ').trim();
  }
  let toastTimer = null;
  function toast(msg, ms) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), ms || 1800);
  }

  /* ---------------- 图标 ---------------- */
  const svg = (inner, extra) => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" ${extra || ''}>${inner}</svg>`;
  const ICON = {
    logo: svg('<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/><path d="M9 7h7M9 11h5"/>', 'stroke-width="1.9"'),
    home: svg('<path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/><path d="M9.5 21v-6h5v6"/>'),
    wrongbook: svg('<path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H20"/><path d="M6.5 2H20v20H6.5A2.5 2.5 0 0 1 4 19.5v-15A2.5 2.5 0 0 1 6.5 2z"/><path d="m9.5 8 5 5M14.5 8l-5 5"/>'),
    star: svg('<path d="m12 2.8 2.9 5.9 6.5.9-4.7 4.6 1.1 6.5L12 17.6l-5.8 3.1 1.1-6.5L2.6 9.6l6.5-.9z"/>'),
    book: svg('<path d="M2 4.5A2.5 2.5 0 0 1 4.5 2H19a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4.5A2.5 2.5 0 0 1 2 17.5z"/><path d="M2 17.5A2.5 2.5 0 0 1 4.5 15H20"/><path d="M7 7h8M7 11h5"/>'),
    clock: svg('<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3.2 2"/>'),
    arrowLeft: svg('<path d="M19 12H5"/><path d="m12 19-7-7 7-7"/>'),
    arrowRight: svg('<path d="M5 12h14"/><path d="m12 5 7 7-7 7"/>'),
    chevronLeft: svg('<path d="m15 18-6-6 6-6"/>'),
    chevronRight: svg('<path d="m9 18 6-6-6-6"/>'),
    check: svg('<path d="M20 6 9 17l-5-5"/>', 'stroke-width="2.6"'),
    x: svg('<path d="M18 6 6 18M6 6l12 12"/>', 'stroke-width="2.6"'),
    checkCircle: svg('<circle cx="12" cy="12" r="9"/><path d="m8.5 12.2 2.4 2.4 4.6-4.8"/>'),
    xCircle: svg('<circle cx="12" cy="12" r="9"/><path d="m15 9-6 6M9 9l6 6"/>'),
    refresh: svg('<path d="M21 12a9 9 0 1 1-2.64-6.36"/><path d="M21 3v6h-6"/>'),
    flag: svg('<path d="M5 21V4"/><path d="M5 4h12l-2.5 4L17 12H5"/>'),
    eye: svg('<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>'),
    grid: svg('<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>'),
    play: svg('<path d="M7 4.5v15l12-7.5z" fill="currentColor" stroke="none"/>'),
    shuffle: svg('<path d="M16 3h5v5"/><path d="M4 20 21 3"/><path d="M21 16v5h-5"/><path d="m15 15 6 6M4 4l5 5"/>'),
    trash: svg('<path d="M3 6h18"/><path d="M8 6V4h8v2"/><path d="M19 6l-1 14H6L5 6"/><path d="M10 11v6M14 11v6"/>'),
    info: svg('<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 7.5v.5"/>'),
    target: svg('<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r="1.2" fill="currentColor"/>'),
    square: svg('<rect x="4" y="4" width="16" height="16" rx="3"/>'),
    trending: svg('<path d="m3 17 6-6 4 4 8-8"/><path d="M15 7h6v6"/>'),
    sparkle: svg('<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z"/><path d="M19 15l.9 2.1L22 18l-2.1.9L19 21l-.9-2.1L16 18l2.1-.9z"/>'),
    menu: svg('<path d="M4 6h16M4 12h16M4 18h16"/>'),
    upload: svg('<path d="M12 16V4"/><path d="m7 9 5-5 5 5"/><path d="M4 20h16"/>'),
    pdf: svg('<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M8 13h8M8 17h6"/>'),
    phone: svg('<rect x="7" y="2.5" width="10" height="19" rx="2.4"/><path d="M11 18.3h2"/>'),
    copy: svg('<rect x="9" y="9" width="11" height="11" rx="2"/><path d="M5 15V6a2 2 0 0 1 2-2h9"/>'),
  };

  /* ---------------- 本地存储 ---------------- */
  function defaultDB() {
    return { records: {}, drafts: {}, favorites: [], session: null, last: null, picks: {} };
  }
  function loadDB() {
    const d = defaultDB();
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return d;
      const saved = JSON.parse(raw);
      return Object.assign(d, saved, {
        records: saved.records || {}, drafts: saved.drafts || {},
        favorites: Array.isArray(saved.favorites) ? saved.favorites : [],
        session: saved.session && Array.isArray(saved.session.qids) ? saved.session : null,
        picks: saved.picks || {},
      });
    } catch (e) { return d; }
  }
  let db = loadDB();
  let saveTimer = null;
  function save() {
    clearTimeout(saveTimer);
    try { localStorage.setItem(STORAGE_KEY, JSON.stringify(db)); } catch (e) { /* 忽略配额/隐私模式错误 */ }
  }
  function saveSoon() {
    clearTimeout(saveTimer);
    saveTimer = setTimeout(save, 250);
  }

  /* ---------------- 运行期界面状态 ---------------- */
  const ui = { view: 'home', modal: null, sheetOpen: false, multiSel: {}, import: null };
  let keepScroll = null;
  let clockTimer = null;

  /* ---------------- 数据计算 ---------------- */
  const recOf = qid => db.records[String(qid)] || null;
  const statusOf = qid => { const r = recOf(qid); return r ? r.status : null; };
  const isFav = qid => db.favorites.includes(String(qid));

  function filterQs(pid, cid, type) {
    return ALL.filter(q => String(q.practiceId) === String(pid)
      && (cid === 'all' || String(q.chapterId) === String(cid))
      && (type === 'all' || q.type === type));
  }
  function wrongIds() {
    return ALL.filter(q => statusOf(q.id) === 'wrong')
      .sort((a, b) => (recOf(b.id).updatedAt || 0) - (recOf(a.id).updatedAt || 0)).map(q => q.id);
  }
  function favIds() { return db.favorites.filter(id => QMAP.has(String(id))); }

  function globalStats() {
    const total = ALL.length;
    const done = ALL.filter(q => statusOf(q.id)).length;
    let c = 0, w = 0;
    ALL.forEach(q => {
      if (!q.options || !q.options.length) return;
      const st = statusOf(q.id);
      if (st === 'correct') c++; else if (st === 'wrong') w++;
    });
    const rate = (c + w) ? Math.round(c / (c + w) * 100) : 0;
    return { total, done, c, w, rate, wrong: wrongIds().length, fav: favIds().length };
  }

  /* ---------------- 会话 ---------------- */
  function persistAndRender() { save(); render(); }

  function startSession(qids, opts) {
    qids = (qids || []).map(String);
    if (!qids.length) { toast('没有可练习的题目'); return; }
    let list = qids;
    if (opts.shuffle) list = shuffle(qids);
    db.session = {
      qids: list, index: Math.max(0, Math.min(opts.index || 0, list.length - 1)),
      title: opts.title || '练习', sub: opts.sub || '', mode: opts.mode || 'seq',
      source: opts.source || null, revealed: {}, results: {},
      startedAt: Date.now(),
    };
    if (opts.source) db.last = opts.source;
    ui.view = 'quiz'; ui.modal = null; ui.sheetOpen = false;
    keepScroll = null;
    persistAndRender();
  }

  function startPractice(pid, shuffled) {
    const p = PMAP.get(String(pid)); if (!p) return;
    const pick = db.picks[pid] || { cid: 'all', type: 'all' };
    const cid = pick.cid || 'all', type = pick.type || 'all';
    const qs = filterQs(pid, cid, type);
    if (!qs.length) { toast('当前筛选下没有题目'); return; }
    const chName = cid === 'all' ? '全部章节' : (p.chapters.find(c => String(c.id) === cid) || {}).name;
    const typeName = type === 'all' ? '全部题型' : type;
    startSession(qs.map(q => q.id), {
      title: p.name, sub: `${chName} · ${typeName} · 共 ${qs.length} 题`,
      mode: shuffled ? 'random' : 'seq', shuffle: !!shuffled,
      source: { pid: String(pid), cid, type, mode: shuffled ? 'random' : 'seq' },
    });
  }

  function titleOfPractice(pid, cid, type) {
    const p = PMAP.get(String(pid)); if (!p) return '练习';
    const chName = cid === 'all' ? '全部章节' : ((p.chapters.find(c => String(c.id) === cid) || {}).name || '');
    const typeName = type === 'all' ? '全部题型' : type;
    return `${p.name} · ${chName} · ${typeName}`;
  }

  function goTo(i) {
    const s = db.session; if (!s) return;
    if (i < 0) { toast('已经是第一题'); return; }
    if (i >= s.qids.length) { toast('已经是最后一题，可以点击「结束练习」查看总结'); return; }
    s.index = i; ui.sheetOpen = false;
    persistAndRender();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  /* ---------------- 答题 ---------------- */
  function answerSingle(q, idx) {
    const rec = recOf(q.id);
    if (rec && rec.chosen != null && rec.chosen !== undefined) return; // 已作答
    const ok = (q.correct || []).includes(idx);
    const s = db.session;
    db.records[q.id] = { status: ok ? 'correct' : 'wrong', chosen: idx, updatedAt: Date.now() };
    if (s) s.results[q.id] = ok ? 'correct' : 'wrong';
    keepScroll = window.scrollY;
    persistAndRender();
  }
  function toggleMulti(q, idx) {
    const rec = recOf(q.id);
    if (rec && Array.isArray(rec.chosen)) return;
    const cur = new Set(ui.multiSel[q.id] || []);
    if (cur.has(idx)) cur.delete(idx); else cur.add(idx);
    ui.multiSel[q.id] = [...cur].sort((a, b) => a - b);
    keepScroll = window.scrollY;
    render();
  }
  function submitMulti(q) {
    const rec = recOf(q.id);
    if (rec && Array.isArray(rec.chosen)) return;
    const sel = (ui.multiSel[q.id] || []).slice().sort((a, b) => a - b);
    if (!sel.length) { toast('请先选择选项'); return; }
    const right = (q.correct || []).slice().sort((a, b) => a - b);
    const ok = sel.length === right.length && sel.every((v, i) => v === right[i]);
    const s = db.session;
    db.records[q.id] = { status: ok ? 'correct' : 'wrong', chosen: sel, updatedAt: Date.now() };
    if (s) s.results[q.id] = ok ? 'correct' : 'wrong';
    delete ui.multiSel[q.id];
    keepScroll = window.scrollY;
    persistAndRender();
  }
  function redoQuestion(qid) {
    const id = String(qid);
    delete db.records[id];
    delete ui.multiSel[id];
    if (db.session) { delete db.session.revealed[id]; delete db.session.results[id]; delete db.session.single; }
    keepScroll = window.scrollY;
    persistAndRender();
  }
  function revealAnswer(q) {
    const id = String(q.id);
    const s = db.session;
    if (s) s.revealed[id] = true;
    if (!db.records[id]) {
      db.records[id] = { status: 'viewed', chosen: null, updatedAt: Date.now() };
      if (s) s.results[id] = 'viewed';
    }
    keepScroll = window.scrollY;
    persistAndRender();
  }
  function assess(q, val) {
    const id = String(q.id);
    const rec = db.records[id] || { chosen: null };
    rec.status = val; rec.assessed = true; rec.updatedAt = Date.now();
    db.records[id] = rec;
    if (db.session) db.session.results[id] = val;
    keepScroll = window.scrollY;
    persistAndRender();
  }
  function toggleFav(qid) {
    const id = String(qid);
    const i = db.favorites.indexOf(id);
    if (i >= 0) { db.favorites.splice(i, 1); toast('已取消收藏'); }
    else { db.favorites.push(id); toast('已加入收藏'); }
    keepScroll = window.scrollY;
    persistAndRender();
  }

  function endSession(openModal) {
    const s = db.session; if (!s) return;
    const total = s.qids.length;
    let correct = 0, wrong = 0, viewed = 0;
    Object.values(s.results || {}).forEach(v => { if (v === 'correct') correct++; else if (v === 'wrong') wrong++; else if (v === 'viewed') viewed++; });
    const attempted = correct + wrong + viewed;
    const data = { total, correct, wrong, viewed, attempted, rate: (correct + wrong) ? Math.round(correct / (correct + wrong) * 100) : 0, ms: Date.now() - s.startedAt };
    if (openModal) { ui.modal = { type: 'summary', data }; render(); }
    else return data;
  }
  function finishToHome() {
    db.session = null; ui.modal = null; ui.view = 'home'; save(); render(); window.scrollTo(0, 0);
  }
  function redoWrongOfSession() {
    const s = db.session; if (!s) return finishToHome();
    const ids = s.qids.filter(id => s.results && s.results[id] === 'wrong');
    ui.modal = null;
    if (!ids.length) { toast('本次没有错题'); finishToHome(); return; }
    startSession(ids, { title: '错题重做', sub: `来自刚才的练习 · 共 ${ids.length} 题`, mode: 'wrong' });
  }

  /* ---------------- 局域网（手机访问） ---------------- */
  function isLocalHost() {
    return ['localhost', '127.0.0.1', '::1', '[::1]'].includes(location.hostname);
  }
  async function loadLanInfo() {
    try {
      const res = await fetch('/api/health', { cache: 'no-store' });
      if (!res.ok) return;
      const h = await res.json();
      LAN_ENABLED = h && h.lan !== false;
      LAN_URLS = (h && Array.isArray(h.lanUrls) ? h.lanUrls : []).filter(u => typeof u === 'string' && (u.startsWith('https://') || u.startsWith('http://')) && u.endsWith('/'));
    } catch (e) { /* 离线模式忽略 */ }
  }
  function fallbackCopy(text) {
    try {
      const ta = document.createElement('textarea');
      ta.value = text; ta.setAttribute('readonly', '');
      ta.style.cssText = 'position:fixed;left:-9999px;top:0;opacity:0';
      document.body.appendChild(ta); ta.select(); ta.setSelectionRange(0, text.length);
      const ok = document.execCommand('copy'); ta.remove(); return ok;
    } catch (e) { return false; }
  }
  function lanPanelHtml() {
    if (!isLocalHost() || !LAN_URLS.length) return '';
    const primary = LAN_URLS[0];
    const secure = primary.startsWith('https://');
    const more = LAN_URLS.slice(1);
    const tip = secure
      ? '地址已用 <b>HTTPS 加密传输</b>（自签名证书）：手机直接输入 <code>IP:8765</code> 或误用 http:// 也会自动跳到加密地址。手机第一次打开若提示「连接不是私密连接 / 证书不受信任」，点「高级 → 继续前往」即可，之后可正常做题、看错题和收藏（作答进度保存在各自浏览器里）。想固定网址：在电脑上开启 Windows「移动热点」并让手机连接电脑热点，地址固定为 <code>https://192.168.137.1:8765/</code>；换 Wi‑Fi 或热点后 IP 会变，以本卡片或托盘「复制手机访问地址」为准。首次访问如 Windows 弹出防火墙提示，请勾选「专用网络」并允许；共用公共 Wi‑Fi 时建议设置环境变量 CCTR_LAN=0 关闭局域网访问后重启程序。'
      : '当前以 <b>HTTP 明文</b>提供（已设置环境变量 <code>CCTR_TLS=0</code> 关闭加密），仅建议在可信网络使用。想固定网址可在电脑上开启 Windows「移动热点」让手机连接，地址固定为 <code>http://192.168.137.1:8765/</code>；换 Wi‑Fi 或热点后 IP 会变，以本卡片或托盘「复制手机访问地址」为准。共用公共 Wi‑Fi 时建议设置环境变量 <code>CCTR_LAN=0</code> 关闭局域网访问后重启程序。';
    return `<section class="lan-card">
      <div class="lan-ico">${ICON.phone}</div>
      <div class="lan-main">
        <div class="lan-title"><b>手机也能刷题<span class="lan-badge">${secure ? 'HTTPS 加密' : '未加密'}</span></b><span>手机连上同一个 Wi‑Fi，用手机浏览器打开下面的地址就行，这台电脑保持运行就是服务器</span></div>
        <div class="lan-url-row">
          <code class="lan-url">${esc(primary)}</code>
          <button class="btn btn-soft btn-sm" data-action="copy-lan">${ICON.copy} 复制地址</button>
        </div>
        ${more.length ? `<div class="lan-more">其它网卡地址：${more.map(u => `<code>${esc(u)}</code>`).join(' ')}</div>` : ''}
        <div class="lan-tip">${tip}</div>
      </div>
    </section>`;
  }

  /* ---------------- 顶栏 ---------------- */
  function topbarHtml() {
    const st = globalStats();
    const item = (view, icon, label, badge, cls) => `
      <a href="#" class="nav-item ${ui.view === view || (view === 'home' && ui.view === 'quiz') ? 'active' : ''}" data-action="nav" data-view="${view}">
        ${icon}<span>${label}</span>${badge ? `<span class="nav-badge ${cls || ''}">${badge}</span>` : ''}
      </a>`;
    return `<header class="topbar"><div class="container topbar-inner">
      <a href="#" class="brand" data-action="nav" data-view="home">
        <span class="brand-logo">${ICON.logo}</span>
        <span class="brand-text"><b>融智云考题库导出</b><small>${esc(LESSONS.join(' / ') || '本地题库')}</small></span>
      </a>
      <nav class="nav">
        ${item('home', ICON.home, '题库')}
        ${item('wrong', ICON.wrongbook, '错题', st.wrong, 'red')}
        ${item('fav', ICON.star, '收藏', st.fav, 'amber')}
      </nav>
      <button class="btn btn-primary btn-sm topbar-import" data-action="open-import" title="导入题库" aria-label="导入题库">${ICON.upload}<span>导入题库</span></button>
    </div></header>`;
  }

  /* ---------------- 首页 ---------------- */
  function homeHtml() {
    const st = globalStats();
    const donePct = st.total ? Math.round(st.done / st.total * 100) : 0;
    const isEmpty = ALL.length === 0 || PRACTICES.length === 0;

    let resumeHtml = '';
    if (db.session) {
      const s = db.session;
      const ans = Object.keys(s.results || {}).length;
      resumeHtml = `<div class="resume-card">
        <div class="resume-ico">${ICON.play}</div>
        <div class="resume-body">
          <b>继续上次练习：${esc(s.title)}</b>
          <span>第 ${s.index + 1} / ${s.qids.length} 题 · 本次已答 ${ans} 题${s.sub ? ' · ' + esc(s.sub) : ''}</span>
        </div>
        <button class="btn btn-primary btn-sm" data-action="resume">继续练习 ${ICON.arrowRight}</button>
      </div>`;
    } else if (db.last && PMAP.has(String(db.last.pid))) {
      const l = db.last;
      resumeHtml = `<div class="resume-card">
        <div class="resume-ico">${ICON.refresh}</div>
        <div class="resume-body">
          <b>再来一次：${esc(titleOfPractice(l.pid, l.cid, l.type))}</b>
          <span>${l.mode === 'random' ? '随机顺序' : '顺序练习'}</span>
        </div>
        <button class="btn btn-soft btn-sm" data-action="again-last">按上次条件开始 ${ICON.arrowRight}</button>
      </div>`;
    }

    const cards = PRACTICES.map((p, pi) => {
      const pid = String(p.id);
      const pick = db.picks[pid] || { cid: 'all', type: 'all' };
      const cid = pick.cid || 'all', type = pick.type || 'all';
      const filtered = filterQs(pid, cid, type);
      const done = filtered.filter(q => statusOf(q.id)).length;
      const pct = filtered.length ? Math.round(done / filtered.length * 100) : 0;

      const chChips = [`<button class="chip ${cid === 'all' ? 'on' : ''}" data-action="pick" data-pid="${pid}" data-kind="cid" data-val="all">全部章节</button>`]
        .concat(p.chapters.map(c => `<button class="chip ${cid === String(c.id) ? 'on' : ''}" data-action="pick" data-pid="${pid}" data-kind="cid" data-val="${esc(c.id)}">${esc(c.name)}</button>`)).join('');

      const types = TYPE_ORDER.filter(t => (p.types || []).includes(t));
      const base = filterQs(pid, cid, 'all');
      const typeChips = [`<button class="chip ${type === 'all' ? 'on' : ''}" data-action="pick" data-pid="${pid}" data-kind="type" data-val="all">全部题型<em>${base.length}</em></button>`]
        .concat(types.map(t => {
          const n = base.filter(q => q.type === t).length;
          return `<button class="chip ${type === t ? 'on' : ''}" data-action="pick" data-pid="${pid}" data-kind="type" data-val="${esc(t)}">${esc(t)}<em>${n}</em></button>`;
        })).join('');

      const allDone = filtered.length > 0 && done === filtered.length;
      return `<section class="p-card">
        <div class="p-head">
          <div class="p-index">${String(pi + 1).padStart(2, '0')}</div>
          <div class="p-title"><b>${esc(p.name)}</b><span>${esc(p.lesson)} · ${p.chapters.length} 个章节 · ${esc(p.teacher || '')}</span></div>
          <span class="p-done-badge ${allDone ? 'all' : ''}">${allDone ? '已全部练习' : `已练 ${done}/${filtered.length}`}</span>
        </div>
        <div class="p-progress"><i style="width:${pct}%"></i></div>
        <div class="chip-row"><span class="chip-label">章节</span><div class="chips">${chChips}</div></div>
        <div class="chip-row"><span class="chip-label">题型</span><div class="chips">${typeChips}</div></div>
        <div class="p-foot">
          <span class="p-count">当前筛选共 <b>${filtered.length}</b> 题</span>
          <button class="btn btn-outline btn-sm" data-action="export-practice-pdf" data-pid="${pid}" ${filtered.length ? '' : 'disabled'} title="按当前筛选导出 PDF">${ICON.pdf} 导出 PDF</button>
          <button class="btn btn-outline btn-sm" data-action="start-random" data-pid="${pid}" ${filtered.length ? '' : 'disabled'}>${ICON.shuffle} 随机</button>
          <button class="btn btn-primary btn-sm" data-action="start" data-pid="${pid}" ${filtered.length ? '' : 'disabled'}>开始练习 ${ICON.arrowRight}</button>
        </div>
      </section>`;
    }).join('');

    return `
    <section class="hero">
      <div class="hero-deco-dot"></div>
      <div class="hero-main">
        <span class="hero-kicker">${ICON.sparkle} 融智云考 · 本地题库${DATA.meta && DATA.meta.school ? ' · ' + esc(DATA.meta.school) : ''}</span>
        <h1>${esc(TITLE)}</h1>
        <p>${isEmpty ? '这个页面只显示你自己导出的题库，不附带任何内置题目、学校或他人数据。点击「导入题库」登录后即可把账号下的练习导入进来。' : `已导入 ${PRACTICES.length} 个练习、共 ${ALL.length} 道题。支持按章节和题型练习、自动判分、答题卡、错题本与收藏，进度保存在本机浏览器。`}</p>
        <div class="hero-chips">
          ${isEmpty ? `<span class="hero-chip">等待导入题库</span>` : `<span class="hero-chip">${PRACTICES.length} 个练习</span>
          <span class="hero-chip">${ALL.length} 道题</span>
          ${TYPE_ORDER.map(t => `<span class="hero-chip">${esc(t)} ${ALL.filter(q => q.type === t).length}</span>`).join('')}`}
        </div>
      </div>
      <div class="hero-art">${ICON.book}</div>
    </section>

    ${lanPanelHtml()}

    ${isEmpty ? `<section class="empty-bank">
      <div class="empty-ico">${ICON.book}</div>
      <h2>还没有导入题库</h2>
      <p>本程序不附带任何题库内容，所有题目都由使用者用自己的账号导出，只保存在这台电脑上。</p>
      <ol class="empty-steps">
        <li>点击下方 <b>导入我的题库</b>（或右上角「导入题库」）</li>
        <li>填写你的 <b>学校代号、用户名、密码和图形验证码</b> 登录（只用于本次登录，不会保存）</li>
        <li>勾选要导入的 <b>练习 → 章节 → 题型</b>，点击「导入所选」</li>
        <li>导入完成后页面会自动加载你的题库，直接开始刷题</li>
      </ol>
      <div class="empty-actions">
        <button class="btn btn-primary" data-action="open-import">${ICON.upload} 导入我的题库</button>
        <button class="btn btn-ghost" data-action="check-bank">${ICON.refresh} 刷新题库</button>
      </div>
    </section>` : `<section class="stat-grid">
      <div class="stat-card">
        <div class="stat-ico teal">${ICON.trending}</div>
        <div class="stat-body">
          <div class="stat-num">${st.done}<small>/ ${st.total} 题</small></div>
          <div class="stat-label">已练进度 ${donePct}%</div>
          <div class="stat-bar"><i style="width:${donePct}%"></i></div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-ico green">${ICON.target}</div>
        <div class="stat-body">
          <div class="stat-num">${st.rate}<small>%</small></div>
          <div class="stat-label">单选正确率 · 对 ${st.c} / 错 ${st.w}</div>
        </div>
      </div>
      <a href="#" class="stat-card" data-action="nav" data-view="wrong">
        <div class="stat-ico red">${ICON.xCircle}</div>
        <div class="stat-body">
          <div class="stat-num">${st.wrong}<small>题</small></div>
          <div class="stat-label">错题本 · 点击查看</div>
        </div>
      </a>
      <a href="#" class="stat-card" data-action="nav" data-view="fav">
        <div class="stat-ico amber">${ICON.star}</div>
        <div class="stat-body">
          <div class="stat-num">${st.fav}<small>题</small></div>
          <div class="stat-label">收藏夹 · 点击查看</div>
        </div>
      </a>
    </section>
    ${resumeHtml}

    <div class="section-head">
      <div class="section-title"><h2>题库练习</h2><span>选好章节与题型后开始，支持顺序 / 随机；PDF 会按当前筛选导出</span></div>
      <button class="btn btn-outline btn-sm section-action" data-action="export-all-pdf" ${ALL.length ? '' : 'disabled'}>${ICON.pdf} 导出全部 PDF</button>
    </div>
    <div class="p-grid">${cards}</div>`}

    <div class="home-foot">
      <span>${DATA.meta && DATA.meta.school ? `数据来源：融智云考学生练习（${esc(DATA.meta.school)}${LESSONS.length ? ' · ' + esc(LESSONS.join('、')) : ''}）· ` : ''}仅作个人复习使用，进度仅保存在本机浏览器</span>
      <button class="btn btn-ghost btn-sm" data-action="confirm-reset">${ICON.trash} 清除本地进度</button>
    </div>`;
  }

  /* ---------------- 练习页 ---------------- */
  function optHtml(q, i, o, rec) {
    const multi = isMulti(q);
    const answered = multi
      ? !!(rec && Array.isArray(rec.chosen))
      : !!(rec && rec.chosen != null && rec.chosen !== undefined);
    const selected = multi
      ? (answered ? rec.chosen.includes(i) : (ui.multiSel[q.id] || []).includes(i))
      : (answered && rec.chosen === i);
    const isCorrect = (q.correct || []).includes(i);
    let cls = '';
    let mark = '';
    if (answered) {
      cls += ' locked';
      if (selected && isCorrect) { cls += ' correct'; mark = ICON.check; }
      else if (selected && !isCorrect) { cls += ' wrong'; mark = ICON.x; }
      else if (isCorrect) { cls += ' correct'; mark = ICON.check; }
      else cls += ' dim';
    } else if (multi && selected) {
      cls += ' selected';
    }
    const action = answered ? '' : (multi ? `data-action="opt-multi" data-idx="${i}"` : `data-action="opt" data-idx="${i}"`);
    return `<button class="opt${cls}" ${action}>
      <span class="opt-letter">${String.fromCharCode(65 + i)}</span>
      <span class="opt-body"><span class="rich">${o.html || ''}</span></span>
      <span class="opt-mark">${mark}</span>
    </button>`;
  }

  function richBlock(q) {
    return `<div class="q-rich rich">${q.subject || ''}</div>`;
  }

  function extraBlock(q) {
    let h = '';
    if (q.analysis && plainText(q.analysis)) {
      h += `<div class="answer-box" style="margin-top:12px"><div class="answer-head">${ICON.book} 题目解析</div><div class="rich">${q.analysis}</div></div>`;
    }
    return h;
  }

  function questionCardHtml(q, rec) {
    const s = db.session;
    const isSingle = q.options && q.options.length > 0;
    const multi = isMulti(q);
    const fav = isFav(q.id);
    const p = PMAP.get(String(q.practiceId));
    const badges = `
      <span class="badge ${TYPE_BADGE[q.type] || 'teal'}">${esc(q.type)}</span>
      <span class="badge gray">${esc(q.chapterName || '')}</span>
      ${p ? `<span class="badge teal">${esc(p.name)}</span>` : ''}
      ${q.score ? `<span class="badge gray">${esc(String(q.score).replace(/\.0$/, ''))} 分</span>` : ''}
    `;
    const favBtn = `<button class="fav-btn ${fav ? 'on' : ''}" data-action="toggle-fav" data-qid="${esc(q.id)}">${ICON.star}${fav ? '已收藏' : '收藏'}</button>`;

    let body = '';
    if (isSingle) {
      const answered = multi
        ? !!(rec && Array.isArray(rec.chosen))
        : !!(rec && rec.chosen != null && rec.chosen !== undefined);
      const correctLetters = (q.correct || []).map(i => String.fromCharCode(65 + i)).join('、');
      body += `<div class="opts">${q.options.map((o, i) => optHtml(q, i, o, rec)).join('')}</div>`;
      if (answered) {
        const ok = rec.status === 'correct';
        body += `<div class="feedback ${ok ? 'ok' : 'bad'}">
          ${ok ? ICON.checkCircle : ICON.xCircle}
          <div>${ok
            ? `<b>回答正确！</b><span class="fb-sub">正确答案：${correctLetters}</span>`
            : `<b>回答错误</b>，正确答案是 <b>${correctLetters}</b><span class="fb-sub">已自动加入错题本，重做答对后会移出。</span>`}
          </div>
        </div>`;
        body += `<div class="q-actions-after">
          <button class="btn btn-ghost btn-sm" data-action="redo" data-qid="${esc(q.id)}">${ICON.refresh} 重做本题</button>
          <span style="flex:1"></span>
          ${s.index < s.qids.length - 1
            ? `<button class="btn btn-primary" data-action="next">下一题 ${ICON.arrowRight}</button>`
            : `<button class="btn btn-primary" data-action="end-session">完成并查看总结 ${ICON.flag}</button>`}
        </div>`;
      } else if (multi) {
        const selCount = (ui.multiSel[q.id] || []).length;
        body += `<div class="q-actions-after">
          <button class="btn btn-primary" data-action="submit-multi" data-qid="${esc(q.id)}" ${selCount ? '' : 'disabled'}>提交答案</button>
          <span style="font-size:13px;color:var(--muted)">多选题：选出全部正确选项后提交${selCount ? `（已选 ${selCount} 项）` : ''}</span>
        </div>`;
      } else {
        body += `<div class="q-actions-after"><span style="font-size:13px;color:var(--muted)">点击选项即可作答，答完立即判分</span></div>`;
      }
      body += extraBlock(q);
    } else {
      const revealed = (s.revealed && s.revealed[q.id]) || !!rec;
      const draft = db.drafts[q.id] || '';
      body += `<div class="subj-hint">${ICON.info} 主观题：在下方写下你的思路或答案（草稿自动保存在本机），然后查看参考答案并自评。</div>
        <textarea class="subj-input" data-draft="${esc(q.id)}" placeholder="在这里输入你的答案…（自动保存草稿）" ${revealed ? 'disabled' : ''}>${esc(draft)}</textarea>
        <div class="subj-bar">
          <span class="subj-count" id="draftCount">${draft.length} 字</span>
          ${revealed
            ? `<button class="btn btn-ghost btn-sm" data-action="redo" data-qid="${esc(q.id)}">${ICON.refresh} 重做本题</button>`
            : `<button class="btn btn-primary" data-action="reveal" data-qid="${esc(q.id)}">${ICON.eye} 查看参考答案</button>`}
        </div>`;
      if (revealed) {
        let ansHtml = '';
        if (q.answerIsSkipped) {
          ansHtml = `<div class="answer-note">原题库中本题的参考答案为「略」，未录入详细答案，请结合教材与课堂笔记复习。</div>`;
        } else if (q.answerHtml) {
          ansHtml = `<div class="rich">${q.answerHtml}</div>`;
        } else {
          ansHtml = `<div class="rich">${esc(q.answer || '（原题库未提供参考答案）')}</div>`;
        }
        body += `<div class="answer-box">
          <div class="answer-head">${ICON.book} 参考答案</div>
          ${ansHtml}
          <div class="self-assess">
            <span>对照参考答案自评：</span>
            <button class="assess-btn good ${rec && rec.status === 'correct' ? 'on' : ''}" data-action="assess" data-val="correct" data-qid="${esc(q.id)}">✓ 已掌握</button>
            <button class="assess-btn bad ${rec && rec.status === 'wrong' ? 'on' : ''}" data-action="assess" data-val="wrong" data-qid="${esc(q.id)}">✗ 还需巩固</button>
          </div>
        </div>`;
        body += extraBlock(q);
      }
    }

    return `<article class="q-card" id="qcard">
      <div class="q-meta">
        <span class="badge teal" style="font-variant-numeric:tabular-nums">第 ${s.index + 1} / ${s.qids.length} 题</span>
        ${badges}
        <span class="spacer"></span>
        ${favBtn}
      </div>
      ${richBlock(q)}
      ${body}
    </article>`;
  }

  function answerGridHtml(session) {
    return session.qids.map((id, i) => {
      const st = statusOf(id);
      const cur = i === session.index;
      const label = cur ? `第 ${i + 1} 题（当前）` : `第 ${i + 1} 题`;
      return `<button class="ag-btn ${st || ''} ${cur ? 'current' : ''}" data-action="jump" data-idx="${i}" aria-label="${label}" title="${label}">${i + 1}</button>`;
    }).join('');
  }

  function quizShellHtml(s) {
    const q = QMAP.get(String(s.qids[s.index]));
    if (!q) { finishToHome(); return ''; }
    const rec = recOf(q.id);
    const answeredCount = s.qids.filter(id => statusOf(id)).length;
    const pct = s.qids.length ? Math.round(answeredCount / s.qids.length * 100) : 0;
    const cur = s.index;

    const grid = `<div class="answer-grid" id="answerGrid">${answerGridHtml(s)}</div>
      <div class="legend">
        <span><i class="l-cur"></i>当前</span>
        <span><i class="l-done"></i>正确</span>
        <span><i class="l-wrong"></i>错误</span>
        <span><i class="l-viewed"></i>已看答案</span>
        <span><i class="l-todo"></i>未做</span>
      </div>`;

    return `
    <div class="quiz-top">
      <button class="btn btn-outline btn-icon" data-action="back-home" aria-label="返回题库" title="返回题库">${ICON.arrowLeft}</button>
      <div class="quiz-title">
        <h1>${esc(s.title)}</h1>
        <p>${esc(s.sub || '')}</p>
      </div>
      <button class="btn btn-outline btn-sm quiz-pdf-btn" data-action="quiz-pdf" title="导出本次练习 PDF">${ICON.pdf}<span class="quiz-pdf-label">导出 PDF</span></button>
      <span class="quiz-clock">${ICON.clock}<span id="clock">00:00</span></span>
    </div>
    <div class="quiz-wrap">
      <div>
        ${questionCardHtml(q, rec)}
        <div class="q-nav">
          <button class="btn btn-outline" data-action="prev" ${cur === 0 ? 'disabled' : ''}>${ICON.chevronLeft} 上一题</button>
          <span class="q-pos">${cur + 1} / ${s.qids.length}</span>
          <button class="btn btn-outline" data-action="next" ${cur >= s.qids.length - 1 ? 'disabled' : ''}>下一题 ${ICON.chevronRight}</button>
          <span class="spacer"></span>
          <button class="btn btn-ghost btn-sm" data-action="end-session">${ICON.flag} 结束练习</button>
        </div>
      </div>
      <aside class="side-card">
        <div class="side-head"><b>答题卡</b><span>已答 ${answeredCount} / ${s.qids.length}</span></div>
        <div class="side-progress"><i style="width:${pct}%"></i></div>
        ${grid}
      </aside>
    </div>
    <button class="sheet-fab" data-action="open-sheet">${ICON.grid} 答题卡 <b>${answeredCount}/${s.qids.length}</b></button>`;
  }

  /* ---------------- 错题本 / 收藏夹 ---------------- */
  function listCardHtml(q, kind) {
    const rec = recOf(q.id) || {};
    const p = PMAP.get(String(q.practiceId));
    const isSingle = q.options && q.options.length > 0;
    let answerLine = '';
    if (isSingle) {
      const your = Array.isArray(rec.chosen)
        ? rec.chosen.map(i => String.fromCharCode(65 + i)).join('、')
        : ((rec.chosen != null && rec.chosen !== undefined) ? String.fromCharCode(65 + rec.chosen) : '—');
      const right = (q.correct || []).map(i => String.fromCharCode(65 + i)).join('、');
      answerLine = `<div class="list-answer"><span>你的答案：<b class="bad">${your}</b></span><span>正确答案：<b class="ok">${right}</b></span></div>`;
    } else {
      let ref = '';
      if (q.answerIsSkipped) ref = '略（原题库未录入详细答案）';
      else if (q.answerHtml) ref = plainText(q.answerHtml).slice(0, 90) || '（见详情）';
      else ref = (q.answer || '').slice(0, 90) || '（未提供）';
      if (ref.length >= 90) ref += '…';
      answerLine = `<div class="list-answer"><span>参考答案：${esc(ref)}</span></div>`;
    }
    const time = rec.updatedAt ? fmtDate(rec.updatedAt) : '';
    const foot = kind === 'wrong'
      ? `<div class="list-foot">
           <span class="list-time">${ICON.clock ? '' : ''}${time ? '最近作答：' + time : ''}</span>
           <span class="grow"></span>
           <button class="btn btn-ghost btn-sm" data-action="wrong-remove" data-qid="${esc(q.id)}">${ICON.trash} 移出错题本</button>
           <button class="btn btn-soft btn-sm" data-action="wrong-redo-one" data-qid="${esc(q.id)}">${ICON.refresh} 重做</button>
         </div>`
      : `<div class="list-foot">
           <span class="list-time">${time ? '收藏于：' + time : ''}</span>
           <span class="grow"></span>
           <button class="btn btn-ghost btn-sm" data-action="fav-remove" data-qid="${esc(q.id)}">${ICON.star} 取消收藏</button>
           <button class="btn btn-soft btn-sm" data-action="fav-open-one" data-qid="${esc(q.id)}">${ICON.eye} 查看</button>
         </div>`;
    return `<article class="list-card">
      <div class="list-meta">
        <span class="badge ${TYPE_BADGE[q.type] || 'teal'}">${esc(q.type)}</span>
        ${p ? `<span class="badge teal">${esc(p.name)}</span>` : ''}
        <span class="badge gray">${esc(q.chapterName || '')}</span>
        <span class="grow"></span>
      </div>
      <div class="list-subject rich">${q.subject || ''}</div>
      ${answerLine}
      ${foot}
    </article>`;
  }

  function wrongHtml() {
    const ids = wrongIds();
    if (!ids.length) {
      return `<div class="page-head"><div class="grow"><h1>错题本</h1><p>做错的题会自动收进这里，重做答对后自动移出。</p></div></div>
        <div class="empty"><div class="empty-ico">${ICON.checkCircle}</div><b>还没有错题</b><p>去题库里练几题吧，答错的题会自动出现在这里。</p>
        <div style="margin-top:16px"><button class="btn btn-primary" data-action="nav" data-view="home">去刷题</button></div></div>`;
    }
    return `<div class="page-head">
        <div class="grow"><h1>错题本 <span style="font-size:14px;color:var(--muted);font-weight:500">${ids.length} 题</span></h1>
        <p>做错的题会自动收进这里；重做答对后自动移出，也可以手动移除。</p></div>
        <button class="btn btn-outline btn-sm" data-action="wrong-clear">${ICON.trash} 清空</button>
        <button class="btn btn-primary" data-action="wrong-redo-all">${ICON.refresh} 全部重做 (${ids.length})</button>
      </div>
      <div class="list-wrap">${ids.map(id => listCardHtml(QMAP.get(String(id)), 'wrong')).join('')}</div>`;
  }

  function favHtml() {
    const ids = favIds();
    if (!ids.length) {
      return `<div class="page-head"><div class="grow"><h1>收藏夹</h1><p>刷题时点「收藏」，把值得反复看的题目留在这里。</p></div></div>
        <div class="empty"><div class="empty-ico">${ICON.star}</div><b>还没有收藏题目</b><p>在练习页点击题目右上角的「收藏」按钮即可加入。</p>
        <div style="margin-top:16px"><button class="btn btn-primary" data-action="nav" data-view="home">去刷题</button></div></div>`;
    }
    return `<div class="page-head">
        <div class="grow"><h1>收藏夹 <span style="font-size:14px;color:var(--muted);font-weight:500">${ids.length} 题</span></h1>
        <p>你收藏的重点题目，可以集中练习或逐题查看。</p></div>
        <button class="btn btn-primary" data-action="fav-practice">${ICON.play} 练习收藏题目 (${ids.length})</button>
      </div>
      <div class="list-wrap">${ids.map(id => listCardHtml(QMAP.get(String(id)), 'fav')).join('')}</div>`;
  }

  /* ---------------- 导入题库（网页内登录 + 导出） ---------------- */
  function newImportState() {
    return {
      step: 'login', schoolId: '', username: '', password: '', captcha: '', error: '',
      loading: false, action: '', practices: null, userName: '', selection: {}, captchaTs: Date.now(),
    };
  }
  function impSel(st, pid, cid) {
    return (st.selection[pid] && st.selection[pid][cid]) || [];
  }
  function impSetSel(st, pid, cid, arr) {
    if (!st.selection[pid]) st.selection[pid] = {};
    if (arr && arr.length) st.selection[pid][cid] = arr.slice();
    else delete st.selection[pid][cid];
    if (!Object.keys(st.selection[pid]).length) delete st.selection[pid];
  }
  function impCount(st) {
    let n = 0;
    Object.values(st.selection || {}).forEach(ch => Object.values(ch).forEach(a => { n += a.length; }));
    return n;
  }
  // 勾选变化时只原地更新相关 DOM（芯片高亮、复选框、计数、按钮），不重建弹窗，避免列表闪烁/滚回顶部
  function impSyncDom() {
    const st = ui.import; if (!st) return;
    const modal = document.querySelector('.import-modal.import-wide'); if (!modal) return;
    const ps = st.practices || [];
    modal.querySelectorAll('.imp-practice').forEach(pEl => {
      const p = ps.find(x => String(x.id) === String(pEl.dataset.pid)); if (!p) return;
      const typeIds = (p.types || []).map(t => String(t.id));
      let allCh = typeIds.length > 0;
      pEl.querySelectorAll('.imp-chapter').forEach(cEl => {
        const cur = impSel(st, p.id, cEl.dataset.cid).map(String);
        const all = typeIds.length > 0 && cur.length === typeIds.length;
        if (!all) allCh = false;
        const chk = cEl.querySelector('.imp-chk input');
        if (chk) chk.checked = all;
        cEl.querySelectorAll('.chip[data-tid]').forEach(chip => {
          chip.classList.toggle('on', cur.includes(String(chip.dataset.tid)));
        });
      });
      const pChk = pEl.querySelector('.imp-p-head .imp-chk input');
      if (pChk) pChk.checked = allCh;
    });
    const total = impCount(st);
    const cnt = modal.querySelector('[data-imp-count]');
    if (cnt) cnt.textContent = String(total);
    const exportBtn = modal.querySelector('[data-action="import-export"]');
    const pdfBtn = modal.querySelector('[data-action="import-pdf"]');
    if (!st.loading) {
      if (exportBtn) {
        exportBtn.disabled = !total;
        const label = exportBtn.querySelector('[data-imp-export-label]');
        if (label) label.textContent = `导入所选（${total}）`;
      }
      if (pdfBtn) {
        pdfBtn.disabled = !total;
        const label = pdfBtn.querySelector('[data-imp-pdf-label]');
        if (label) label.textContent = `导出 PDF（${total}）`;
      }
    }
  }
  function importModalHtml() {
    const st = ui.import;
    if (!st) return '';
    if (st.step === 'login') {
      return `<div class="modal-mask" data-action="modal-mask">
        <div class="modal import-modal">
          <button class="btn btn-ghost btn-icon imp-close" data-action="modal-close" aria-label="关闭" ${st.loading ? 'disabled' : ''}>${ICON.x}</button>
          <h3>导入我的题库</h3>
          <p class="m-sub">登录融智云考，把你账号下的练习导入到本机网页题库。账号密码只用于本次登录，不会写入磁盘，也不会发送到其他服务器。</p>
          ${st.error ? `<div class="imp-error">${esc(st.error)}</div>` : ''}
          <div class="imp-form">
            <label class="imp-field"><span>学校代号</span><input data-import-field="schoolId" value="${esc(st.schoolId)}" placeholder="U 开头的学校编号" autocomplete="off" spellcheck="false"></label>
            <label class="imp-field"><span>用户名</span><input data-import-field="username" value="${esc(st.username)}" placeholder="学号 / 用户名" autocomplete="off" spellcheck="false"></label>
            <label class="imp-field"><span>密码</span><input type="password" data-import-field="password" value="${esc(st.password)}" placeholder="融智云考登录密码" autocomplete="off"></label>
            <label class="imp-field"><span>验证码</span>
              <div class="imp-captcha-row">
                <input data-import-field="captcha" value="${esc(st.captcha)}" placeholder="输入右侧字符" autocomplete="off" maxlength="8">
                <img class="imp-captcha" src="/api/cctr/captcha?t=${st.captchaTs}" alt="验证码" title="点击换一张" data-action="import-refresh-captcha">
              </div>
            </label>
          </div>
          <div class="imp-hint">看不清？<button type="button" class="link-btn" data-action="import-refresh-captcha">换一张验证码</button></div>
          <div class="modal-actions">
            <button class="btn btn-outline" data-action="modal-close" ${st.loading ? 'disabled' : ''}>取消</button>
            <button class="btn btn-primary" data-action="import-login" ${st.loading ? 'disabled' : ''}>${st.loading ? '登录中…' : '登录并查看练习'}</button>
          </div>
        </div>
      </div>`;
    }
    const ps = st.practices || [];
    const total = impCount(st);
    const cards = ps.map(p => {
      const typeIds = (p.types || []).map(t => String(t.id));
      const allCh = typeIds.length > 0 && (p.chapters || []).every(c => {
        const cur = impSel(st, p.id, c.id);
        return cur.length === typeIds.length;
      });
      const chHtml = (p.chapters || []).map(c => {
        const cur = impSel(st, p.id, c.id);
        const all = typeIds.length > 0 && cur.length === typeIds.length;
        const chips = (p.types || []).map(t => `<button type="button" class="chip ${cur.includes(String(t.id)) ? 'on' : ''}" data-action="imp-toggle-type" data-pid="${esc(p.id)}" data-cid="${esc(c.id)}" data-tid="${esc(t.id)}">${esc(t.name)}</button>`).join('');
        return `<div class="imp-chapter" data-cid="${esc(c.id)}">
          <label class="imp-chk"><input type="checkbox" data-action="imp-toggle-chapter" data-pid="${esc(p.id)}" data-cid="${esc(c.id)}" ${all ? 'checked' : ''}><span>${esc(c.name)}</span></label>
          <div class="imp-types">${chips || '<span class="imp-none">该章节暂无题型</span>'}</div>
        </div>`;
      }).join('');
      return `<div class="imp-practice" data-pid="${esc(p.id)}">
        <div class="imp-p-head">
          <label class="imp-chk"><input type="checkbox" data-action="imp-toggle-practice" data-pid="${esc(p.id)}" ${allCh ? 'checked' : ''}><b>${esc(p.name)}</b></label>
          <span class="imp-p-meta">${esc(p.lesson || '')}${p.teacher ? ' · ' + esc(p.teacher) : ''} · ${(p.chapters || []).length} 章 · ${(p.types || []).length} 种题型</span>
        </div>
        ${chHtml}
      </div>`;
    }).join('');
    return `<div class="modal-mask" data-action="modal-mask">
      <div class="modal import-modal import-wide">
        <button class="btn btn-ghost btn-icon imp-close" data-action="modal-close" aria-label="关闭" ${st.loading ? 'disabled' : ''}>${ICON.x}</button>
        <h3>选择要导入的练习</h3>
        <p class="m-sub">当前账号：<b>${esc(st.userName || '')}</b> · 勾选练习、章节和题型，已选 <b data-imp-count>${total}</b> 项</p>
        ${st.error ? `<div class="imp-error">${esc(st.error)}</div>` : ''}
        <div class="imp-practices">${ps.length ? cards : '<div class="imp-empty">这个账号下没有可导入的练习</div>'}</div>
        <div class="imp-hint imp-pdf-hint">「导出 PDF」会直接下载所选题目 PDF（含正确答案、参考答案与解析），不会改动本地网页题库。</div>
        <div class="modal-actions imp-actions">
          <button class="btn btn-ghost" data-action="import-logout" ${st.loading ? 'disabled' : ''}>切换账号</button>
          <span class="imp-grow"></span>
          <button class="btn btn-outline" data-action="modal-close" ${st.loading ? 'disabled' : ''}>取消</button>
          <button class="btn btn-outline" data-action="import-pdf" ${(!total || st.loading) ? 'disabled' : ''}>${ICON.pdf}<span data-imp-pdf-label>${st.loading && st.action === 'pdf' ? '正在生成 PDF…' : `导出 PDF（${total}）`}</span></button>
          <button class="btn btn-primary" data-action="import-export" ${(!total || st.loading) ? 'disabled' : ''}><span data-imp-export-label>${st.loading && st.action === 'import' ? '正在查询题目并导入…' : `导入所选（${total}）`}</span></button>
        </div>
      </div>
    </div>`;
  }
  async function openImport() {
    const prev = ui.import;
    const st = newImportState();
    if (prev && prev.schoolId) st.schoolId = prev.schoolId;
    ui.import = st;
    ui.modal = { type: 'import' };
    render();
    try {
      const res = await fetch('/api/cctr/session', { cache: 'no-store' });
      const d = await res.json();
      if (d && d.loggedIn && Array.isArray(d.practices) && d.practices.length && ui.import === st) {
        st.step = 'select'; st.practices = d.practices; st.userName = d.userName || ''; st.schoolId = d.schoolId || st.schoolId;
        render();
      }
    } catch (e) { /* 离线模式忽略 */ }
  }
  async function doImportLogin() {
    const st = ui.import;
    if (!st || st.loading || st.step !== 'login') return;
    st.schoolId = (st.schoolId || '').trim();
    st.username = (st.username || '').trim();
    st.captcha = (st.captcha || '').trim();
    if (!st.schoolId || !st.username || !st.password) { st.error = '请填写学校代号、用户名和密码'; render(); return; }
    if (!st.captcha) { st.error = '请输入验证码'; render(); return; }
    st.loading = true; st.error = ''; render();
    try {
      const res = await fetch('/api/cctr/login', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ schoolId: st.schoolId, username: st.username, password: st.password, captcha: st.captcha }),
      });
      const d = await res.json();
      if (d && d.ok) {
        st.loading = false; st.password = ''; st.captcha = ''; st.error = '';
        st.step = 'select'; st.practices = d.practices || []; st.userName = d.userName || st.username; st.selection = {};
        render();
      } else {
        st.loading = false; st.error = (d && d.error) || '登录失败，请检查账号信息';
        st.captcha = ''; st.captchaTs = Date.now(); render();
      }
    } catch (e) {
      st.loading = false; st.error = '无法连接本地服务，请确认 融智云考题库导出 程序仍在运行';
      st.captcha = ''; st.captchaTs = Date.now(); render();
    }
  }
  function collectImpSelection(st) {
    const sel = {}; let count = 0;
    Object.entries((st && st.selection) || {}).forEach(([pid, ch]) => {
      const o = {};
      Object.entries(ch || {}).forEach(([cid, ids]) => { if (ids && ids.length) { o[cid] = ids.slice(); count += ids.length; } });
      if (Object.keys(o).length) sel[pid] = o;
    });
    return { sel, count };
  }
  function fileNameFromResponse(res, fallback) {
    const cd = res.headers.get('Content-Disposition') || '';
    const m = cd.match(/filename\*\s*=\s*UTF-8''([^;]+)/i);
    if (m) { try { return decodeURIComponent(m[1].trim()); } catch (e) { /* ignore */ } }
    const m2 = cd.match(/filename\s*=\s*"?([^";]+)"?/i);
    return (m2 && m2[1]) ? m2[1].trim() : fallback;
  }
  function triggerBlobDownload(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url; a.download = filename || '融智云考题库.pdf';
    a.style.display = 'none';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 15000);
  }
  async function readPdfError(res, fallback) {
    let msg = fallback;
    try {
      const d = await res.json();
      if (d && d.error) msg = d.error;
    } catch (e) { /* ignore */ }
    return msg;
  }
  async function exportLocalPdf(payload, fallbackName) {
    if (ui.modal && ui.modal.type === 'pdf-loading') return;
    const prevScroll = window.scrollY;
    ui.modal = { type: 'pdf-loading' };
    render();
    try {
      const res = await fetch('/api/quiz/pdf', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload || {}),
      });
      const ct = (res.headers.get('content-type') || '').toLowerCase();
      if (!res.ok || ct.includes('application/json')) {
        throw new Error(await readPdfError(res, 'PDF 生成失败，请稍后重试'));
      }
      const blob = await res.blob();
      triggerBlobDownload(blob, fileNameFromResponse(res, fallbackName || '融智云考题库.pdf'));
      ui.modal = null;
      keepScroll = prevScroll;
      render();
      toast('PDF 已生成，已开始下载', 2400);
    } catch (e) {
      ui.modal = null;
      keepScroll = prevScroll;
      render();
      toast((e && e.message) || 'PDF 生成失败，请稍后重试', 4200);
    }
  }
  async function doImportExport() {
    const st = ui.import;
    if (!st || st.loading || st.step !== 'select') return;
    const { sel, count } = collectImpSelection(st);
    if (!count) { toast('请先勾选要导入的练习、章节和题型'); return; }
    st.loading = true; st.action = 'import'; st.error = ''; render();
    try {
      const res = await fetch('/api/cctr/export', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ selection: sel }),
      });
      const d = await res.json();
      if (d && d.ok) {
        ui.modal = null; ui.import = null;
        const changed = await syncFromServer(false);
        if (!changed) render();
        toast(`导入成功：本次 ${d.exported} 题，题库共 ${d.total} 题`);
        window.scrollTo(0, 0);
      } else if (d && d.needLogin) {
        st.loading = false; st.action = ''; st.step = 'login'; st.error = d.error || '登录已失效，请重新登录';
        st.captcha = ''; st.captchaTs = Date.now(); st.selection = {}; render();
      } else {
        st.loading = false; st.action = ''; st.error = (d && d.error) || '导入失败，请稍后重试'; render();
      }
    } catch (e) {
      st.loading = false; st.action = ''; st.error = '无法连接本地服务，请确认程序仍在运行'; render();
    }
  }
  async function doImportPdf() {
    const st = ui.import;
    if (!st || st.loading || st.step !== 'select') return;
    const { sel, count } = collectImpSelection(st);
    if (!count) { toast('请先勾选要导出的练习、章节和题型'); return; }
    st.loading = true; st.action = 'pdf'; st.error = ''; render();
    try {
      const res = await fetch('/api/cctr/export/pdf', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ selection: sel }),
      });
      const ct = (res.headers.get('content-type') || '').toLowerCase();
      if (!res.ok || ct.includes('application/json')) {
        let d = null;
        try { d = await res.json(); } catch (e) { /* ignore */ }
        if (d && d.needLogin) {
          st.loading = false; st.action = ''; st.step = 'login'; st.error = d.error || '登录已失效，请重新登录';
          st.captcha = ''; st.captchaTs = Date.now(); st.selection = {}; render();
          return;
        }
        throw new Error((d && d.error) || 'PDF 生成失败，请稍后重试');
      }
      const blob = await res.blob();
      triggerBlobDownload(blob, fileNameFromResponse(res, '融智云考题库-已选题目.pdf'));
      st.loading = false; st.action = ''; st.error = '';
      if (ui.import === st) render();
      toast('PDF 已生成，已开始下载', 2400);
    } catch (e) {
      st.loading = false; st.action = ''; st.error = (e && e.message) || 'PDF 生成失败，请稍后重试'; render();
    }
  }
  async function doImportLogout() {
    const st = ui.import;
    if (!st || st.loading) return;
    const schoolId = st.schoolId || '';
    try { await fetch('/api/cctr/logout', { method: 'POST' }); } catch (e) {}
    const next = newImportState();
    next.schoolId = schoolId;
    ui.import = next;
    render();
  }

  /* ---------------- 弹窗 ---------------- */
  function modalHtml() {
    const m = ui.modal; if (!m) return '';
    if (m.type === 'import') return importModalHtml();
    if (m.type === 'pdf-loading') {
      return `<div class="modal-mask">
        <div class="modal pdf-loading-modal">
          <div class="pdf-spinner"></div>
          <h3>正在生成 PDF…</h3>
          <p class="m-sub">正在整理题目并排版，题目较多时可能需要十几秒，请稍候。</p>
        </div>
      </div>`;
    }
    if (m.type === 'summary') {
      const d = m.data;
      return `<div class="modal-mask" data-action="modal-mask">
        <div class="modal">
          <h3>本次练习总结</h3>
          <p class="m-sub">${esc(db.session ? db.session.title : '')} · 用时 ${fmtDur(d.ms)}</p>
          <div class="sum-grid">
            <div class="sum-cell"><b>${d.attempted}<small style="font-size:12px;color:var(--muted)">/${d.total}</small></b><span>本次作答</span></div>
            <div class="sum-cell"><b class="green">${d.correct}</b><span>答对</span></div>
            <div class="sum-cell"><b class="red">${d.wrong}</b><span>答错</span></div>
          </div>
          <p class="m-sub" style="margin-bottom:16px">${d.correct + d.wrong > 0 ? `正确率 <b style="color:var(--brand-dark)">${d.rate}%</b>${d.viewed ? ` · 已看答案 ${d.viewed} 题` : ''}` : (d.viewed ? `已看参考答案 ${d.viewed} 题` : '本次还没有作答记录')}</p>
          <div class="modal-actions">
            <button class="btn btn-outline" data-action="summary-continue">继续练习</button>
            <button class="btn btn-outline" data-action="summary-home">返回题库</button>
            ${d.wrong > 0 ? `<button class="btn btn-primary" data-action="summary-redo">${ICON.refresh} 重做本次错题 (${d.wrong})</button>` : ''}
          </div>
        </div>
      </div>`;
    }
    if (m.type === 'confirm-reset') {
      return `<div class="modal-mask" data-action="modal-mask"><div class="modal">
        <h3>清除本地进度？</h3>
        <p class="m-sub">会清空所有答题记录、错题本、收藏和草稿，且无法恢复。题库本身不受影响。</p>
        <div class="modal-actions">
          <button class="btn btn-outline" data-action="modal-close">取消</button>
          <button class="btn btn-danger" data-action="do-reset">确认清除</button>
        </div></div></div>`;
    }
    if (m.type === 'confirm-clear-wrong') {
      return `<div class="modal-mask" data-action="modal-mask"><div class="modal">
        <h3>清空错题本？</h3>
        <p class="m-sub">将移除全部 ${wrongIds().length} 道错题记录。</p>
        <div class="modal-actions">
          <button class="btn btn-outline" data-action="modal-close">取消</button>
          <button class="btn btn-danger" data-action="do-clear-wrong">确认清空</button>
        </div></div></div>`;
    }
    return '';
  }

  function sheetHtml() {
    if (!ui.sheetOpen || ui.view !== 'quiz' || !db.session) return '';
    const s = db.session;
    const answeredCount = s.qids.filter(id => statusOf(id)).length;
    return `<div class="modal-mask sheet" data-action="sheet-mask">
      <div class="modal sheet-panel" style="position:relative">
        <button class="btn btn-ghost btn-icon sheet-close" data-action="close-sheet" aria-label="关闭">${ICON.x}</button>
        <div class="side-head" style="padding-right:44px"><b>答题卡</b><span>已答 ${answeredCount} / ${s.qids.length}</span></div>
        <div class="answer-grid">${answerGridHtml(s)}</div>
        <div class="legend">
          <span><i class="l-cur"></i>当前</span><span><i class="l-done"></i>正确</span><span><i class="l-wrong"></i>错误</span><span><i class="l-viewed"></i>已看答案</span><span><i class="l-todo"></i>未做</span>
        </div>
      </div>
    </div>`;
  }

  /* ---------------- 渲染 ---------------- */
  function render() {
    clearInterval(clockTimer);
    // 重绘前记住导入弹窗列表的滚动位置，重绘后恢复，避免弹窗内容"跳回顶部"
    const prevImpList = app.querySelector('.imp-practices');
    const impScroll = prevImpList ? prevImpList.scrollTop : 0;
    let viewHtml = '';
    if (ui.view === 'home') viewHtml = homeHtml();
    else if (ui.view === 'wrong') viewHtml = wrongHtml();
    else if (ui.view === 'fav') viewHtml = favHtml();
    else if (ui.view === 'quiz') {
      if (!db.session) { ui.view = 'home'; viewHtml = homeHtml(); }
      else viewHtml = quizShellHtml(db.session);
    }
    app.innerHTML = `${topbarHtml()}<main class="page"><div class="container">${viewHtml}</div></main>${modalHtml()}${sheetHtml()}`;
    if (impScroll) {
      const nextImpList = app.querySelector('.imp-practices');
      if (nextImpList) nextImpList.scrollTop = impScroll;
    }
    afterRender();
  }

  function afterRender() {
    if (ui.view === 'quiz' && db.session) {
      const el = document.getElementById('clock');
      if (el) {
        const upd = () => { el.textContent = fmtDur(Date.now() - db.session.startedAt); };
        upd();
        clockTimer = setInterval(upd, 1000);
      }
      const cur = document.querySelector('.ag-btn.current');
      if (cur) {
        const grid = cur.closest('.answer-grid');
        if (grid && grid.scrollHeight > grid.clientHeight) {
          const top = cur.offsetTop - grid.offsetTop;
          if (top < grid.scrollTop || top > grid.scrollTop + grid.clientHeight - 44) {
            grid.scrollTop = Math.max(0, top - grid.clientHeight / 2);
          }
        }
      }
    }
    if (keepScroll != null) {
      const y = keepScroll; keepScroll = null;
      window.scrollTo(0, y);
    }
  }

  /* ---------------- 事件 ---------------- */
  function closeModal() {
    if (ui.modal && ui.modal.type === 'import') {
      if (ui.import && ui.import.loading) return;
      ui.import = null;
    }
    ui.modal = null; render();
  }
  function handleAction(action, el) {
    const s = db.session;
    switch (action) {
      case 'nav': {
        const v = el.dataset.view;
        if (v === 'home' || v === 'wrong' || v === 'fav') {
          if (ui.view === 'quiz' && s) { /* 保留会话，可随时继续 */ }
          ui.view = v; ui.modal = null; ui.sheetOpen = false; persistAndRender(); window.scrollTo(0, 0);
        }
        break;
      }
      case 'copy-lan': {
        const url = LAN_URLS[0] || '';
        if (!url) { toast('没有检测到可用的局域网地址'); break; }
        const done = () => toast('已复制手机访问地址（HTTPS）：' + url);
        if (navigator.clipboard && window.isSecureContext) {
          navigator.clipboard.writeText(url).then(done).catch(() => { if (fallbackCopy(url)) done(); else toast('复制失败，请手动选择地址复制'); });
        } else if (fallbackCopy(url)) done();
        else toast('复制失败，请手动选择地址复制');
        break;
      }
      case 'check-bank': {
        syncFromServer(false).then(changed => {
          if (changed) toast('题库已更新');
          else toast(ALL.length ? '题库已是最新' : '还没有题库，请点击「导入题库」登录后导入');
        });
        break;
      }
      case 'open-import': openImport(); break;
      case 'import-login': doImportLogin(); break;
      case 'import-export': doImportExport(); break;
      case 'import-pdf': doImportPdf(); break;
      case 'import-logout': doImportLogout(); break;
      case 'import-refresh-captcha': {
        const st = ui.import;
        if (st && !st.loading) { st.captcha = ''; st.error = ''; st.captchaTs = Date.now(); render(); }
        break;
      }
      case 'imp-toggle-type': {
        const st = ui.import; if (!st || st.loading) break;
        const pid = String(el.dataset.pid), cid = String(el.dataset.cid), tid = String(el.dataset.tid);
        const cur = impSel(st, pid, cid).map(String);
        const i = cur.indexOf(tid);
        if (i >= 0) cur.splice(i, 1); else cur.push(tid);
        impSetSel(st, pid, cid, cur); impSyncDom();
        break;
      }
      case 'imp-toggle-chapter': {
        const st = ui.import; if (!st || st.loading) break;
        const p = (st.practices || []).find(x => String(x.id) === String(el.dataset.pid)); if (!p) break;
        impSetSel(st, p.id, el.dataset.cid, el.checked ? (p.types || []).map(t => String(t.id)) : []);
        impSyncDom();
        break;
      }
      case 'imp-toggle-practice': {
        const st = ui.import; if (!st || st.loading) break;
        const p = (st.practices || []).find(x => String(x.id) === String(el.dataset.pid)); if (!p) break;
        const ids = el.checked ? (p.types || []).map(t => String(t.id)) : [];
        (p.chapters || []).forEach(c => impSetSel(st, p.id, c.id, ids));
        impSyncDom();
        break;
      }
      case 'pick': {
        const pid = String(el.dataset.pid), kind = el.dataset.kind, val = el.dataset.val;
        const pick = Object.assign({ cid: 'all', type: 'all' }, db.picks[pid]);
        pick[kind] = val;
        db.picks[pid] = pick;
        persistAndRender();
        break;
      }
      case 'start': startPractice(el.dataset.pid, false); break;
      case 'start-random': startPractice(el.dataset.pid, true); break;
      case 'export-practice-pdf': {
        const pid = String(el.dataset.pid);
        const p = PMAP.get(pid);
        if (!p) break;
        const pick = Object.assign({ cid: 'all', type: 'all' }, db.picks[pid]);
        const cid = pick.cid || 'all', type = pick.type || 'all';
        if (!filterQs(pid, cid, type).length) { toast('当前筛选下没有题目'); break; }
        exportLocalPdf({ practiceId: pid, chapterId: cid, type }, titleOfPractice(pid, cid, type) + '.pdf');
        break;
      }
      case 'export-all-pdf':
        if (!ALL.length) { toast('题库还是空的，请先导入题库'); break; }
        exportLocalPdf({ practiceId: 'all', chapterId: 'all', type: 'all' }, '融智云考题库-全部.pdf');
        break;
      case 'quiz-pdf': {
        if (!s) break;
        exportLocalPdf({ ids: s.qids, title: s.title }, (s.title || '本次练习') + '.pdf');
        break;
      }
      case 'resume': if (s) { ui.view = 'quiz'; ui.modal = null; keepScroll = null; persistAndRender(); window.scrollTo(0, 0); } break;
      case 'again-last': {
        const l = db.last;
        if (!l) break;
        const qs = filterQs(l.pid, l.cid, l.type);
        if (!qs.length) { toast('没有找到题目'); break; }
        startSession(qs.map(q => q.id), {
          title: titleOfPractice(l.pid, l.cid, l.type).split(' · ')[0],
          sub: `${l.cid === 'all' ? '全部章节' : ((PMAP.get(String(l.pid)).chapters.find(c => String(c.id) === l.cid) || {}).name || '')} · ${l.type === 'all' ? '全部题型' : l.type} · 共 ${qs.length} 题`,
          mode: l.mode, shuffle: l.mode === 'random', source: l,
        });
        break;
      }
      case 'back-home': ui.view = 'home'; ui.modal = null; ui.sheetOpen = false; persistAndRender(); window.scrollTo(0, 0); break;
      case 'opt': {
        if (!s) break;
        const q = QMAP.get(String(s.qids[s.index]));
        if (q) answerSingle(q, parseInt(el.dataset.idx, 10));
        break;
      }
      case 'opt-multi': {
        if (!s) break;
        const q = QMAP.get(String(s.qids[s.index]));
        if (q) toggleMulti(q, parseInt(el.dataset.idx, 10));
        break;
      }
      case 'submit-multi': {
        if (!s) break;
        const q = QMAP.get(String(s.qids[s.index]));
        if (q) submitMulti(q);
        break;
      }
      case 'next': if (s) goTo(s.index + 1); break;
      case 'prev': if (s) goTo(s.index - 1); break;
      case 'jump': if (s) goTo(parseInt(el.dataset.idx, 10)); break;
      case 'redo': redoQuestion(el.dataset.qid); break;
      case 'reveal': {
        if (!s) break;
        const q = QMAP.get(String(s.qids[s.index])) || QMAP.get(String(el.dataset.qid));
        if (q) revealAnswer(q);
        break;
      }
      case 'assess': {
        const q = QMAP.get(String(el.dataset.qid)); if (!q) break;
        assess(q, el.dataset.val);
        break;
      }
      case 'toggle-fav': toggleFav(el.dataset.qid); break;
      case 'end-session': endSession(true); break;
      case 'open-sheet': ui.sheetOpen = true; render(); break;
      case 'close-sheet': ui.sheetOpen = false; render(); break;
      case 'sheet-mask': if (el === el.target) { ui.sheetOpen = false; render(); } break;
      case 'modal-mask': if (el === el.target) { closeModal(); } break;
      case 'modal-close': closeModal(); break;
      case 'summary-continue': ui.modal = null; render(); break;
      case 'summary-home': finishToHome(); break;
      case 'summary-redo': redoWrongOfSession(); break;
      case 'confirm-reset': ui.modal = { type: 'confirm-reset' }; render(); break;
      case 'do-reset': {
        const keepPicks = db.picks; db = defaultDB(); db.picks = keepPicks;
        ui.modal = null; ui.view = 'home'; save(); render(); toast('已清除本地进度');
        break;
      }
      case 'wrong-redo-all': {
        const ids = wrongIds();
        if (ids.length) startSession(ids, { title: '错题重做', sub: `错题本全部题目 · 共 ${ids.length} 题`, mode: 'wrong' });
        break;
      }
      case 'wrong-redo-one': {
        const ids = wrongIds(); const idx = ids.indexOf(String(el.dataset.qid));
        if (ids.length) startSession(ids, { title: '错题重做', sub: `错题本全部题目 · 共 ${ids.length} 题`, mode: 'wrong', index: Math.max(0, idx) });
        break;
      }
      case 'wrong-remove': {
        const id = String(el.dataset.qid); delete db.records[id];
        persistAndRender(); toast('已移出错题本');
        break;
      }
      case 'wrong-clear': ui.modal = { type: 'confirm-clear-wrong' }; render(); break;
      case 'do-clear-wrong': {
        wrongIds().forEach(id => delete db.records[id]);
        ui.modal = null; persistAndRender(); toast('错题本已清空');
        break;
      }
      case 'fav-practice': {
        const ids = favIds();
        if (ids.length) startSession(ids, { title: '收藏练习', sub: `收藏夹全部题目 · 共 ${ids.length} 题`, mode: 'fav' });
        break;
      }
      case 'fav-open-one': {
        const ids = favIds(); const idx = ids.indexOf(String(el.dataset.qid));
        if (ids.length) startSession(ids, { title: '收藏练习', sub: `收藏夹全部题目 · 共 ${ids.length} 题`, mode: 'fav', index: Math.max(0, idx) });
        break;
      }
      case 'fav-remove': {
        const id = String(el.dataset.qid); const i = db.favorites.indexOf(id);
        if (i >= 0) db.favorites.splice(i, 1);
        persistAndRender(); toast('已取消收藏');
        break;
      }
      default: break;
    }
  }

  app.addEventListener('click', e => {
    const el = e.target.closest('[data-action]');
    if (!el) return;
    if (el.tagName === 'A') e.preventDefault();
    if (el.disabled) return;
    handleAction(el.dataset.action, el);
  });

  app.addEventListener('input', e => {
    const t = e.target;
    if (t && t.matches && t.matches('[data-import-field]')) {
      if (ui.import) ui.import[t.dataset.importField] = t.value;
      return;
    }
    if (t && t.matches && t.matches('textarea[data-draft]')) {
      const id = String(t.dataset.draft);
      db.drafts[id] = t.value;
      const cnt = document.getElementById('draftCount');
      if (cnt) cnt.textContent = t.value.length + ' 字';
      saveSoon();
    }
  });

  document.addEventListener('keydown', e => {
    if (ui.modal && ui.modal.type === 'import') {
      const st = ui.import;
      if (e.key === 'Escape' && st && !st.loading) { closeModal(); return; }
      if (e.key === 'Enter' && st && !st.loading && st.step === 'login' && e.target && e.target.matches && e.target.matches('[data-import-field]')) {
        e.preventDefault(); doImportLogin();
      }
      return;
    }
    if (ui.view !== 'quiz' || ui.modal || ui.sheetOpen || !db.session) return;
    const tag = (e.target && e.target.tagName || '').toLowerCase();
    if (tag === 'textarea' || tag === 'input') return;
    if (e.ctrlKey || e.metaKey || e.altKey) return;
    const s = db.session;
    const q = QMAP.get(String(s.qids[s.index])); if (!q) return;
    if (e.key === 'ArrowLeft') { e.preventDefault(); goTo(s.index - 1); return; }
    if (e.key === 'ArrowRight' || e.key === 'Enter') {
      if (e.key === 'Enter' && e.target && e.target.tagName === 'BUTTON') return;
      e.preventDefault(); goTo(s.index + 1); return;
    }
    if (q.options && q.options.length) {
      const k = e.key.toLowerCase();
      let idx = -1;
      if (/^[a-f]$/.test(k)) idx = k.charCodeAt(0) - 97;
      else if (/^[1-6]$/.test(k)) idx = parseInt(k, 10) - 1;
      if (idx >= 0 && idx < q.options.length) {
        e.preventDefault();
        if (isMulti(q)) toggleMulti(q, idx); else answerSingle(q, idx);
      }
    }
  });

  /* ---------------- 服务端题库同步 ---------------- */
  function dataSigOf(d) {
    const m = (d && d.meta) || {};
    return `${((d && d.practices) || []).length}:${((d && d.questions) || []).length}:${m.generatedAt || ''}`;
  }
  async function syncFromServer(showToastOnChange) {
    try {
      const res = await fetch('/api/quiz', { cache: 'no-store' });
      if (!res.ok) return false;
      const data = await res.json();
      if (!data || !Array.isArray(data.questions)) return false;
      const sig = dataSigOf(data);
      if (sig === dataSig) return false;
      dataSig = sig;
      applyData(data);
      if (ui.view !== 'quiz') {
        render();
        if (showToastOnChange) toast('题库已更新');
      } else {
        pendingRefresh = true;
        if (!pendingToastShown) { pendingToastShown = true; toast('题库已更新，返回题库后自动加载'); }
      }
      return true;
    } catch (e) { return false; }
  }
  async function pollStatus() {
    try {
      const res = await fetch('/api/status', { cache: 'no-store' });
      if (!res.ok) return;
      const st = await res.json();
      const rev = st && st.rev ? String(st.rev) : '';
      if (rev && rev !== statusRev) {
        statusRev = rev;
        if (ui.view === 'quiz') {
          pendingRefresh = true;
          if (!pendingToastShown) { pendingToastShown = true; toast('题库已更新，返回题库后自动加载'); }
        } else {
          await syncFromServer(true);
        }
      } else if (pendingRefresh && ui.view !== 'quiz') {
        pendingRefresh = false; pendingToastShown = false;
        await syncFromServer(true);
      }
    } catch (e) { /* file:// 离线模式忽略 */ }
  }

  /* ---------------- 启动 ---------------- */
  (async function boot() {
    applyData(window.QUIZ_DATA || { questions: [], practices: [] });
    dataSig = dataSigOf(DATA);
    await loadLanInfo();
    render();
    try {
      const res = await fetch('/api/status', { cache: 'no-store' });
      if (res.ok) {
        const st = await res.json();
        statusRev = st && st.rev ? String(st.rev) : '';
      }
    } catch (e) { /* 离线模式 */ }
    await syncFromServer(false);
    setInterval(pollStatus, 4000);
  })();
})();
