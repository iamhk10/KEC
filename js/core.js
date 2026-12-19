/* ==========================================================================
   KEC — core logic (pure, no DOM)
   Works in the browser (window.KEC) and in Node (module.exports) for tests.
   ========================================================================== */
(function (root) {
  'use strict';

  const APP = 'KEC';
  const VERSION = 1;
  const STORE_KEY = 'kec.db.v1';
  const ACCENTS = ['ink', 'maroon', 'forest', 'saffron', 'plum'];
  const STATUSES = ['P', 'A', 'C', 'D'];
  const SUBJECT_COLORS = ['#c0392b', '#2e86c1', '#27ae60', '#d68910', '#8e44ad', '#16a085', '#d35400', '#34495e', '#c2185b', '#6d4c41'];
  const MAX_SUBJECTS = 60;
  const DAY_NAMES = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
  const DAY_SHORT = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

  /* ---------- tiny utils ---------- */
  const pad = (n) => String(n).padStart(2, '0');
  const uid = () => Math.random().toString(36).slice(2, 8) + Date.now().toString(36).slice(-4);
  const clamp = (n, a, b) => Math.min(b, Math.max(a, n));
  const isObj = (o) => !!o && typeof o === 'object' && !Array.isArray(o);
  const str = (v, max) => (typeof v === 'string' ? v.trim().slice(0, max || 80) : '');
  const clone = (o) => JSON.parse(JSON.stringify(o));

  /* ---------- dates (all local, 'YYYY-MM-DD') ---------- */
  function ymd(d) {
    d = d || new Date();
    return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate());
  }
  function parse(s) {
    const p = String(s).split('-').map(Number);
    return new Date(p[0], p[1] - 1, p[2]);
  }
  function isYmd(s) {
    return typeof s === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(s) && ymd(parse(s)) === s;
  }
  function addDays(s, n) {
    const d = parse(s);
    d.setDate(d.getDate() + n);
    return ymd(d);
  }
  const dow = (s) => parse(s).getDay();
  const diffDays = (a, b) => Math.round((parse(b) - parse(a)) / 864e5);

  /* ---------- time ('HH:MM') ---------- */
  function toMin(t) {
    const m = /^(\d{1,2}):(\d{2})$/.exec(t || '');
    if (!m) return NaN;
    const v = +m[1] * 60 + +m[2];
    return +m[1] < 24 && +m[2] < 60 ? v : NaN;
  }
  const isTime = (t) => !isNaN(toMin(t));
  function fromMin(m) {
    m = ((m % 1440) + 1440) % 1440;
    return pad(Math.floor(m / 60)) + ':' + pad(m % 60);
  }
  function fmtTime(t, h24) {
    if (!isTime(t)) return '';
    if (h24) return t.length === 4 ? '0' + t : t;
    const m = toMin(t);
    const h = Math.floor(m / 60);
    return (h % 12 || 12) + ':' + pad(m % 60) + ' ' + (h < 12 ? 'AM' : 'PM');
  }
  function fmtPct(p) {
    if (p == null || isNaN(p)) return '—';
    const v = Math.floor(p * 10 + 1e-9) / 10; // truncate, never round up across a threshold
    return (Number.isInteger(v) ? String(v) : v.toFixed(1)) + '%';
  }

  /* ---------- blank / defaults ---------- */
  function defaultSettings() {
    return {
      theme: 'light',
      accent: 'ink',
      target: 75,
      lunch: { on: true, start: '13:00', end: '13:45' },
      days: [1, 2, 3, 4, 5, 6],
      semStart: '',
      semEnd: '',
      periodLen: 50,
      dutyCounts: true,
      h24: false,
      anim: true,
      haptics: true,
      name: '',
      lastBackup: 0,
      created: Date.now(),
    };
  }
  function blank() {
    const tt = {};
    for (let i = 0; i < 7; i++) tt[i] = [];
    return { app: APP, v: VERSION, settings: defaultSettings(), subjects: [], timetable: tt, records: {} };
  }

  /* ---------- sanitize: turns ANY input into a valid db ---------- */
  function sanitize(raw) {
    const db = blank();
    if (!isObj(raw)) return db;
    const d = db.settings;
    const s = isObj(raw.settings) ? raw.settings : {};

    d.theme = s.theme === 'amoled' ? 'amoled' : 'light';
    d.accent = ACCENTS.indexOf(s.accent) >= 0 ? s.accent : d.accent;
    const tg = Math.round(Number(s.target));
    d.target = isFinite(tg) && tg >= 1 ? clamp(tg, 1, 100) : 75;
    if (isObj(s.lunch)) {
      d.lunch.on = s.lunch.on !== false;
      if (isTime(s.lunch.start)) d.lunch.start = s.lunch.start;
      if (isTime(s.lunch.end)) d.lunch.end = s.lunch.end;
      if (toMin(d.lunch.end) <= toMin(d.lunch.start)) {
        d.lunch.start = '13:00';
        d.lunch.end = '13:45';
      }
    }
    if (Array.isArray(s.days)) {
      const ds = s.days.map(Number).filter((n) => Number.isInteger(n) && n >= 0 && n <= 6);
      const uniq = ds.filter((n, i) => ds.indexOf(n) === i).sort((a, b) => a - b);
      if (uniq.length) d.days = uniq;
    }
    d.semStart = isYmd(s.semStart) ? s.semStart : '';
    d.semEnd = isYmd(s.semEnd) ? s.semEnd : '';
    if (d.semStart && d.semEnd && d.semEnd < d.semStart) d.semEnd = '';
    const pl = Math.round(Number(s.periodLen));
    d.periodLen = isFinite(pl) ? clamp(pl, 20, 180) : 50;
    d.dutyCounts = s.dutyCounts !== false;
    d.h24 = s.h24 === true;
    d.anim = s.anim !== false;
    d.haptics = s.haptics !== false;
    d.name = str(s.name, 40);
    d.lastBackup = Number(s.lastBackup) > 0 ? Number(s.lastBackup) : 0;
    d.created = Number(s.created) > 0 ? Number(s.created) : Date.now();

    // subjects
    const seen = {};
    (Array.isArray(raw.subjects) ? raw.subjects : []).forEach((x) => {
      if (!isObj(x) || db.subjects.length >= MAX_SUBJECTS) return;
      const name = str(x.name, 50);
      if (!name) return;
      let id = str(x.id, 40) || uid();
      if (seen[id]) id = uid();
      seen[id] = 1;
      const tgt = Math.round(Number(x.target));
      let ba = Math.max(0, Math.floor(Number(x.baseAtt)) || 0);
      let bt = Math.max(0, Math.floor(Number(x.baseTot)) || 0);
      if (ba > bt) ba = bt;
      db.subjects.push({
        id,
        name,
        code: str(x.code, 14),
        teacher: str(x.teacher, 40),
        color: /^#[0-9a-f]{6}$/i.test(x.color || '') ? x.color : SUBJECT_COLORS[db.subjects.length % SUBJECT_COLORS.length],
        target: isFinite(tgt) && tgt >= 1 ? clamp(tgt, 1, 100) : null,
        baseAtt: ba,
        baseTot: bt,
      });
    });

    // timetable
    const entryIds = {};
    for (let i = 0; i < 7; i++) {
      const arr = isObj(raw.timetable) && Array.isArray(raw.timetable[i]) ? raw.timetable[i] : [];
      arr.forEach((e) => {
        if (!isObj(e) || !seen[e.sid] || !isTime(e.start) || !isTime(e.end)) return;
        if (toMin(e.end) <= toMin(e.start)) return;
        let id = str(e.id, 40) || uid();
        if (entryIds[id]) id = uid();
        entryIds[id] = 1;
        db.timetable[i].push({ id, sid: e.sid, start: e.start, end: e.end, room: str(e.room, 20), w: weight(e) });
      });
      db.timetable[i].sort((a, b) => toMin(a.start) - toMin(b.start));
    }

    // records
    if (isObj(raw.records)) {
      Object.keys(raw.records).forEach((date) => {
        if (!isYmd(date) || !isObj(raw.records[date])) return;
        const r = raw.records[date];
        const rec = { slots: {}, extras: [], note: str(r.note, 300), holiday: '' };
        if (typeof r.holiday === 'string') rec.holiday = str(r.holiday, 60) || '';
        else if (r.holiday === true) rec.holiday = 'Holiday';
        if (isObj(r.slots)) {
          Object.keys(r.slots).forEach((k) => {
            const it = r.slots[k];
            if (!isObj(it) || !seen[it.sid] || k.length > 40) return;
            if (it.st !== '' && STATUSES.indexOf(it.st) < 0) return;
            rec.slots[k] = { sid: it.sid, st: it.st, w: weight(it), start: isTime(it.start) ? it.start : '', end: isTime(it.end) ? it.end : '' };
          });
        }
        if (Array.isArray(r.extras)) {
          r.extras.forEach((it) => {
            if (!isObj(it) || !seen[it.sid] || STATUSES.indexOf(it.st) < 0) return;
            rec.extras.push({
              id: str(it.id, 40) || uid(),
              sid: it.sid,
              st: it.st,
              w: weight(it),
              start: isTime(it.start) ? it.start : '',
              end: isTime(it.end) ? it.end : '',
            });
          });
        }
        if (rec.holiday || rec.note || Object.keys(rec.slots).length || rec.extras.length) db.records[date] = rec;
      });
    }
    return db;
  }

  function weight(x) {
    const w = Math.floor(Number(x && x.w));
    return w >= 1 && w <= 6 ? w : 1;
  }

  /* ---------- ensure/prune records ---------- */
  function ensureRec(db, date) {
    if (!db.records[date]) db.records[date] = { slots: {}, extras: [], note: '', holiday: '' };
    return db.records[date];
  }
  function prune(db, date) {
    const r = db.records[date];
    if (r && !r.holiday && !r.note && !Object.keys(r.slots).length && !r.extras.length) delete db.records[date];
  }

  /* ---------- stats ---------- */
  function targetOf(db, s) {
    return s && s.target ? s.target : db.settings.target;
  }

  function forEachItem(db, cb) {
    Object.keys(db.records).forEach((date) => {
      const rec = db.records[date];
      if (!rec.holiday) Object.keys(rec.slots).forEach((k) => cb(date, rec.slots[k]));
      rec.extras.forEach((e) => cb(date, e));
    });
  }

  function applyItem(t, it, dutyCounts) {
    if (!it.st) return; // pending swap: not marked yet
    const w = weight(it);
    t[it.st] += w;
    if (it.st === 'P') { t.att += w; t.tot += w; }
    else if (it.st === 'A') { t.tot += w; }
    else if (it.st === 'D' && dutyCounts) { t.att += w; t.tot += w; }
  }

  function tally(db) {
    const out = {};
    db.subjects.forEach((s) => { out[s.id] = { att: s.baseAtt || 0, tot: s.baseTot || 0, P: 0, A: 0, C: 0, D: 0 }; });
    forEachItem(db, (date, it) => {
      const t = out[it.sid];
      if (t) applyItem(t, it, db.settings.dutyCounts);
    });
    return out;
  }

  /* Bunk / recovery maths. All integer arithmetic, target is an integer 1..100. */
  function advice(att, tot, t) {
    if (!tot) return { state: 'none', bunk: 0, need: 0 };
    if (att * 100 >= t * tot) {
      const bunk = Math.floor((100 * att - t * tot) / t);
      return { state: bunk >= 1 ? 'safe' : 'edge', bunk, need: 0 };
    }
    const need = t >= 100 ? Infinity : Math.ceil((t * tot - 100 * att) / (100 - t));
    return { state: 'low', bunk: 0, need };
  }

  function mk(x, target) {
    const a = advice(x.att, x.tot, target);
    return Object.assign({}, x, { pct: x.tot ? (x.att / x.tot) * 100 : null, target }, a);
  }

  function summary(db) {
    const t = tally(db);
    const per = {};
    let att = 0, tot = 0, P = 0, A = 0, C = 0, D = 0;
    db.subjects.forEach((s) => {
      per[s.id] = mk(t[s.id], targetOf(db, s));
      att += t[s.id].att; tot += t[s.id].tot;
      P += t[s.id].P; A += t[s.id].A; C += t[s.id].C; D += t[s.id].D;
    });
    return { per, overall: mk({ att, tot, P, A, C, D }, db.settings.target) };
  }

  /* what-if: attend `attend` more classes, miss `miss` more classes */
  function whatIf(att, tot, attend, miss) {
    const a = att + attend;
    const t = tot + attend + miss;
    return t ? (a / t) * 100 : null;
  }

  /* running % of one subject over time (for the sparkline) */
  function history(db, sid) {
    const s = db.subjects.find((x) => x.id === sid);
    if (!s) return [];
    const acc = { att: s.baseAtt || 0, tot: s.baseTot || 0, P: 0, A: 0, C: 0, D: 0 };
    const out = [];
    Object.keys(db.records).sort().forEach((date) => {
      const rec = db.records[date];
      const before = acc.tot;
      const items = [];
      if (!rec.holiday) Object.keys(rec.slots).forEach((k) => items.push(rec.slots[k]));
      rec.extras.forEach((e) => items.push(e));
      items.forEach((it) => { if (it.sid === sid) applyItem(acc, it, db.settings.dutyCounts); });
      if (acc.tot !== before) out.push({ date, att: acc.att, tot: acc.tot, pct: (acc.att / acc.tot) * 100 });
    });
    return out;
  }

  /* ---------- a day, as the Today screen needs it ---------- */
  function isWorking(db, date) {
    return db.settings.days.indexOf(dow(date)) >= 0;
  }

  function dayPlan(db, date) {
    const rec = db.records[date] || { slots: {}, extras: [], note: '', holiday: '' };
    const items = [];
    const working = isWorking(db, date);
    const used = {};
    if (working) {
      db.timetable[dow(date)].forEach((e) => {
        const r = rec.slots[e.id];
        used[e.id] = 1;
        items.push({
          key: e.id, kind: 'slot', sid: r ? r.sid : e.sid, origSid: e.sid,
          start: e.start, end: e.end, room: e.room, w: r ? weight(r) : weight(e),
          st: r && r.st ? r.st : null, swapped: !!(r && r.sid !== e.sid),
        });
      });
    }
    // records whose timetable entry no longer exists (or day got switched off) stay visible
    Object.keys(rec.slots).forEach((k) => {
      if (used[k]) return;
      const r = rec.slots[k];
      items.push({
        key: k, kind: 'slot', sid: r.sid, origSid: r.sid, start: r.start, end: r.end, room: '',
        w: weight(r), st: r.st || null, swapped: false, orphan: true,
      });
    });
    rec.extras.forEach((e) => {
      items.push({ key: e.id, kind: 'extra', sid: e.sid, origSid: e.sid, start: e.start, end: e.end, room: '', w: weight(e), st: e.st, swapped: false });
    });
    items.sort((a, b) => {
      const x = isTime(a.start) ? toMin(a.start) : 9999;
      const y = isTime(b.start) ? toMin(b.start) : 9999;
      return x - y;
    });
    return { date, working, holiday: rec.holiday || '', note: rec.note || '', items };
  }

  /* ---------- mutations ---------- */
  function setStatus(db, date, item, st) {
    const rec = ensureRec(db, date);
    if (item.kind === 'extra') {
      const i = rec.extras.findIndex((x) => x.id === item.key);
      if (i >= 0) { if (st) rec.extras[i].st = st; else rec.extras.splice(i, 1); }
    } else if (st) {
      rec.slots[item.key] = { sid: item.sid, st, w: item.w, start: item.start, end: item.end };
    } else if (item.swapped) {
      rec.slots[item.key] = { sid: item.sid, st: '', w: item.w, start: item.start, end: item.end };
    } else {
      delete rec.slots[item.key];
    }
    prune(db, date);
  }

  function markAll(db, date, st) {
    const plan = dayPlan(db, date);
    if (plan.holiday) return 0;
    let n = 0;
    plan.items.forEach((it) => { if (!it.st) { setStatus(db, date, it, st); n++; } });
    return n;
  }

  function swapSlot(db, date, item, newSid) {
    const rec = ensureRec(db, date);
    if (item.kind === 'extra') {
      const e = rec.extras.find((x) => x.id === item.key);
      if (e) e.sid = newSid;
    } else if (newSid === item.origSid && !item.st) {
      delete rec.slots[item.key];
    } else {
      rec.slots[item.key] = { sid: newSid, st: item.st || '', w: item.w, start: item.start, end: item.end };
    }
    prune(db, date);
  }

  function setNote(db, date, note) {
    const rec = ensureRec(db, date);
    rec.note = str(note, 300);
    prune(db, date);
  }
  function setHoliday(db, date, name) {
    const rec = ensureRec(db, date);
    rec.holiday = name ? str(name, 60) || 'Holiday' : '';
    prune(db, date);
  }
  function holidayRange(db, from, to, name, onlyWorking) {
    if (!isYmd(from) || !isYmd(to) || to < from) return 0;
    const n = Math.min(diffDays(from, to) + 1, 200);
    let c = 0;
    for (let i = 0; i < n; i++) {
      const d = addDays(from, i);
      if (onlyWorking && !isWorking(db, d)) continue;
      setHoliday(db, d, name || 'Holiday');
      c++;
    }
    return c;
  }
  function addExtra(db, date, x) {
    const rec = ensureRec(db, date);
    rec.extras.push({
      id: uid(), sid: x.sid, st: STATUSES.indexOf(x.st) >= 0 ? x.st : 'P', w: weight(x),
      start: isTime(x.start) ? x.start : '', end: isTime(x.end) ? x.end : '',
    });
  }

  function nextColor(db) {
    return SUBJECT_COLORS[db.subjects.length % SUBJECT_COLORS.length];
  }
  function addSubject(db, x) {
    if (db.subjects.length >= MAX_SUBJECTS) return null;
    const s = sanitize({ subjects: [Object.assign({ id: uid(), color: nextColor(db) }, x)] }).subjects[0];
    if (!s) return null;
    db.subjects.push(s);
    return s;
  }
  function updateSubject(db, id, x) {
    const i = db.subjects.findIndex((s) => s.id === id);
    if (i < 0) return null;
    const s = sanitize({ subjects: [Object.assign({}, db.subjects[i], x, { id })] }).subjects[0];
    if (!s) return null;
    db.subjects[i] = s;
    return s;
  }
  function deleteSubject(db, id) {
    db.subjects = db.subjects.filter((s) => s.id !== id);
    for (let i = 0; i < 7; i++) db.timetable[i] = db.timetable[i].filter((e) => e.sid !== id);
    Object.keys(db.records).forEach((date) => {
      const rec = db.records[date];
      Object.keys(rec.slots).forEach((k) => { if (rec.slots[k].sid === id) delete rec.slots[k]; });
      rec.extras = rec.extras.filter((e) => e.sid !== id);
      prune(db, date);
    });
  }

  function suggestSlot(db, day) {
    const arr = db.timetable[day] || [];
    const len = db.settings.periodLen;
    let start = arr.length ? toMin(arr[arr.length - 1].end) : 10 * 60;
    const L = db.settings.lunch;
    if (L.on && start >= toMin(L.start) && start < toMin(L.end)) start = toMin(L.end);
    let end = start + len;
    if (L.on && start < toMin(L.start) && end > toMin(L.start)) end = toMin(L.start);
    if (end <= start) end = start + len;
    return { start: fromMin(start), end: fromMin(end) };
  }

  function validateEntry(db, day, e, ignoreId) {
    const warnings = [];
    if (!isTime(e.start) || !isTime(e.end)) return { ok: false, error: 'Time sahi daalo.' };
    if (toMin(e.end) <= toMin(e.start)) return { ok: false, error: 'End time, start se baad hona chahiye.' };
    const s = toMin(e.start), en = toMin(e.end);
    (db.timetable[day] || []).forEach((o) => {
      if (o.id === ignoreId) return;
      if (s < toMin(o.end) && en > toMin(o.start)) {
        const sub = db.subjects.find((x) => x.id === o.sid);
        warnings.push('Overlap: ' + (sub ? sub.name : 'class') + ' (' + o.start + '–' + o.end + ')');
      }
    });
    const L = db.settings.lunch;
    if (L.on && s < toMin(L.end) && en > toMin(L.start)) warnings.push('Lunch break ke saath overlap');
    return { ok: true, warnings };
  }

  function addEntry(db, day, e) {
    const entry = { id: uid(), sid: e.sid, start: e.start, end: e.end, room: str(e.room, 20), w: weight(e) };
    db.timetable[day].push(entry);
    db.timetable[day].sort((a, b) => toMin(a.start) - toMin(b.start));
    return entry;
  }
  function updateEntry(db, day, id, e) {
    const i = db.timetable[day].findIndex((x) => x.id === id);
    if (i < 0) return;
    db.timetable[day][i] = { id, sid: e.sid, start: e.start, end: e.end, room: str(e.room, 20), w: weight(e) };
    db.timetable[day].sort((a, b) => toMin(a.start) - toMin(b.start));
  }
  function deleteEntry(db, day, id) {
    db.timetable[day] = db.timetable[day].filter((x) => x.id !== id);
  }
  function copyDay(db, from, to) {
    db.timetable[to] = db.timetable[from].map((e) => Object.assign({}, e, { id: uid() }));
  }

  /* ---------- semester projection ---------- */
  function remaining(db, from, sid) {
    const end = db.settings.semEnd;
    if (!isYmd(end) || !isYmd(from)) return null;
    if (from > end) return 0;
    const days = Math.min(diffDays(from, end) + 1, 600);
    let n = 0;
    for (let i = 0; i < days; i++) {
      const d = addDays(from, i);
      const rec = db.records[d];
      if (rec && rec.holiday) continue;
      if (!isWorking(db, d)) continue;
      db.timetable[dow(d)].forEach((e) => {
        if (rec && rec.slots[e.id]) return;
        if (!sid || e.sid === sid) n += weight(e);
      });
    }
    return n;
  }

  function projection(db, sid, from) {
    const rem = remaining(db, from, sid);
    if (rem === null) return null;
    const sum = summary(db);
    const st = sid ? sum.per[sid] : sum.overall;
    if (!st) return null;
    const A = st.att, T = st.tot, t = st.target;
    const total = T + rem;
    const maxMiss = Math.floor((100 * (A + rem) - t * total) / 100);
    return {
      rem,
      finalIfAll: total ? ((A + rem) / total) * 100 : null,
      finalIfNone: total ? (A / total) * 100 : null,
      reachable: maxMiss >= 0,
      canMiss: clamp(maxMiss, 0, rem),
      mustAttend: rem - clamp(maxMiss, 0, rem),
      target: t,
    };
  }

  /* ---------- bunk planner for a date ---------- */
  function plannerFor(db, date) {
    const plan = dayPlan(db, date);
    const sum = summary(db);
    const rows = {};
    if (!plan.holiday) {
      plan.items.forEach((it) => {
        if (it.st) return;
        if (!rows[it.sid]) rows[it.sid] = 0;
        rows[it.sid] += it.w;
      });
    }
    const out = Object.keys(rows).map((sid) => {
      const st = sum.per[sid];
      const n = rows[sid];
      const afterMiss = whatIf(st.att, st.tot, 0, n);
      const afterAttend = whatIf(st.att, st.tot, n, 0);
      return { sid, n, before: st.pct, afterMiss, afterAttend, target: st.target, ok: st.att * 100 >= st.target * (st.tot + n) };
    });
    // overall if every unmarked class that day is skipped
    const o = sum.overall;
    const n = out.reduce((a, r) => a + r.n, 0);
    const overallAfter = whatIf(o.att, o.tot, 0, n);
    return { plan, rows: out, classes: n, overallAfter, allSafe: out.every((r) => r.ok) };
  }

  /* ---------- calendar & streak ---------- */
  function dayCounts(db, date) {
    const rec = db.records[date];
    const out = { P: 0, A: 0, C: 0, holiday: false, any: false };
    if (!rec) return out;
    if (rec.holiday) { out.holiday = true; return out; }
    const items = Object.keys(rec.slots).map((k) => rec.slots[k]).concat(rec.extras);
    items.forEach((it) => {
      if (!it.st) return;
      const w = weight(it);
      if (it.st === 'P' || (it.st === 'D' && db.settings.dutyCounts)) out.P += w;
      else if (it.st === 'A') out.A += w;
      else out.C += w;
    });
    out.any = out.P + out.A + out.C > 0;
    return out;
  }
  function dayStatus(db, date) {
    const rec = db.records[date];
    if (!rec) return null;
    const c = dayCounts(db, date);
    if (c.holiday) return 'holiday';
    if (c.P + c.A === 0) return c.C ? 'cancelled' : rec.note ? 'note' : null;
    if (c.A === 0) return 'full';
    if (c.P === 0) return 'none';
    return 'part';
  }
  function streak(db, today) {
    let n = 0;
    for (let i = 0; i < 400; i++) {
      const d = addDays(today, -i);
      const c = dayCounts(db, d);
      if (c.holiday || c.P + c.A === 0) continue;
      if (c.A > 0) break;
      n++;
    }
    return n;
  }
  function rangeStats(db, from, to) {
    let P = 0, A = 0;
    Object.keys(db.records).forEach((d) => {
      if (d < from || d > to) return;
      const c = dayCounts(db, d);
      P += c.P; A += c.A;
    });
    return { P, A, tot: P + A, pct: P + A ? (P / (P + A)) * 100 : null };
  }

  /* ---------- backup / import ---------- */
  function exportBackup(db) {
    return JSON.stringify({ app: APP, v: VERSION, exportedAt: new Date().toISOString(), data: db }, null, 1);
  }

  function counts(db) {
    let marks = 0;
    Object.keys(db.records).forEach((d) => { marks += Object.keys(db.records[d].slots).length + db.records[d].extras.length; });
    let entries = 0;
    for (let i = 0; i < 7; i++) entries += db.timetable[i].length;
    return { subjects: db.subjects.length, entries, days: Object.keys(db.records).length, marks };
  }

  function parseImport(text) {
    let j;
    try { j = JSON.parse(text); } catch (e) { return { ok: false, error: 'File/text valid JSON nahi hai.' }; }
    if (!isObj(j)) return { ok: false, error: 'Backup ka format galat hai.' };
    const src = isObj(j.data) ? j.data : j;
    const looksRight = Array.isArray(src.subjects) || isObj(src.timetable) || isObj(src.records);
    if (!looksRight || (j.app && j.app !== APP)) return { ok: false, error: 'Ye KEC ka backup nahi lagta.' };
    const db = sanitize(src);
    return { ok: true, db, counts: counts(db), newer: Number(j.v) > VERSION };
  }

  function merge(base, inc) {
    const out = clone(base);
    const ids = {};
    out.subjects.forEach((s) => { ids[s.id] = 1; });
    inc.subjects.forEach((s) => {
      const i = out.subjects.findIndex((x) => x.id === s.id);
      if (i >= 0) out.subjects[i] = clone(s);
      else if (out.subjects.length < MAX_SUBJECTS) out.subjects.push(clone(s));
    });
    for (let d = 0; d < 7; d++) {
      inc.timetable[d].forEach((e) => {
        if (!out.subjects.some((s) => s.id === e.sid)) return;
        const i = out.timetable[d].findIndex((x) => x.id === e.id);
        if (i >= 0) out.timetable[d][i] = clone(e);
        else out.timetable[d].push(clone(e));
      });
      out.timetable[d].sort((a, b) => toMin(a.start) - toMin(b.start));
    }
    Object.keys(inc.records).forEach((date) => {
      const r = inc.records[date];
      const rec = ensureRec(out, date);
      Object.keys(r.slots).forEach((k) => {
        if (out.subjects.some((s) => s.id === r.slots[k].sid)) rec.slots[k] = clone(r.slots[k]);
      });
      r.extras.forEach((e) => {
        if (!out.subjects.some((s) => s.id === e.sid)) return;
        const i = rec.extras.findIndex((x) => x.id === e.id);
        if (i >= 0) rec.extras[i] = clone(e); else rec.extras.push(clone(e));
      });
      if (r.note) rec.note = r.note;
      if (r.holiday) rec.holiday = r.holiday;
      prune(out, date);
    });
    return out;
  }

  function csvCell(v) {
    v = String(v == null ? '' : v);
    return /[",\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
  }
  function toCSV(db) {
    const rows = [['Date', 'Day', 'Start', 'End', 'Subject', 'Code', 'Status', 'Classes']];
    const label = { P: 'Present', A: 'Absent', C: 'Cancelled', D: 'Duty/Medical leave' };
    Object.keys(db.records).sort().forEach((date) => {
      const rec = db.records[date];
      if (rec.holiday) { rows.push([date, DAY_SHORT[dow(date)], '', '', '', '', 'Holiday: ' + rec.holiday, '']); return; }
      const items = Object.keys(rec.slots).map((k) => rec.slots[k]).concat(rec.extras);
      items.sort((a, b) => (toMin(a.start) || 0) - (toMin(b.start) || 0));
      items.forEach((it) => {
        if (!it.st) return;
        const s = db.subjects.find((x) => x.id === it.sid);
        rows.push([date, DAY_SHORT[dow(date)], it.start, it.end, s ? s.name : '', s ? s.code : '', label[it.st], weight(it)]);
      });
    });
    return rows.map((r) => r.map(csvCell).join(',')).join('\n');
  }

  /* ---------- sample data (so a new user can try the app) ---------- */
  function sampleData(today) {
    const db = blank();
    const names = [
      ['Engineering Mathematics', 'MA101'], ['Engineering Physics', 'PH101'], ['Basic Electrical Engg', 'EE101'],
      ['Programming in C', 'CS101'], ['Communication Skills', 'HS101'], ['Physics Lab', 'PH191'],
    ];
    names.forEach((n) => addSubject(db, { name: n[0], code: n[1] }));
    const S = db.subjects;
    const plan = {
      1: [0, 1, 2, 3], 2: [1, 0, 3, 4], 3: [2, 3, 0, 1], 4: [4, 2, 1, 0], 5: [3, 0, 2, 4], 6: [5, 5],
    };
    Object.keys(plan).forEach((d) => {
      let t = 10 * 60;
      plan[d].forEach((si) => {
        if (t === 13 * 60) t = 13 * 60 + 45;
        const lab = si === 5;
        const len = lab ? 90 : 50;
        addEntry(db, +d, { sid: S[si].id, start: fromMin(t), end: fromMin(t + len), room: lab ? 'Lab 2' : 'R-' + (100 + ((si * 7) % 9)), w: lab ? 2 : 1 });
        t += len;
      });
    });
    let seed = 7;
    const rnd = () => { seed = (seed * 9301 + 49297) % 233280; return seed / 233280; };
    for (let i = 24; i >= 1; i--) {
      const date = addDays(today, -i);
      if (!isWorking(db, date)) continue;
      if (i === 17 || i === 16) { setHoliday(db, date, 'Fest break'); continue; }
      dayPlan(db, date).items.forEach((it) => {
        const r = rnd();
        setStatus(db, date, it, r < 0.78 ? 'P' : r < 0.95 ? 'A' : 'C');
      });
    }
    db.settings.semStart = addDays(today, -40);
    db.settings.semEnd = addDays(today, 70);
    db.subjects[1].baseAtt = 6; db.subjects[1].baseTot = 10;
    return db;
  }

  const api = {
    APP, VERSION, STORE_KEY, ACCENTS, STATUSES, SUBJECT_COLORS, MAX_SUBJECTS, DAY_NAMES, DAY_SHORT,
    uid, clamp, clone, pad,
    ymd, parse, isYmd, addDays, dow, diffDays,
    toMin, fromMin, isTime, fmtTime, fmtPct,
    blank, sanitize, defaultSettings,
    tally, summary, advice, whatIf, history, targetOf,
    dayPlan, isWorking, setStatus, markAll, swapSlot, setNote, setHoliday, holidayRange, addExtra,
    addSubject, updateSubject, deleteSubject, nextColor,
    suggestSlot, validateEntry, addEntry, updateEntry, deleteEntry, copyDay,
    remaining, projection, plannerFor,
    dayCounts, dayStatus, streak, rangeStats,
    exportBackup, parseImport, merge, counts, toCSV, sampleData,
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  else root.KEC = api;
})(typeof window !== 'undefined' ? window : globalThis);
