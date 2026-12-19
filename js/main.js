/* ==========================================================================
   KEC — app shell: state, persistence, routing, backup/import, PWA
   ========================================================================== */
(function (root) {
  'use strict';
  const K = root.KEC;
  const U = root.UI;
  const h = U.h;
  const $ = (s) => document.querySelector(s);

  const TABS = [
    { id: 'today', label: 'Today', icon: 'today', title: 'Today' },
    { id: 'tt', label: 'Timetable', icon: 'table', title: 'Timetable' },
    { id: 'stats', label: 'Stats', icon: 'stats', title: 'Subjects' },
    { id: 'calc', label: 'Calc', icon: 'calc', title: 'Bunk & recovery' },
    { id: 'more', label: 'More', icon: 'more', title: 'More' },
  ];

  const App = {
    DEV: 'ΣTΣЯПITY',
    db: null,
    tab: 'today',
    todayStr: K.ymd(),
    curJSON: '',
    prevJSON: null,
    installEvt: null,
    S: {
      date: K.ymd(), ttDay: new Date().getDay() || 1, statsView: 'subjects',
      calMonth: K.ymd().slice(0, 7), calcMode: 'live', calcSid: 'all', calcTarget: null,
      manual: { att: '', tot: '', target: 75 }, plannerDate: '', pulse: null, nudgeOff: false,
    },

    /* ---------- persistence ---------- */
    load() {
      let raw = null;
      try { raw = localStorage.getItem(K.STORE_KEY); } catch (e) { /* storage blocked */ }
      if (!raw) return K.blank();
      try { return K.sanitize(JSON.parse(raw)); } catch (e) {
        try { localStorage.setItem('kec.corrupt.' + Date.now(), raw); } catch (_) { /* ignore */ }
        setTimeout(() => U.toast('Saved data padhne mein dikkat aayi — purani copy alag rakh di gayi hai.', { ms: 6000 }), 600);
        return K.blank();
      }
    },
    persist() {
      clearTimeout(this._t);
      this._t = setTimeout(() => this.flush(), 120);
    },
    flush() {
      clearTimeout(this._t);
      try { localStorage.setItem(K.STORE_KEY, this.curJSON); this._storageErr = false; } catch (e) {
        if (!this._storageErr) { this._storageErr = true; U.toast('Storage full ya blocked hai — abhi backup download kar lo.', { ms: 6000, label: 'Backup', onClick: () => App.doBackup() }); }
      }
    },
    /* small edits (notes, settings): persist but don't touch undo */
    save() {
      this.curJSON = JSON.stringify(this.db);
      this.persist();
    },
    /* data edits: persist, remember the previous state for Undo, re-render */
    commit() {
      this.prevJSON = this.curJSON;
      this.curJSON = JSON.stringify(this.db);
      this.persist();
      this.render();
    },
    snapshot() { /* commit() already keeps the previous state; kept for readability at call sites */ },
    undo() {
      if (!this.prevJSON) return;
      try { this.db = K.sanitize(JSON.parse(this.prevJSON)); } catch (e) { return; }
      this.curJSON = this.prevJSON;
      this.prevJSON = null;
      this.persist();
      this.applyTheme();
      this.render();
    },

    /* ---------- theme ---------- */
    applyTheme() {
      const st = this.db.settings;
      const el = document.documentElement;
      el.dataset.theme = st.theme;
      el.dataset.accent = st.accent;
      el.dataset.anim = st.anim ? 'on' : 'off';
      U.animOn = st.anim && !(root.matchMedia && root.matchMedia('(prefers-reduced-motion: reduce)').matches);
      U.hapticsOn = st.haptics;
      const m = document.querySelector('meta[name=theme-color]');
      if (m) m.setAttribute('content', st.theme === 'amoled' ? '#000000' : '#f5f0e4');
      const t = $('#theme-btn');
      if (t) { t.replaceChildren(U.icon(st.theme === 'amoled' ? 'sun' : 'moon', 20)); t.setAttribute('aria-label', st.theme === 'amoled' ? 'Switch to light theme' : 'Switch to AMOLED theme'); }
    },

    /* ---------- routing / rendering ---------- */
    go(tab, o) {
      o = o || {};
      this.tab = tab;
      if (o.day != null) this.S.ttDay = o.day;
      if (o.mode) this.S.calcMode = o.mode;
      this.render(true);
      window.scrollTo(0, 0);
      if (o.addSubject) root.Views.subjectSheet(null);
      if (o.focus) setTimeout(() => { const el = document.getElementById(o.focus); if (el) el.scrollIntoView({ behavior: U.animOn ? 'smooth' : 'auto', block: 'start' }); }, 60);
    },
    render(anim) {
      const page = $('#page');
      const y = root.scrollY;
      let view;
      try { view = root.Views[this.tab](); } catch (e) {
        console.error(e);
        view = h('div', { class: 'view' }, h('div', { class: 'empty' }, h('h3', null, 'Kuch gadbad ho gayi'), h('p', null, 'Is screen ko dikhane mein error aaya. Data safe hai — backup lekar app reload karo.'), h('button', { class: 'btn', onclick: () => location.reload() }, 'Reload')));
      }
      page.replaceChildren(view);
      if (anim && U.animOn) view.classList.add('enter');
      if (!anim) root.scrollTo(0, y);
      const idx = TABS.findIndex((t) => t.id === this.tab);
      const dock = $('#dock');
      if (dock) {
        dock.style.setProperty('--i', idx);
        dock.querySelectorAll('.tab').forEach((b) => { const on = b.dataset.tab === this.tab; b.classList.toggle('on', on); b.setAttribute('aria-current', on ? 'page' : 'false'); });
      }
      const sub = $('#mast-sub');
      if (sub) sub.textContent = TABS[idx].title;
    },

    /* ---------- backup / import ---------- */
    needsBackupNudge() {
      if (this.S.nudgeOff) return false;
      const c = K.counts(this.db);
      if (c.marks < 5) return false;
      return Date.now() - (this.db.settings.lastBackup || 0) > 7 * 864e5;
    },
    download(name, text, type) {
      const url = URL.createObjectURL(new Blob([text], { type }));
      const a = h('a', { href: url, download: name });
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 3000);
    },
    backupName() { return 'KEC-backup-' + K.ymd() + '.json'; },
    markBackedUp() { this.db.settings.lastBackup = Date.now(); this.save(); if (this.tab === 'more' || this.tab === 'today') this.render(); },
    doBackup() {
      this.download(this.backupName(), K.exportBackup(this.db), 'application/json');
      this.markBackedUp();
      U.toast('Backup download ho gaya');
    },
    async shareBackup() {
      const text = K.exportBackup(this.db);
      try {
        const file = new File([text], this.backupName(), { type: 'application/json' });
        if (navigator.canShare && navigator.canShare({ files: [file] })) { await navigator.share({ files: [file], title: 'KEC backup' }); this.markBackedUp(); return; }
      } catch (e) { if (e && e.name === 'AbortError') return; }
      this.doBackup();
    },
    async copyBackup() {
      const text = K.exportBackup(this.db);
      let ok = false;
      try { await navigator.clipboard.writeText(text); ok = true; } catch (e) {
        const ta = h('textarea', { style: { position: 'fixed', opacity: '0' } }); ta.value = text; document.body.appendChild(ta); ta.select();
        try { ok = document.execCommand('copy'); } catch (_) { ok = false; }
        ta.remove();
      }
      if (ok) { this.markBackedUp(); U.toast('Backup text copy ho gaya'); } else U.toast('Copy nahi ho paya — Download backup try karo');
    },
    exportCSV() {
      this.download('KEC-attendance-' + K.ymd() + '.csv', K.toCSV(this.db), 'text/csv');
      U.toast('CSV download ho gayi');
    },
    importFile(file) {
      if (file.size > 12 * 1024 * 1024) { U.toast('File bahut badi hai (12 MB se zyada)'); return; }
      const rd = new FileReader();
      rd.onload = () => this.importText(String(rd.result));
      rd.onerror = () => U.toast('File padh nahi paya');
      rd.readAsText(file);
    },
    importText(text) {
      const r = K.parseImport(text);
      if (!r.ok) { U.toast(r.error, { ms: 4500 }); return; }
      const c = r.counts;
      if (!c.subjects && !c.entries && !c.marks) { U.toast('Is backup mein koi data nahi hai'); return; }
      let mode = 'replace';
      const body = h('div', { class: 'form' },
        h('div', { class: 'card inset' }, h('small', { class: 'eyebrow' }, 'Backup mein'),
          h('p', null, c.subjects + ' subjects · ' + c.entries + ' timetable entries · ' + c.marks + ' attendance marks (' + c.days + ' din)')),
        r.newer ? h('div', { class: 'banner warn' }, U.icon('alert', 20), h('span', null, h('b', null, 'Naye version ka backup'), h('small', null, 'Kuch cheezein import na ho paayein.'))) : null,
        U.seg([{ v: 'replace', l: 'Replace sab' }, { v: 'merge', l: 'Merge' }], mode, (v) => { mode = v; note.textContent = noteFor(v); }, 'wide'));
      const noteFor = (v) => v === 'replace' ? 'Abhi ka sara data is backup se badal jayega (settings samet).' : 'Backup ka data abhi ke data ke saath judega. Same entries par backup jeetega. Settings abhi wali rahengi.';
      const note = h('p', { class: 'fine' }, noteFor(mode));
      body.appendChild(note);
      const sh = U.sheet({ title: 'Backup import', body, footer: [h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), h('button', { class: 'btn primary', onclick: () => {
        sh.close();
        this.db = mode === 'merge' ? K.merge(this.db, r.db) : r.db;
        this.applyTheme();
        this.commit();
        U.toast('Import ho gaya', { label: 'Undo', onClick: () => this.undo() });
      } }, 'Import karo')] });
    },
    printReport() {
      const db = this.db;
      const sum = K.summary(db);
      const box = $('#print');
      const rows = db.subjects.map((s) => {
        const x = sum.per[s.id];
        return h('tr', null, h('td', null, s.name + (s.code ? ' (' + s.code + ')' : '')), h('td', null, x.att + ' / ' + x.tot), h('td', null, K.fmtPct(x.pct)), h('td', null, x.target + '%'), h('td', null, x.state === 'low' ? 'Below target — attend ' + (x.need === Infinity ? 'n/a' : x.need) + ' in a row' : x.state === 'none' ? '—' : 'Safe bunk ' + x.bunk));
      });
      const o = sum.overall;
      box.replaceChildren(
        h('h1', null, 'KEC — Attendance report'),
        h('p', null, (db.settings.name ? db.settings.name + ' · ' : '') + U.dateLong(K.ymd())),
        h('table', null, h('thead', null, h('tr', null, ['Subject', 'Attended / Total', '%', 'Target', 'Status'].map((t) => h('th', null, t)))), h('tbody', null, rows),
          h('tfoot', null, h('tr', null, h('td', null, 'Overall'), h('td', null, o.att + ' / ' + o.tot), h('td', null, K.fmtPct(o.pct)), h('td', null, o.target + '%'), h('td', null, '')))),
        h('p', { class: 'fine' }, 'Generated by KEC — unofficial personal record.'));
      setTimeout(() => root.print(), 80);
    },
    async install() {
      if (!this.installEvt) return;
      this.installEvt.prompt();
      try { await this.installEvt.userChoice; } catch (e) { /* ignore */ }
      this.installEvt = null;
      if (this.tab === 'more') this.render();
    },
  };
  root.App = App;

  /* ---------- boot ---------- */
  function boot() {
    App.db = App.load();
    App.curJSON = JSON.stringify(App.db);
    App.applyTheme();

    const dock = $('#dock');
    dock.appendChild(h('i', { class: 'ind', 'aria-hidden': 'true' }, h('b', null)));
    TABS.forEach((t) => dock.appendChild(h('button', { class: 'tab', 'data-tab': t.id, onclick: () => { if (App.tab === t.id) { root.scrollTo({ top: 0, behavior: U.animOn ? 'smooth' : 'auto' }); return; } U.haptic(8); App.go(t.id); } },
      U.icon(t.icon, 22), h('span', null, t.label))));

    $('#theme-btn').addEventListener('click', () => {
      const st = App.db.settings;
      st.theme = st.theme === 'amoled' ? 'light' : 'amoled';
      App.applyTheme();
      App.save();
      if (App.tab === 'more') App.render();
    });

    App.render(true);

    /* keep "today" correct across midnight / long-open tabs */
    const tick = () => {
      const now = K.ymd();
      if (now !== App.todayStr) {
        if (App.S.date === App.todayStr) App.S.date = now;
        App.todayStr = now;
        App.render();
      }
    };
    setInterval(tick, 30000);
    document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') tick(); else App.flush(); });
    root.addEventListener('pagehide', () => App.flush());

    /* another tab changed the data */
    root.addEventListener('storage', (e) => {
      if (e.key !== K.STORE_KEY || !e.newValue || e.newValue === App.curJSON) return;
      try { App.db = K.sanitize(JSON.parse(e.newValue)); App.curJSON = e.newValue; App.prevJSON = null; App.applyTheme(); App.render(); } catch (err) { /* ignore */ }
    });

    /* ask the browser not to evict our data */
    document.addEventListener('pointerdown', function once() {
      document.removeEventListener('pointerdown', once);
      if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(() => {});
    });

    root.addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); App.installEvt = e; if (App.tab === 'more') App.render(); });
    root.addEventListener('appinstalled', () => { App.installEvt = null; U.toast('KEC install ho gaya'); });

    if ('serviceWorker' in navigator && /^https?:$/.test(location.protocol)) {
      navigator.serviceWorker.register('sw.js').catch(() => {});
    }
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot); else boot();
})(window);
