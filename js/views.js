/* ==========================================================================
   KEC — screens. Every view is a function returning a DOM node.
   ========================================================================== */
(function (root) {
  'use strict';
  const K = root.KEC;
  const U = root.UI;
  const h = U.h;
  const ic = U.icon;
  const Views = {};

  const STATUS_LABEL = { P: 'Present', A: 'Absent', C: 'Cancelled', D: 'Duty leave' };
  const ST_ICON = { P: 'check', A: 'x', C: 'ban', D: 'duty' };

  const plural = (n, a, b) => n + ' ' + (n === 1 ? a : b || a + 's');
  const A = () => root.App;

  /* ----- shared bits ----- */
  function sectionTitle(text, right) {
    return h('div', { class: 'sec-title' }, h('span', null, text), right || null);
  }
  function emptyState(title, text, actions) {
    return h('div', { class: 'empty' }, h('div', { class: 'empty-mark' }, ic('book', 34)), h('h3', null, title), h('p', null, text), actions ? h('div', { class: 'row-actions' }, actions) : null);
  }
  function subjectOf(id) {
    return A().db.subjects.find((s) => s.id === id);
  }
  function adviceText(st) {
    if (st.state === 'none') return 'Abhi koi class count nahi hui';
    if (st.state === 'safe') return 'Safe bunk: ' + plural(st.bunk, 'class', 'classes');
    if (st.state === 'edge') return 'Target pe ho — ek bhi miss mat karo';
    if (st.need === Infinity) return 'Target 100% hai — ab recover nahi ho sakta';
    return 'Recover: lagataar ' + plural(st.need, 'class', 'classes') + ' attend karo';
  }
  function adviceChip(st) {
    const cls = st.state === 'safe' ? 'ok' : st.state === 'edge' ? 'warn' : st.state === 'low' ? 'bad' : '';
    return h('span', { class: 'chip ' + cls }, adviceText(st));
  }
  function timeRange(s, e) {
    const h24 = A().db.settings.h24;
    if (!K.isTime(s)) return '';
    return K.fmtTime(s, h24) + (K.isTime(e) ? ' – ' + K.fmtTime(e, h24) : '');
  }

  /* ======================================================================
     TODAY
     ====================================================================== */
  Views.today = function () {
    const app = A();
    const db = app.db;
    const S = app.S;
    const root_ = h('div', { class: 'view today' });
    if (!db.subjects.length) return onboarding(root_);

    const sum = K.summary(db);
    const o = sum.overall;
    const todayStr = app.todayStr;

    /* hero: overall dial */
    const wk = K.rangeStats(db, K.addDays(todayStr, -6), todayStr);
    const streak = K.streak(db, todayStr);
    root_.appendChild(h('section', { class: 'card hero' },
      U.ring(o.pct, { size: 132, stroke: 11, target: o.target, caption: o.tot ? o.att + ' / ' + o.tot : 'no data' }),
      h('div', { class: 'hero-text' },
        h('small', { class: 'eyebrow' }, db.settings.name ? 'Hi ' + db.settings.name.split(' ')[0] + ' · overall' : 'Overall attendance'),
        h('h2', null, o.pct == null ? 'Shuru karte hain' : adviceText(o)),
        h('div', { class: 'chips' },
          h('span', { class: 'chip' }, ic('target', 14), 'Target ' + o.target + '%'),
          streak > 1 ? h('span', { class: 'chip ok' }, ic('flame', 14), streak + ' day streak') : null,
          wk.tot ? h('span', { class: 'chip' }, 'Week ' + K.fmtPct(wk.pct)) : null))));

    /* alerts */
    const low = db.subjects.filter((s) => sum.per[s.id].state === 'low');
    if (low.length) {
      root_.appendChild(h('button', { class: 'banner bad', onclick: () => app.go('stats') },
        ic('alert', 20), h('span', null, h('b', null, plural(low.length, 'subject') + ' target se neeche'), h('small', null, low.slice(0, 3).map((s) => s.name).join(', ') + (low.length > 3 ? '…' : ''))), ic('right', 18)));
    }
    if (app.needsBackupNudge()) {
      root_.appendChild(h('div', { class: 'banner info' }, ic('download', 20),
        h('span', null, h('b', null, 'Backup le lo'), h('small', null, 'Data sirf is device mein hai. Browser data clear hua to chala jayega.')),
        h('button', { class: 'btn small', onclick: () => app.doBackup() }, 'Backup'),
        h('button', { class: 'icon-btn', 'aria-label': 'Dismiss', onclick: () => { app.S.nudgeOff = true; app.render(); } }, ic('x', 16))));
    }

    /* week strip */
    root_.appendChild(weekStrip());

    /* the register for the chosen day */
    root_.appendChild(dayRegister());
    return root_;
  };

  function onboarding(wrap) {
    const app = A();
    wrap.appendChild(h('section', { class: 'card welcome' },
      h('div', { class: 'seal' }, 'K'),
      h('h2', null, 'KEC mein swagat hai'),
      h('p', null, 'Katihar Engineering College ke students ka apna attendance register. Login nahi, server nahi — sab kuch tumhare phone mein.'),
      h('ol', { class: 'steps' },
        h('li', null, h('b', null, 'Subjects add karo'), h('small', null, 'Naam, code aur target %')),
        h('li', null, h('b', null, 'Timetable banao'), h('small', null, 'Har din ki classes ka time')),
        h('li', null, h('b', null, 'Lunch set karo'), h('small', null, 'Timetable tab mein')),
        h('li', null, h('b', null, 'Roz mark karo'), h('small', null, 'Present / Absent / Cancelled'))),
      h('div', { class: 'row-actions' },
        h('button', { class: 'btn primary', onclick: () => app.go('stats', { addSubject: true }) }, ic('plus', 18), 'Pehla subject add karo'),
        h('button', { class: 'btn ghost', onclick: () => confirmSample() }, 'Sample data se try karo'))));
    wrap.appendChild(h('p', { class: 'fine center' }, 'Pehle se backup hai? More → Backup & restore se import karo.'));
    return wrap;
  }
  async function confirmSample() {
    const app = A();
    const ok = await U.confirmBox({ title: 'Sample data load karein?', msg: 'Demo subjects, timetable aur kuch attendance bhar jayegi. Baad mein More → Reset se hata sakte ho.', ok: 'Load sample' });
    if (!ok) return;
    app.db = K.sampleData(app.todayStr);
    app.commit();
    U.toast('Sample data loaded');
  }

  function weekStrip() {
    const app = A();
    const S = app.S;
    const db = app.db;
    const d = K.parse(S.date);
    const monday = K.addDays(S.date, -((d.getDay() + 6) % 7));
    const strip = h('div', { class: 'strip' });
    for (let i = 0; i < 7; i++) {
      const date = K.addDays(monday, i);
      const st = K.dayStatus(db, date);
      const working = K.isWorking(db, date);
      const dd = K.parse(date);
      strip.appendChild(h('button', {
        class: 'day' + (date === S.date ? ' sel' : '') + (date === app.todayStr ? ' today' : '') + (working ? '' : ' off'),
        'aria-label': U.dateLong(date), 'aria-pressed': date === S.date ? 'true' : 'false',
        onclick: () => { S.date = date; app.render(); },
      }, h('small', null, K.DAY_SHORT[dd.getDay()]), h('b', null, dd.getDate()), h('i', { class: 'dot ' + (st || '') })));
    }
    const picker = h('input', { type: 'date', class: 'date-hidden', value: S.date, 'aria-label': 'Pick a date', onchange: (e) => { if (K.isYmd(e.target.value)) { S.date = e.target.value; app.render(); } } });
    return h('div', { class: 'strip-wrap' },
      h('button', { class: 'icon-btn', 'aria-label': 'Previous week', onclick: () => { S.date = K.addDays(S.date, -7); app.render(); } }, ic('left', 18)),
      strip,
      h('button', { class: 'icon-btn', 'aria-label': 'Next week', onclick: () => { S.date = K.addDays(S.date, 7); app.render(); } }, ic('right', 18)),
      h('label', { class: 'icon-btn pick', 'aria-label': 'Jump to date' }, ic('cal', 18), picker));
  }

  function dayRegister() {
    const app = A();
    const S = app.S;
    const db = app.db;
    const date = S.date;
    const plan = K.dayPlan(db, date);
    const isFuture = date > app.todayStr;
    const sec = h('section', { class: 'register' });

    sec.appendChild(h('div', { class: 'day-head' },
      h('div', null, h('h2', null, U.dateLong(date)),
        h('div', { class: 'chips' },
          date === app.todayStr ? h('span', { class: 'chip acc' }, 'Today') : null,
          isFuture ? h('span', { class: 'chip' }, 'Upcoming') : null,
          !plan.working ? h('span', { class: 'chip' }, 'Weekly off') : null,
          plan.holiday ? h('span', { class: 'chip warn' }, 'Holiday') : null)),
      date !== app.todayStr ? h('button', { class: 'btn small ghost', onclick: () => { S.date = app.todayStr; app.render(); } }, 'Aaj') : null));

    if (plan.holiday) {
      sec.appendChild(h('div', { class: 'banner warn' }, ic('sun', 20),
        h('span', null, h('b', null, plan.holiday), h('small', null, 'Aaj ki classes attendance mein count nahi hongi.')),
        h('button', { class: 'btn small', onclick: () => { K.setHoliday(db, date, ''); app.commit(); } }, 'Holiday hatao')));
    } else if (!plan.items.length) {
      sec.appendChild(emptyState(plan.working ? 'Aaj koi class nahi' : 'Aaj chhutti hai', plan.working ? 'Is din ka timetable khaali hai. Timetable tab mein classes add karo, ya extra class daalo.' : 'Ye din working days mein nahi hai. Koi extra class hui ho to add kar sakte ho.',
        [h('button', { class: 'btn', onclick: () => extraSheet(date) }, ic('plus', 16), 'Extra class'), plan.working ? h('button', { class: 'btn ghost', onclick: () => app.go('tt', { day: K.dow(date) }) }, 'Timetable kholo') : null]));
    } else {
      const sum = K.summary(db);
      const list = h('div', { class: 'cls-list' });
      const L = db.settings.lunch;
      let lunchDone = !(L.on && plan.working);
      plan.items.forEach((it, idx) => {
        if (!lunchDone && K.isTime(it.start) && K.toMin(it.start) >= K.toMin(L.start)) { list.appendChild(lunchBand()); lunchDone = true; }
        list.appendChild(classRow(it, idx, sum, isFuture));
      });
      if (!lunchDone && K.isTime(plan.items[plan.items.length - 1].end) && K.toMin(plan.items[plan.items.length - 1].end) <= K.toMin(L.start)) { /* lunch is after the last class: no band */ }
      attachSwipe(list);
      sec.appendChild(list);
    }

    /* quick actions */
    const unmarked = plan.items.filter((i) => !i.st).length;
    const acts = h('div', { class: 'quick' });
    if (unmarked && !plan.holiday && !isFuture) acts.appendChild(h('button', { class: 'btn', onclick: () => { const n = K.markAll(db, date, 'P'); U.haptic(18); S.pulse = 'all'; app.commit(); U.toast(plural(n, 'class') + ' present mark hui', { label: 'Undo', onClick: () => app.undo() }); } }, ic('check', 16), 'Sab present'));
    acts.appendChild(h('button', { class: 'btn', onclick: () => extraSheet(date) }, ic('plus', 16), 'Extra class'));
    if (!plan.holiday) acts.appendChild(h('button', { class: 'btn', onclick: () => holidaySheet(date) }, ic('sun', 16), 'Holiday'));
    acts.appendChild(h('button', { class: 'btn', onclick: () => { app.S.plannerDate = date; app.go('calc', { mode: 'plan' }); } }, ic('calc', 16), 'Bunk planner'));
    sec.appendChild(acts);

    /* note */
    const note = h('textarea', { class: 'note', rows: 2, maxlength: 300, placeholder: 'Is din ka note (assignment, test, kuch bhi)…', 'aria-label': 'Day note' });
    note.value = plan.note;
    note.addEventListener('change', () => { K.setNote(db, date, note.value); app.save(); });
    sec.appendChild(h('div', { class: 'note-wrap' }, h('span', { class: 'lbl' }, 'Note'), note));
    return sec;
  }

  function lunchBand() {
    const L = A().db.settings.lunch;
    return h('div', { class: 'lunch-band' }, ic('lunch', 16), h('span', null, 'Lunch break'), h('i', null), h('small', null, timeRange(L.start, L.end)));
  }

  function attachSwipe(el) {
    const app = A();
    let x0 = null, y0 = 0;
    el.addEventListener('touchstart', (e) => { x0 = e.touches[0].clientX; y0 = e.touches[0].clientY; }, { passive: true });
    el.addEventListener('touchend', (e) => {
      if (x0 == null) return;
      const dx = e.changedTouches[0].clientX - x0, dy = e.changedTouches[0].clientY - y0;
      x0 = null;
      if (Math.abs(dx) > 80 && Math.abs(dy) < 45) { app.S.date = K.addDays(app.S.date, dx < 0 ? 1 : -1); app.render(true); }
    }, { passive: true });
  }

  function classRow(it, idx, sum, isFuture) {
    const app = A();
    const db = app.db;
    const date = app.S.date;
    const sub = subjectOf(it.sid);
    const st = sum.per[it.sid];
    const stamps = h('div', { class: 'stamps' });
    ['P', 'A', 'C'].forEach((code) => {
      const disabled = isFuture && code !== 'C';
      const on = it.st === code;
      const b = h('button', {
        class: 'stamp ' + code + (on ? ' on' : '') + (on && app.S.pulse === it.key + code ? ' pop' : ''), disabled,
        'aria-pressed': on ? 'true' : 'false', title: disabled ? 'Class hone ke baad mark karna' : STATUS_LABEL[code],
        onclick: () => mark(it, on ? null : code),
      }, ic(ST_ICON[code], 16), h('span', null, code === 'C' ? 'Cancel' : STATUS_LABEL[code]));
      stamps.appendChild(b);
    });
    stamps.appendChild(h('button', { class: 'stamp more' + (it.st === 'D' ? ' on D' : ''), 'aria-label': 'More options', onclick: () => classMenu(it) }, it.st === 'D' ? ic('duty', 16) : ic('dots', 18)));

    let hint = null;
    if (st) {
      if (!it.st && st.tot + st.att >= 0 && !isFuture) {
        const miss = K.whatIf(st.att, st.tot, 0, it.w);
        const att = K.whatIf(st.att, st.tot, it.w, 0);
        const bad = miss != null && st.att * 100 < st.target * (st.tot + it.w);
        hint = h('p', { class: 'hint-line' }, 'Miss → ', h('b', { class: bad ? 'bad' : 'ok' }, K.fmtPct(miss)), '  ·  Attend → ', h('b', null, K.fmtPct(att)));
      } else {
        hint = h('p', { class: 'hint-line' }, 'Ab ', h('b', null, K.fmtPct(st.pct)), ' · ', adviceText(st).replace('Safe bunk: ', 'safe bunk '));
      }
    }

    return h('article', { class: 'cls' + (it.st ? ' st-' + it.st : '') + (it.orphan ? ' orphan' : ''), style: { '--c': sub ? sub.color : 'var(--ink3)', '--i': idx } },
      h('div', { class: 'cls-time' }, h('b', null, K.isTime(it.start) ? K.fmtTime(it.start, db.settings.h24).replace(' ', '\u00a0') : 'Extra'), K.isTime(it.end) ? h('small', null, '→ ' + K.fmtTime(it.end, db.settings.h24)) : null),
      h('div', { class: 'cls-main' },
        h('h3', null, sub ? sub.name : 'Deleted subject'),
        h('div', { class: 'chips tiny' },
          sub && sub.code ? h('span', { class: 'chip' }, sub.code) : null,
          it.room ? h('span', { class: 'chip' }, it.room) : null,
          it.w > 1 ? h('span', { class: 'chip acc' }, '×' + it.w + ' classes') : null,
          it.swapped ? h('span', { class: 'chip warn' }, 'Substitute') : null,
          it.kind === 'extra' ? h('span', { class: 'chip acc' }, 'Extra') : null,
          it.orphan ? h('span', { class: 'chip' }, 'Removed from timetable') : null,
          it.st === 'D' ? h('span', { class: 'chip' }, db.settings.dutyCounts ? 'Duty leave · present count' : 'Duty leave · not counted') : null),
        stamps, hint));
  }

  function mark(it, st) {
    const app = A();
    K.setStatus(app.db, app.S.date, it, st);
    app.S.pulse = st ? it.key + st : null;
    U.haptic(st ? 14 : 8);
    app.commit();
    app.S.pulse = null;
  }

  function classMenu(it) {
    const app = A();
    const db = app.db;
    const date = app.S.date;
    const isFuture = date > app.todayStr;
    const sub = subjectOf(it.sid);
    const go = (fn) => () => { sh.close(); fn(); };
    const opt = (iconName, title, sub_, fn, cls) => h('button', { class: 'menu-item ' + (cls || ''), onclick: go(fn) }, ic(iconName, 20), h('span', null, h('b', null, title), sub_ ? h('small', null, sub_) : null));
    const body = h('div', { class: 'menu' });
    if (!isFuture) body.appendChild(opt('duty', it.st === 'D' ? 'Duty/Medical leave hatao' : 'Duty / Medical leave', db.settings.dutyCounts ? 'Present ki tarah count hoga (More → rules mein badal sakte ho)' : 'Attendance se bahar rakha jayega', () => mark(it, it.st === 'D' ? null : 'D')));
    body.appendChild(opt('swap', 'Substitute subject', 'Aaj is slot mein koi aur subject hua', () => swapSheet(it)));
    if (it.st) body.appendChild(opt('undo', 'Mark clear karo', 'Wapas unmarked', () => mark(it, null)));
    if (it.kind === 'extra') body.appendChild(opt('trash', 'Extra class delete', '', () => { K.setStatus(db, date, it, null); app.commit(); }, 'danger'));
    if (it.orphan) body.appendChild(opt('trash', 'Ye record hatao', 'Timetable se hata di gayi class ka purana mark', () => { K.setStatus(db, date, it, null); app.commit(); }, 'danger'));
    const sh = U.sheet({ title: sub ? sub.name : 'Class', size: 'sm', body });
  }

  function swapSheet(it) {
    const app = A();
    const db = app.db;
    const date = app.S.date;
    const body = h('div', { class: 'menu' }, db.subjects.map((s) => h('button', {
      class: 'menu-item' + (s.id === it.sid ? ' on' : ''), onclick: () => { sh.close(); K.swapSlot(db, date, it, s.id); app.commit(); },
    }, h('i', { class: 'dot-c', style: { '--c': s.color } }), h('span', null, h('b', null, s.name), s.code ? h('small', null, s.code) : null), s.id === it.sid ? ic('check', 18) : null)));
    const sh = U.sheet({ title: 'Is slot mein kaunsa subject hua?', body });
  }

  function extraSheet(date) {
    const app = A();
    const db = app.db;
    if (!db.subjects.length) { U.toast('Pehle subject add karo'); return; }
    let st = date > app.todayStr ? 'C' : 'P';
    const sel = h('select', null, db.subjects.map((s) => h('option', { value: s.id }, s.name)));
    const t1 = h('input', { type: 'time', value: '16:00' });
    const t2 = h('input', { type: 'time', value: '16:50' });
    const w = h('select', null, [1, 2, 3].map((n) => h('option', { value: n }, n === 1 ? '1 class' : n + ' classes (lab / double)')));
    const stSeg = U.seg([{ v: 'P', l: 'Present' }, { v: 'A', l: 'Absent' }], 'P', (v) => { st = v; });
    const body = h('div', { class: 'form' },
      h('p', { class: 'muted' }, 'Timetable ke bahar ki class — makeup, extra ya special lecture.'),
      U.field('Subject', sel),
      h('div', { class: 'grid2' }, U.field('Start', t1), U.field('End', t2)),
      U.field('Counts as', w),
      date > app.todayStr ? null : U.field('Status', stSeg));
    const sh = U.sheet({
      title: 'Extra class · ' + U.dateShort(date), body,
      footer: [h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), h('button', { class: 'btn primary', onclick: () => {
        if (K.toMin(t2.value) <= K.toMin(t1.value)) { U.toast('End time start se baad hona chahiye'); return; }
        K.addExtra(db, date, { sid: sel.value, start: t1.value, end: t2.value, w: +w.value, st: date > app.todayStr ? 'C' : st });
        sh.close(); app.commit();
      } }, 'Add')],
    });
  }

  function holidaySheet(date) {
    const app = A();
    const db = app.db;
    const name = h('input', { type: 'text', maxlength: 60, placeholder: 'e.g. Diwali, Chhath, Mid-sem break' });
    const from = h('input', { type: 'date', value: date || app.todayStr });
    const to = h('input', { type: 'date', value: date || app.todayStr });
    const body = h('div', { class: 'form' },
      U.field('Naam', name),
      h('div', { class: 'grid2' }, U.field('From', from), U.field('To', to)),
      h('p', { class: 'fine' }, 'Holiday ke din ki classes count nahi hoti. Pehle se mark ki hui attendance delete nahi hoti — holiday hatate hi wapas aa jayegi.'));
    const sh = U.sheet({
      title: 'Holiday / break', body,
      footer: [h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), h('button', { class: 'btn primary', onclick: () => {
        if (!K.isYmd(from.value) || !K.isYmd(to.value) || to.value < from.value) { U.toast('Dates sahi daalo'); return; }
        const n = K.holidayRange(db, from.value, to.value, name.value.trim() || 'Holiday', false);
        sh.close(); app.commit(); U.toast(plural(n, 'din') + ' holiday mark hua', { label: 'Undo', onClick: () => app.undo() });
      } }, 'Save')],
    });
  }
  Views.holidaySheet = holidaySheet;

  /* ======================================================================
     TIMETABLE
     ====================================================================== */
  Views.tt = function () {
    const app = A();
    const db = app.db;
    const S = app.S;
    const wrap = h('div', { class: 'view tt' });

    /* timings card */
    const L = db.settings.lunch;
    const ls = h('input', { type: 'time', value: L.start, 'aria-label': 'Lunch start' });
    const le = h('input', { type: 'time', value: L.end, 'aria-label': 'Lunch end' });
    const saveLunch = () => {
      if (!K.isTime(ls.value) || !K.isTime(le.value) || K.toMin(le.value) <= K.toMin(ls.value)) { U.toast('Lunch ka time sahi daalo'); ls.value = L.start; le.value = L.end; return; }
      L.start = ls.value; L.end = le.value; app.commit();
    };
    ls.addEventListener('change', saveLunch); le.addEventListener('change', saveLunch);
    wrap.appendChild(h('section', { class: 'card' },
      sectionTitle('Timings'),
      U.switchRow('Lunch break', 'Timetable mein lunch ka band dikhega', L.on, (v) => { L.on = v; app.commit(); }),
      L.on ? h('div', { class: 'grid2 pad' }, U.field('Lunch start', ls), U.field('Lunch end', le)) : null,
      h('div', { class: 'row-field' }, h('span', null, h('b', null, 'Period length'), h('small', null, 'Naya class add karte waqt auto end-time')),
        U.stepper({ value: db.settings.periodLen, min: 20, max: 180, step: 5, unit: 'min', label: 'Period length', onChange: (v) => { db.settings.periodLen = v; app.save(); } }))));

    if (!db.subjects.length) {
      wrap.appendChild(emptyState('Pehle subjects add karo', 'Timetable subjects se banta hai.', [h('button', { class: 'btn primary', onclick: () => app.go('stats', { addSubject: true }) }, ic('plus', 16), 'Subject add karo')]));
      return wrap;
    }

    /* day selector */
    const days = db.settings.days.slice();
    for (let i = 0; i < 7; i++) if (db.timetable[i].length && days.indexOf(i) < 0) days.push(i);
    days.sort((a, b) => ((a + 6) % 7) - ((b + 6) % 7));
    if (days.indexOf(S.ttDay) < 0) S.ttDay = days[0];
    const dsel = U.seg(days.map((d) => ({ v: d, l: K.DAY_SHORT[d] })), S.ttDay, (v) => { S.ttDay = v; app.render(); }, 'scroll');
    wrap.appendChild(dsel);

    const day = S.ttDay;
    const arr = db.timetable[day];
    wrap.appendChild(h('div', { class: 'tt-head' }, h('h2', null, K.DAY_NAMES[day]), h('span', { class: 'muted' }, plural(arr.length, 'class', 'classes'))));

    if (!arr.length) wrap.appendChild(emptyState('Is din kuch nahi', 'Neeche se class add karo.', null));
    else {
      const list = h('div', { class: 'tt-list' });
      let lunchDone = !L.on;
      arr.forEach((e, idx) => {
        if (!lunchDone && K.toMin(e.start) >= K.toMin(L.start)) { list.appendChild(lunchBand()); lunchDone = true; }
        const sub = subjectOf(e.sid);
        list.appendChild(h('article', { class: 'tt-row', style: { '--c': sub ? sub.color : 'var(--ink3)', '--i': idx } },
          h('div', { class: 'cls-time' }, h('b', null, K.fmtTime(e.start, db.settings.h24).replace(' ', '\u00a0')), h('small', null, '→ ' + K.fmtTime(e.end, db.settings.h24))),
          h('div', { class: 'tt-main' }, h('h3', null, sub ? sub.name : '—'),
            h('div', { class: 'chips tiny' }, sub && sub.code ? h('span', { class: 'chip' }, sub.code) : null, e.room ? h('span', { class: 'chip' }, e.room) : null, e.w > 1 ? h('span', { class: 'chip acc' }, '×' + e.w) : null)),
          h('button', { class: 'icon-btn', 'aria-label': 'Edit class', onclick: () => entrySheet(day, e) }, ic('edit', 18))));
      });
      wrap.appendChild(list);
    }

    wrap.appendChild(h('div', { class: 'quick' },
      h('button', { class: 'btn primary', onclick: () => entrySheet(day, null) }, ic('plus', 16), 'Class add karo'),
      arr.length ? h('button', { class: 'btn', onclick: () => copyDaySheet(day) }, ic('copy', 16), 'Copy day') : null,
      arr.length ? h('button', { class: 'btn danger-o', onclick: async () => { if (await U.confirmBox({ title: K.DAY_NAMES[day] + ' ka timetable saaf?', msg: 'Is din ki saari classes hat jayengi. Purani attendance marks safe rahenge.', ok: 'Saaf karo', danger: true })) { db.timetable[day] = []; app.commit(); } } }, ic('trash', 16), 'Clear day') : null));
    wrap.appendChild(h('p', { class: 'fine center' }, 'Timetable badalne se purani attendance nahi badalti — har mark apna subject aur time yaad rakhta hai.'));
    return wrap;
  };

  function entrySheet(day, e) {
    const app = A();
    const db = app.db;
    const isNew = !e;
    const sug = e || K.suggestSlot(db, day);
    const sel = h('select', null, db.subjects.map((s) => h('option', { value: s.id }, s.name + (s.code ? ' · ' + s.code : ''))));
    sel.value = e ? e.sid : db.subjects[0].id;
    const t1 = h('input', { type: 'time', value: sug.start });
    const t2 = h('input', { type: 'time', value: sug.end });
    const room = h('input', { type: 'text', maxlength: 20, placeholder: 'e.g. R-204 / Lab', value: e ? e.room : '' });
    const w = h('select', null, [1, 2, 3, 4].map((n) => h('option', { value: n }, n === 1 ? '1 class (normal)' : n + ' classes (lab / double)')));
    w.value = e ? e.w : 1;
    let applyDays = [day];
    const dayPick = h('div', { class: 'chips pick' }, db.settings.days.concat([day]).filter((d, i, a) => a.indexOf(d) === i).sort((a, b) => ((a + 6) % 7) - ((b + 6) % 7)).map((d) => {
      const b = h('button', { type: 'button', class: 'chip sel' + (d === day ? ' on' : ''), 'aria-pressed': d === day ? 'true' : 'false', onclick: () => {
        if (d === day) return;
        const i = applyDays.indexOf(d);
        if (i >= 0) applyDays.splice(i, 1); else applyDays.push(d);
        b.classList.toggle('on', i < 0); b.setAttribute('aria-pressed', i < 0 ? 'true' : 'false');
      } }, K.DAY_SHORT[d]);
      return b;
    }));
    const warn = h('div', { class: 'warns', hidden: true });
    let confirmedWarn = false;
    const saveBtn = h('button', { class: 'btn primary', onclick: () => save() }, 'Save');
    t1.addEventListener('input', () => { confirmedWarn = false; saveBtn.textContent = 'Save'; warn.hidden = true; });
    t2.addEventListener('input', () => { confirmedWarn = false; saveBtn.textContent = 'Save'; warn.hidden = true; });

    function save() {
      const ent = { sid: sel.value, start: t1.value, end: t2.value, room: room.value, w: +w.value };
      const warns = [];
      const targets = isNew ? applyDays : [day];
      for (const d of targets) {
        const v = K.validateEntry(db, d, ent, e ? e.id : null);
        if (!v.ok) { U.toast(v.error); return; }
        v.warnings.forEach((x) => warns.push((targets.length > 1 ? K.DAY_SHORT[d] + ': ' : '') + x));
      }
      if (warns.length && !confirmedWarn) {
        warn.hidden = false; warn.innerHTML = '';
        warns.forEach((x) => warn.appendChild(h('div', null, ic('alert', 14), x)));
        confirmedWarn = true; saveBtn.textContent = 'Phir bhi save karo';
        return;
      }
      if (isNew) targets.forEach((d) => K.addEntry(db, d, ent)); else K.updateEntry(db, day, e.id, ent);
      sh.close(); app.commit();
    }
    const body = h('div', { class: 'form' },
      U.field('Subject', sel),
      h('div', { class: 'grid2' }, U.field('Start', t1), U.field('End', t2)),
      h('div', { class: 'grid2' }, U.field('Room (optional)', room), U.field('Counts as', w)),
      isNew ? h('div', { class: 'field' }, h('span', { class: 'lbl' }, 'Aur kin dino pe same class?'), dayPick) : null,
      warn);
    const sh = U.sheet({
      title: isNew ? 'Class add · ' + K.DAY_NAMES[day] : 'Class edit', body,
      footer: [
        !isNew ? h('button', { class: 'btn danger-o', onclick: () => { K.deleteEntry(db, day, e.id); sh.close(); app.commit(); U.toast('Class hata di', { label: 'Undo', onClick: () => app.undo() }); } }, ic('trash', 16)) : null,
        h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), saveBtn],
    });
  }

  function copyDaySheet(from) {
    const app = A();
    const db = app.db;
    const pick = [];
    const body = h('div', { class: 'form' }, h('p', { class: 'muted' }, K.DAY_NAMES[from] + ' ka timetable in dino pe copy hoga (unka purana timetable replace ho jayega):'),
      h('div', { class: 'chips pick' }, [0, 1, 2, 3, 4, 5, 6].filter((d) => d !== from).map((d) => {
        const b = h('button', { type: 'button', class: 'chip sel', onclick: () => { const i = pick.indexOf(d); if (i >= 0) pick.splice(i, 1); else pick.push(d); b.classList.toggle('on', i < 0); } }, K.DAY_SHORT[d]);
        return b;
      })));
    const sh = U.sheet({ title: 'Copy day', size: 'sm', body, footer: [h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), h('button', { class: 'btn primary', onclick: () => {
      if (!pick.length) { U.toast('Koi din chuno'); return; }
      pick.forEach((d) => K.copyDay(db, from, d));
      const add = pick.filter((d) => db.settings.days.indexOf(d) < 0);
      if (add.length) { db.settings.days = db.settings.days.concat(add).sort((a, b) => a - b); }
      sh.close(); app.commit(); U.toast('Copy ho gaya');
    } }, 'Copy')] });
  }

  /* ======================================================================
     STATS (subjects + calendar)
     ====================================================================== */
  Views.stats = function () {
    const app = A();
    const S = app.S;
    const wrap = h('div', { class: 'view stats' });
    wrap.appendChild(U.seg([{ v: 'subjects', l: 'Subjects', i: 'list' }, { v: 'calendar', l: 'Calendar', i: 'cal' }], S.statsView, (v) => { S.statsView = v; app.render(true); }, 'wide'));
    wrap.appendChild(S.statsView === 'calendar' ? calendarView() : subjectsView());
    return wrap;
  };

  function subjectsView() {
    const app = A();
    const db = app.db;
    const sum = K.summary(db);
    const box = h('div', null);
    if (!db.subjects.length) {
      box.appendChild(emptyState('Koi subject nahi', 'Apne subjects add karo — phir timetable aur attendance sab yahin se chalega.', [h('button', { class: 'btn primary', onclick: () => subjectSheet(null) }, ic('plus', 16), 'Subject add karo')]));
      return box;
    }
    const o = sum.overall;
    box.appendChild(h('div', { class: 'card ov' },
      h('div', null, h('small', { class: 'eyebrow' }, 'Overall'), h('h2', { class: 'big' }, K.fmtPct(o.pct)), h('span', { class: 'muted' }, o.att + ' / ' + o.tot + ' classes')),
      h('div', { class: 'ov-side' }, adviceChip(o), h('span', { class: 'chips tiny' }, h('span', { class: 'chip ok' }, 'P ' + o.P), h('span', { class: 'chip bad' }, 'A ' + o.A), h('span', { class: 'chip' }, 'C ' + o.C), o.D ? h('span', { class: 'chip' }, 'D ' + o.D) : null))));
    const list = h('div', { class: 'subj-list' });
    db.subjects.forEach((s, idx) => {
      const st = sum.per[s.id];
      const cls = st.state === 'low' ? 'bad' : st.state === 'edge' ? 'warn' : st.state === 'safe' ? 'ok' : '';
      list.appendChild(h('button', { class: 'subj', style: { '--c': s.color, '--i': idx }, onclick: () => subjectDetail(s.id) },
        h('div', { class: 'subj-top' }, h('i', { class: 'dot-c' }), h('h3', null, s.name), h('span', { class: 'pct ' + cls }, K.fmtPct(st.pct))),
        h('div', { class: 'bar' }, h('i', { class: cls, style: { width: (st.pct || 0) + '%' } }), h('u', { style: { left: st.target + '%' }, title: 'Target ' + st.target + '%' })),
        h('div', { class: 'subj-foot' }, h('span', null, (s.code ? s.code + ' · ' : '') + st.att + ' / ' + st.tot), h('span', { class: 'adv ' + cls }, adviceText(st)))));
    });
    box.appendChild(list);
    box.appendChild(h('div', { class: 'quick' }, h('button', { class: 'btn primary', onclick: () => subjectSheet(null) }, ic('plus', 16), 'Subject add karo')));
    return box;
  }

  function subjectDetail(id) {
    const app = A();
    const db = app.db;
    const s = subjectOf(id);
    if (!s) return;
    const sum = K.summary(db);
    const st = sum.per[id];
    const proj = K.projection(db, id, app.todayStr);
    const hist = K.history(db, id);
    const sp = U.spark(hist, st.target, 300, 84);

    const recent = [];
    Object.keys(db.records).sort().reverse().forEach((date) => {
      const rec = db.records[date];
      if (rec.holiday || recent.length >= 8) return;
      Object.keys(rec.slots).map((k) => rec.slots[k]).concat(rec.extras).forEach((it) => { if (it.sid === id && it.st && recent.length < 8) recent.push({ date, st: it.st }); });
    });

    const body = h('div', { class: 'detail' },
      h('div', { class: 'detail-top' }, U.ring(st.pct, { size: 118, stroke: 10, target: st.target, caption: st.att + '/' + st.tot }),
        h('div', null, h('small', { class: 'eyebrow' }, (s.code ? s.code + ' · ' : '') + (s.teacher || 'Subject')), adviceChip(st),
          h('div', { class: 'chips tiny' }, h('span', { class: 'chip' }, 'Target ' + st.target + '%'), s.baseTot ? h('span', { class: 'chip' }, 'Carry-over ' + s.baseAtt + '/' + s.baseTot) : null))),
      h('div', { class: 'tally' }, ['P', 'A', 'C', 'D'].map((c) => h('div', { class: 'tl ' + c }, h('b', null, st[c]), h('small', null, STATUS_LABEL[c])))),
      proj ? h('div', { class: 'card inset' }, h('small', { class: 'eyebrow' }, 'Semester end tak (' + U.dateShort(db.settings.semEnd) + ')'),
        proj.rem === 0 ? h('p', null, 'Ab koi class baki nahi.') :
          h('p', null, proj.reachable ? ['Baki ', h('b', null, plural(proj.rem, 'class', 'classes')), '. Kam se kam ', h('b', null, proj.mustAttend), ' attend karo, ', h('b', null, plural(proj.canMiss, 'bunk')), ' tak safe.']
            : ['Baki ', h('b', null, plural(proj.rem, 'class', 'classes')), ' sab attend karne par bhi sirf ', h('b', null, K.fmtPct(proj.finalIfAll)), ' ho paoge — target tak nahi pahunchega.'])) :
        h('p', { class: 'fine' }, 'Semester end date set karo (More → Attendance rules) to projection dikhega.'),
      sp ? h('div', null, h('small', { class: 'eyebrow' }, 'Trend'), sp) : null,
      recent.length ? h('div', null, h('small', { class: 'eyebrow' }, 'Recent'), h('div', { class: 'recent' }, recent.map((r) => h('span', { class: 'chip ' + (r.st === 'P' ? 'ok' : r.st === 'A' ? 'bad' : '') }, U.dateShort(r.date) + ' · ' + r.st)))) : null);
    const sh = U.sheet({
      title: s.name, body,
      footer: [h('button', { class: 'btn ghost', onclick: () => { sh.close(); app.S.calcSid = id; app.go('calc', { mode: 'live' }); } }, ic('calc', 16), 'Calculator'), h('button', { class: 'btn primary', onclick: () => { sh.close(); subjectSheet(s); } }, ic('edit', 16), 'Edit')],
    });
  }

  function subjectSheet(s) {
    const app = A();
    const db = app.db;
    const isNew = !s;
    let color = s ? s.color : K.nextColor(db);
    const name = h('input', { type: 'text', maxlength: 50, placeholder: 'e.g. Engineering Mathematics', value: s ? s.name : '' });
    const code = h('input', { type: 'text', maxlength: 14, placeholder: 'e.g. MA101', value: s ? s.code : '' });
    const teacher = h('input', { type: 'text', maxlength: 40, placeholder: 'Optional', value: s ? s.teacher : '' });
    let own = !!(s && s.target);
    const tgt = U.stepper({ value: s && s.target ? s.target : db.settings.target, min: 1, max: 100, step: 5, unit: '%', label: 'Subject target' });
    const tgtRow = h('div', { class: 'row-field', hidden: !own }, h('span', null, h('b', null, 'Is subject ka target')), tgt);
    const ba = h('input', { type: 'number', inputmode: 'numeric', min: 0, value: s ? s.baseAtt : 0 });
    const bt = h('input', { type: 'number', inputmode: 'numeric', min: 0, value: s ? s.baseTot : 0 });
    const body = h('div', { class: 'form' },
      U.field('Subject name', name),
      h('div', { class: 'grid2' }, U.field('Code', code), U.field('Teacher', teacher)),
      h('div', { class: 'field' }, h('span', { class: 'lbl' }, 'Color'), U.swatches(K.SUBJECT_COLORS, color, (c) => { color = c; })),
      U.switchRow('Alag target', 'Global ' + db.settings.target + '% ki jagah is subject ka apna target', own, (v) => { own = v; tgtRow.hidden = !v; }),
      tgtRow,
      h('div', { class: 'card inset' }, h('small', { class: 'eyebrow' }, 'Pehle ki attendance (carry-over)'),
        h('p', { class: 'fine' }, 'App use karne se pehle tak kitni classes hui aur kitni attend ki? Yahan daal do, hisaab sahi rahega.'),
        h('div', { class: 'grid2' }, U.field('Attended', ba), U.field('Total held', bt))));
    const sh = U.sheet({
      title: isNew ? 'Naya subject' : 'Subject edit', body,
      footer: [
        !isNew ? h('button', { class: 'btn danger-o', onclick: async () => {
          const ok = await U.confirmBox({ title: s.name + ' delete?', msg: 'Is subject ki timetable entries aur saari attendance records hamesha ke liye hat jayengi.', ok: 'Delete', danger: true });
          if (ok) { sh.close(); K.deleteSubject(db, s.id); app.commit(); U.toast('Subject delete hua', { label: 'Undo', onClick: () => app.undo() }); }
        } }, ic('trash', 16)) : null,
        h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'),
        h('button', { class: 'btn primary', onclick: () => {
          if (!name.value.trim()) { U.toast('Subject ka naam likho'); name.focus(); return; }
          let a = Math.max(0, Math.floor(+ba.value) || 0), t = Math.max(0, Math.floor(+bt.value) || 0);
          if (a > t) { U.toast('Attended, total se zyada nahi ho sakta'); return; }
          const x = { name: name.value, code: code.value, teacher: teacher.value, color, target: own ? tgt.get() : null, baseAtt: a, baseTot: t };
          if (isNew) { if (!K.addSubject(db, x)) { U.toast('Subject limit poori ho gayi'); return; } } else K.updateSubject(db, s.id, x);
          sh.close(); app.commit();
        } }, 'Save')],
    });
  }
  Views.subjectSheet = subjectSheet;

  function calendarView() {
    const app = A();
    const db = app.db;
    const S = app.S;
    const [y, m] = S.calMonth.split('-').map(Number);
    const first = new Date(y, m - 1, 1);
    const days = new Date(y, m, 0).getDate();
    const lead = (first.getDay() + 6) % 7; // Monday-first
    const grid = h('div', { class: 'cal-grid' }, ['M', 'T', 'W', 'T', 'F', 'S', 'S'].map((d) => h('b', { class: 'wd' }, d)));
    for (let i = 0; i < lead; i++) grid.appendChild(h('span', { class: 'cell empty' }));
    for (let d = 1; d <= days; d++) {
      const date = K.ymd(new Date(y, m - 1, d));
      const st = K.dayStatus(db, date);
      grid.appendChild(h('button', {
        class: 'cell ' + (st || '') + (date === app.todayStr ? ' today' : '') + (K.isWorking(db, date) ? '' : ' off'), 'aria-label': U.dateLong(date) + (st ? ', ' + st : ''),
        onclick: () => { S.date = date; app.go('today'); },
      }, d));
    }
    const prev = () => { const dt = new Date(y, m - 2, 1); S.calMonth = dt.getFullYear() + '-' + K.pad(dt.getMonth() + 1); app.render(); };
    const next = () => { const dt = new Date(y, m, 1); S.calMonth = dt.getFullYear() + '-' + K.pad(dt.getMonth() + 1); app.render(); };
    const from = K.ymd(first), to = K.ymd(new Date(y, m, 0));
    const rs = K.rangeStats(db, from, to);
    return h('div', null,
      h('div', { class: 'cal-head' }, h('button', { class: 'icon-btn', 'aria-label': 'Previous month', onclick: prev }, ic('left', 20)), h('h2', null, U.MONTHS_LONG[m - 1] + ' ' + y), h('button', { class: 'icon-btn', 'aria-label': 'Next month', onclick: next }, ic('right', 20))),
      h('div', { class: 'card' }, grid),
      h('div', { class: 'legend' }, [['full', 'Sab present'], ['part', 'Kuch miss'], ['none', 'Sab absent'], ['holiday', 'Holiday'], ['cancelled', 'Cancelled']].map((x) => h('span', null, h('i', { class: 'dot ' + x[0] }), x[1]))),
      h('div', { class: 'card' }, h('small', { class: 'eyebrow' }, 'Is mahine'), h('p', { class: 'big-line' }, rs.tot ? [h('b', null, K.fmtPct(rs.pct)), ' · ' + rs.P + ' / ' + rs.tot + ' classes attend'] : 'Abhi tak koi class mark nahi hui.')));
  }

  /* ======================================================================
     CALC — safe bunk & recovery
     ====================================================================== */
  Views.calc = function () {
    const app = A();
    const S = app.S;
    const wrap = h('div', { class: 'view calc' });
    wrap.appendChild(U.seg([{ v: 'live', l: 'My data' }, { v: 'manual', l: 'Manual' }, { v: 'plan', l: 'Bunk planner' }], S.calcMode, (v) => { S.calcMode = v; app.render(true); }, 'wide'));
    wrap.appendChild(S.calcMode === 'manual' ? calcManual() : S.calcMode === 'plan' ? calcPlanner() : calcLive());
    return wrap;
  };

  function verdictCard(att, tot, target, label) {
    const a = K.advice(att, tot, target);
    const pct = tot ? (att / tot) * 100 : null;
    const cls = a.state === 'safe' ? 'ok' : a.state === 'edge' ? 'warn' : a.state === 'low' ? 'bad' : '';
    let big, sub;
    if (a.state === 'none') { big = '—'; sub = 'Total classes daalo.'; }
    else if (a.state === 'low') { big = a.need === Infinity ? '∞' : a.need; sub = a.need === Infinity ? 'Target 100% par recover possible nahi.' : 'lagataar class attend karne honge target ' + target + '% tak pahunchne ke liye.'; }
    else if (a.state === 'edge') { big = '0'; sub = 'class bunk kar sakte ho — tum target pe ho.'; }
    else { big = a.bunk; sub = (a.bunk === 1 ? 'class' : 'classes') + ' aur bunk kar sakte ho, phir bhi ' + target + '% se upar.'; }
    const head = a.state === 'low' ? 'Recovery plan' : 'Safe bunk';
    return h('section', { class: 'card verdict ' + cls },
      h('div', { class: 'v-top' }, h('div', null, h('small', { class: 'eyebrow' }, label || 'Abhi'), h('h2', { class: 'big' }, K.fmtPct(pct)), h('span', { class: 'muted' }, att + ' / ' + tot + ' · target ' + target + '%')),
        U.ring(pct, { size: 92, stroke: 9, target, caption: '' })),
      h('div', { class: 'v-main' }, h('small', { class: 'eyebrow' }, head), h('div', { class: 'v-line' }, h('b', { class: 'v-num' }, big), h('span', null, sub))));
  }

  function whatIfCard(att, tot, target) {
    const s = { attend: 1, miss: 1 };
    const out1 = h('b', null), out2 = h('b', null);
    const upd = () => {
      const a = K.whatIf(att, tot, s.attend, 0), m = K.whatIf(att, tot, 0, s.miss);
      out1.textContent = K.fmtPct(a); out2.textContent = K.fmtPct(m);
      out1.className = a != null && a * 1 >= target ? 'ok' : 'bad';
      out2.className = m != null && att * 100 >= target * (tot + s.miss) ? 'ok' : 'bad';
    };
    upd();
    return h('section', { class: 'card' }, sectionTitle('What-if'),
      h('div', { class: 'wi' }, h('span', null, 'Agar agli'), U.stepper({ value: 1, min: 0, max: 200, label: 'attend', onChange: (v) => { s.attend = v; upd(); } }), h('span', null, 'classes attend karun →'), out1),
      h('div', { class: 'wi' }, h('span', null, 'Agar agli'), U.stepper({ value: 1, min: 0, max: 200, label: 'miss', onChange: (v) => { s.miss = v; upd(); } }), h('span', null, 'classes miss karun →'), out2));
  }

  function calcLive() {
    const app = A();
    const db = app.db;
    const S = app.S;
    const box = h('div', null);
    if (!db.subjects.length) { box.appendChild(emptyState('Abhi data nahi', 'Subject aur attendance add karne ke baad yahan live calculation dikhega. Tab tak Manual mode use karo.', [h('button', { class: 'btn', onclick: () => { S.calcMode = 'manual'; app.render(true); } }, 'Manual calculator')])); return box; }
    const sum = K.summary(db);
    if (S.calcSid !== 'all' && !sum.per[S.calcSid]) S.calcSid = 'all';
    const sel = h('select', { 'aria-label': 'Subject' }, h('option', { value: 'all' }, 'Overall (sab subjects)'), db.subjects.map((s) => h('option', { value: s.id }, s.name)));
    sel.value = S.calcSid;
    sel.addEventListener('change', () => { S.calcSid = sel.value; S.calcTarget = null; app.render(); });
    const st = S.calcSid === 'all' ? sum.overall : sum.per[S.calcSid];
    const target = S.calcTarget || st.target;
    box.appendChild(h('div', { class: 'card pad-s' }, U.field('Subject', sel),
      h('div', { class: 'row-field' }, h('span', null, h('b', null, 'Target'), h('small', null, 'Sirf calculation ke liye, save nahi hoga')), U.stepper({ value: target, min: 1, max: 100, step: 5, unit: '%', label: 'Target', onChange: (v) => { S.calcTarget = v; app.render(); } }))));
    box.appendChild(verdictCard(st.att, st.tot, target, S.calcSid === 'all' ? 'Overall' : subjectOf(S.calcSid).name));
    box.appendChild(whatIfCard(st.att, st.tot, target));
    const proj = K.projection(db, S.calcSid === 'all' ? null : S.calcSid, app.todayStr);
    const pc = h('section', { class: 'card' }, sectionTitle('Semester end tak'));
    if (!proj) pc.appendChild(h('p', { class: 'muted' }, 'Semester end date set karo to pata chalega ki baki classes mein kitni bunk ho sakti hain.'), h('button', { class: 'btn small', onclick: () => app.go('more', { focus: 'rules' }) }, 'Date set karo'));
    else if (!proj.rem) pc.appendChild(h('p', { class: 'muted' }, 'Timetable ke hisaab se ab koi class baki nahi.'));
    else {
      const t2 = S.calcTarget || st.target;
      const total = st.tot + proj.rem;
      const maxMiss = Math.floor((100 * (st.att + proj.rem) - t2 * total) / 100);
      const reach = maxMiss >= 0;
      const cm = Math.min(Math.max(maxMiss, 0), proj.rem);
      pc.appendChild(h('div', { class: 'grid3' },
        h('div', { class: 'tl' }, h('b', null, proj.rem), h('small', null, 'Baki classes')),
        h('div', { class: 'tl P' }, h('b', null, reach ? proj.rem - cm : '—'), h('small', null, 'Attend karni hain')),
        h('div', { class: 'tl ' + (reach ? 'A' : '') }, h('b', null, reach ? cm : '—'), h('small', null, 'Bunk safe'))));
      pc.appendChild(h('p', { class: 'muted' }, reach ? 'Sab baki classes attend karne par final ' + K.fmtPct(proj.finalIfAll) + ' hoga. Holidays aur timetable ke hisaab se gina gaya.' : 'Sab baki classes attend karne par bhi sirf ' + K.fmtPct(proj.finalIfAll) + ' — ' + t2 + '% tak nahi pahunch sakte.'));
    }
    box.appendChild(pc);
    return box;
  }

  function calcManual() {
    const app = A();
    const S = app.S;
    const box = h('div', null);
    const m = S.manual;
    const a = h('input', { type: 'number', inputmode: 'numeric', min: 0, value: m.att, 'aria-label': 'Attended' });
    const t = h('input', { type: 'number', inputmode: 'numeric', min: 0, value: m.tot, 'aria-label': 'Total' });
    const out = h('div', null);
    const tg = U.stepper({ value: m.target, min: 1, max: 100, step: 5, unit: '%', label: 'Target', onChange: (v) => { m.target = v; draw(); } });
    function draw() {
      let att = Math.max(0, Math.floor(+a.value) || 0), tot = Math.max(0, Math.floor(+t.value) || 0);
      const bad = att > tot;
      m.att = a.value; m.tot = t.value;
      out.innerHTML = '';
      if (bad) { out.appendChild(h('div', { class: 'banner bad' }, ic('alert', 20), h('span', null, h('b', null, 'Attended, total se zyada hai'), h('small', null, 'Check karo — attended ≤ total hona chahiye.')))); return; }
      out.appendChild(verdictCard(att, tot, m.target, 'Manual'));
      out.appendChild(whatIfCard(att, tot, m.target));
    }
    a.addEventListener('input', draw); t.addEventListener('input', draw);
    a.addEventListener('focus', () => a.select()); t.addEventListener('focus', () => t.select());
    box.appendChild(h('div', { class: 'card pad-s' }, h('div', { class: 'grid2' }, U.field('Attended', a), U.field('Total classes', t)),
      h('div', { class: 'row-field' }, h('span', null, h('b', null, 'Target')), tg)));
    box.appendChild(out);
    draw();
    return box;
  }

  function calcPlanner() {
    const app = A();
    const db = app.db;
    const S = app.S;
    const box = h('div', null);
    if (!db.subjects.length) { box.appendChild(emptyState('Subjects chahiye', 'Planner timetable ke hisaab se chalta hai.', [h('button', { class: 'btn primary', onclick: () => app.go('stats', { addSubject: true }) }, 'Subject add karo')])); return box; }
    if (!K.isYmd(S.plannerDate) || S.plannerDate < app.todayStr) S.plannerDate = K.addDays(app.todayStr, 1);
    const dp = h('input', { type: 'date', value: S.plannerDate, min: app.todayStr, 'aria-label': 'Date' });
    dp.addEventListener('change', () => { if (K.isYmd(dp.value)) { S.plannerDate = dp.value; app.render(); } });
    box.appendChild(h('div', { class: 'card pad-s' }, U.field('Kis din bunk karna hai?', dp), h('div', { class: 'chips pick' },
      [0, 1, 2, 3].map((n) => { const d = K.addDays(app.todayStr, n); return h('button', { class: 'chip sel' + (d === S.plannerDate ? ' on' : ''), onclick: () => { S.plannerDate = d; app.render(); } }, n === 0 ? 'Aaj' : n === 1 ? 'Kal' : U.dateMid(d)); }))));
    const p = K.plannerFor(db, S.plannerDate);
    if (p.plan.holiday) { box.appendChild(h('div', { class: 'banner warn' }, ic('sun', 20), h('span', null, h('b', null, 'Us din holiday hai: ' + p.plan.holiday), h('small', null, 'Koi class count nahi hogi.')))); return box; }
    if (!p.rows.length) { box.appendChild(emptyState('Us din koi class baki nahi', p.plan.working ? 'Timetable khaali hai ya sab classes mark ho chuki hain.' : 'Weekly off.', null)); return box; }
    box.appendChild(h('section', { class: 'card verdict ' + (p.allSafe ? 'ok' : 'bad') }, h('small', { class: 'eyebrow' }, U.dateLong(S.plannerDate)),
      h('div', { class: 'v-line' }, h('b', { class: 'v-num' }, p.allSafe ? 'Safe' : 'Risky'), h('span', null, p.allSafe ? 'Poora din skip karne par bhi sab subjects target ke upar rahenge.' : 'Poora din skip karne par kuch subjects target se neeche chale jayenge.')),
      h('p', { class: 'muted' }, plural(p.classes, 'class', 'classes') + ' · overall ' + K.fmtPct(K.summary(db).overall.pct) + ' → ' + K.fmtPct(p.overallAfter))));
    const list = h('div', { class: 'plan-list' });
    p.rows.forEach((r, i) => {
      const s = subjectOf(r.sid);
      list.appendChild(h('div', { class: 'plan-row ' + (r.ok ? 'ok' : 'bad'), style: { '--c': s.color, '--i': i } },
        h('i', { class: 'dot-c' }), h('div', { class: 'pr-main' }, h('b', null, s.name), h('small', null, plural(r.n, 'class', 'classes') + ' · target ' + r.target + '%')),
        h('div', { class: 'pr-nums' }, h('small', null, K.fmtPct(r.before) + ' →'), h('b', null, K.fmtPct(r.afterMiss))),
        h('span', { class: 'chip ' + (r.ok ? 'ok' : 'bad') }, r.ok ? 'Safe' : 'Neeche')));
    });
    box.appendChild(list);
    box.appendChild(h('p', { class: 'fine center' }, 'Ye sirf us din ki unmarked classes ginta hai. Pehle se mark hui classes already hisaab mein hain.'));
    return box;
  }

  /* ======================================================================
     MORE (settings, holidays, backup, about)
     ====================================================================== */
  Views.more = function () {
    const app = A();
    const db = app.db;
    const st = db.settings;
    const wrap = h('div', { class: 'view more' });

    /* profile */
    const nm = h('input', { type: 'text', maxlength: 40, placeholder: 'Optional — greeting ke liye', value: st.name });
    nm.addEventListener('change', () => { st.name = nm.value.trim(); app.save(); });
    wrap.appendChild(h('section', { class: 'card' }, sectionTitle('Tum'), U.field('Naam', nm)));

    /* appearance */
    wrap.appendChild(h('section', { class: 'card' }, sectionTitle('Look & feel'),
      h('div', { class: 'field' }, h('span', { class: 'lbl' }, 'Theme'), U.seg([{ v: 'light', l: 'Light', i: 'sun' }, { v: 'amoled', l: 'AMOLED', i: 'moon' }], st.theme, (v) => { st.theme = v; app.applyTheme(); app.save(); }, 'wide')),
      h('div', { class: 'field' }, h('span', { class: 'lbl' }, 'Style'), h('div', { class: 'accents' }, K.ACCENTS.map((a) => h('button', {
        class: 'acc-btn' + (st.accent === a ? ' on' : ''), 'data-a': a, 'aria-label': a + ' style', 'aria-pressed': st.accent === a ? 'true' : 'false',
        onclick: () => { st.accent = a; app.applyTheme(); app.save(); document.querySelectorAll('.acc-btn').forEach((b) => { const on = b.dataset.a === a; b.classList.toggle('on', on); b.setAttribute('aria-pressed', on ? 'true' : 'false'); }); },
      }, h('i', null), h('small', null, a))))),
      U.switchRow('Animations', 'Smooth transitions aur count-up', st.anim, (v) => { st.anim = v; app.applyTheme(); app.save(); }),
      U.switchRow('Vibration', 'Mark karte waqt halka haptic', st.haptics, (v) => { st.haptics = v; app.applyTheme(); app.save(); }),
      U.switchRow('24-hour time', 'Timetable 13:45 style mein', st.h24, (v) => { st.h24 = v; app.save(); })));

    /* rules */
    const ss = h('input', { type: 'date', value: st.semStart }), se = h('input', { type: 'date', value: st.semEnd });
    const saveSem = () => {
      const a = K.isYmd(ss.value) ? ss.value : '', b = K.isYmd(se.value) ? se.value : '';
      if (a && b && b < a) { U.toast('End date start se pehle nahi ho sakti'); ss.value = st.semStart; se.value = st.semEnd; return; }
      st.semStart = a; st.semEnd = b; app.save();
    };
    ss.addEventListener('change', saveSem); se.addEventListener('change', saveSem);
    wrap.appendChild(h('section', { class: 'card', id: 'rules' }, sectionTitle('Attendance rules'),
      h('div', { class: 'row-field' }, h('span', null, h('b', null, 'Target attendance'), h('small', null, 'Zyadatar colleges mein 75% chahiye hota hai')), U.stepper({ value: st.target, min: 1, max: 100, step: 5, unit: '%', label: 'Target', onChange: (v) => { st.target = v; app.save(); } })),
      U.switchRow('Duty / Medical leave = present', 'Off karoge to ye classes total se bahar rahengi', st.dutyCounts, (v) => { st.dutyCounts = v; app.save(); }),
      h('div', { class: 'field' }, h('span', { class: 'lbl' }, 'Working days'), h('div', { class: 'chips pick' }, [1, 2, 3, 4, 5, 6, 0].map((d) => {
        const b = h('button', { type: 'button', class: 'chip sel' + (st.days.indexOf(d) >= 0 ? ' on' : ''), 'aria-pressed': st.days.indexOf(d) >= 0 ? 'true' : 'false', onclick: () => {
          const i = st.days.indexOf(d);
          if (i >= 0 && st.days.length === 1) { U.toast('Kam se kam ek working day chahiye'); return; }
          if (i >= 0) st.days.splice(i, 1); else st.days.push(d);
          st.days.sort((x, y) => x - y);
          b.classList.toggle('on', i < 0); b.setAttribute('aria-pressed', i < 0 ? 'true' : 'false'); app.save();
        } }, K.DAY_SHORT[d]);
        return b;
      }))),
      h('div', { class: 'grid2' }, U.field('Semester start', ss), U.field('Semester end', se), null),
      h('p', { class: 'fine' }, 'Semester end date se calculator batata hai ki baki classes mein kitni bunk safe hain.')));

    /* holidays */
    const hol = Object.keys(db.records).filter((d) => db.records[d].holiday).sort();
    const holCard = h('section', { class: 'card' }, sectionTitle('Holidays', h('button', { class: 'btn small', onclick: () => holidaySheet(app.todayStr) }, ic('plus', 14), 'Add')));
    if (!hol.length) holCard.appendChild(h('p', { class: 'muted' }, 'Koi holiday set nahi. Today screen se ek din ya poora break mark kar sakte ho.'));
    else {
      // group consecutive days with the same name
      const groups = [];
      hol.forEach((d) => {
        const g = groups[groups.length - 1];
        if (g && K.addDays(g.to, 1) === d && g.name === db.records[d].holiday) g.to = d; else groups.push({ from: d, to: d, name: db.records[d].holiday });
      });
      const list = h('div', { class: 'hol-list' });
      groups.slice(-30).forEach((g) => list.appendChild(h('div', { class: 'hol' }, h('span', null, h('b', null, g.name), h('small', null, g.from === g.to ? U.dateMid(g.from) : U.dateShort(g.from) + ' → ' + U.dateShort(g.to))),
        h('button', { class: 'icon-btn', 'aria-label': 'Remove holiday', onclick: () => { const n = K.diffDays(g.from, g.to) + 1; for (let i = 0; i < n; i++) K.setHoliday(db, K.addDays(g.from, i), ''); app.commit(); } }, ic('trash', 18)))));
      holCard.appendChild(list);
    }
    wrap.appendChild(holCard);

    /* backup */
    const last = st.lastBackup ? new Date(st.lastBackup) : null;
    const cnt = K.counts(db);
    const fileIn = h('input', { type: 'file', accept: '.json,application/json', hidden: true, onchange: (e) => { const f = e.target.files[0]; e.target.value = ''; if (f) app.importFile(f); } });
    wrap.appendChild(h('section', { class: 'card', id: 'backup' }, sectionTitle('Backup & restore'),
      h('p', { class: 'muted' }, last ? 'Last backup: ' + U.dateMid(K.ymd(last)) + ', ' + K.fmtTime(K.pad(last.getHours()) + ':' + K.pad(last.getMinutes()), st.h24) : 'Abhi tak backup nahi liya.'),
      h('p', { class: 'fine' }, plural(cnt.subjects, 'subject') + ' · ' + plural(cnt.entries, 'timetable entry', 'timetable entries') + ' · ' + plural(cnt.marks, 'attendance mark') + '. Backup mein settings, subjects, timetable, attendance, holidays aur notes sab aate hain.'),
      h('div', { class: 'btn-grid' },
        h('button', { class: 'btn primary', onclick: () => app.doBackup() }, ic('download', 16), 'Download backup'),
        h('button', { class: 'btn', onclick: () => fileIn.click() }, ic('upload', 16), 'Import backup'),
        navigator.canShare ? h('button', { class: 'btn', onclick: () => app.shareBackup() }, ic('share', 16), 'Share backup') : null,
        h('button', { class: 'btn', onclick: () => app.copyBackup() }, ic('copy', 16), 'Copy as text'),
        h('button', { class: 'btn', onclick: () => pasteSheet() }, ic('list', 16), 'Paste to restore'),
        h('button', { class: 'btn', onclick: () => app.exportCSV() }, ic('table', 16), 'Export CSV'),
        h('button', { class: 'btn', onclick: () => app.printReport() }, ic('print', 16), 'Print report')),
      fileIn));

    /* install / about / danger */
    const tail = h('section', { class: 'card' }, sectionTitle('KEC'));
    if (app.installEvt) tail.appendChild(h('button', { class: 'menu-item', onclick: () => app.install() }, ic('download', 20), h('span', null, h('b', null, 'App install karo'), h('small', null, 'Home screen pe icon, offline chalega'))));
    tail.appendChild(h('button', { class: 'menu-item', onclick: () => aboutSheet() }, ic('info', 20), h('span', null, h('b', null, 'About KEC'), h('small', null, 'Kaise kaam karta hai · privacy · formula')), ic('right', 18)));
    if (!db.subjects.length) tail.appendChild(h('button', { class: 'menu-item', onclick: () => confirmSample() }, ic('spark', 20), h('span', null, h('b', null, 'Sample data load karo'), h('small', null, 'Demo ke liye'))));
    tail.appendChild(h('button', { class: 'menu-item danger', onclick: () => resetAll() }, ic('reset', 20), h('span', null, h('b', null, 'Sab data reset'), h('small', null, 'Pehle backup le lena'))));
    wrap.appendChild(tail);
    wrap.appendChild(h('p', { class: 'fine center' }, 'KEC v' + K.VERSION + '.0 · by ' + app.DEV));
    return wrap;
  };

  async function resetAll() {
    const app = A();
    const ok = await U.confirmBox({ title: 'Sab kuch delete?', msg: 'Subjects, timetable, attendance, settings — sab hamesha ke liye hat jayega. Ye undo ho sakta hai sirf turant baad.', ok: 'Haan, reset', danger: true });
    if (!ok) return;
    const ok2 = await U.confirmBox({ title: 'Pakka?', msg: 'Ek aakhri baar confirm karo.', ok: 'Reset everything', danger: true });
    if (!ok2) return;
    app.snapshot();
    const keep = { theme: app.db.settings.theme, accent: app.db.settings.accent };
    app.db = K.blank(); Object.assign(app.db.settings, keep);
    app.commit(); app.S.date = app.todayStr;
    U.toast('Data reset ho gaya', { label: 'Undo', onClick: () => app.undo() });
  }

  function pasteSheet() {
    const app = A();
    const ta = h('textarea', { rows: 8, class: 'mono', placeholder: 'Yahan backup text paste karo…' });
    const sh = U.sheet({ title: 'Paste backup', body: h('div', { class: 'form' }, h('p', { class: 'muted' }, '"Copy as text" se liya hua backup yahan paste karo.'), ta),
      footer: [h('button', { class: 'btn ghost', onclick: () => sh.close() }, 'Cancel'), h('button', { class: 'btn primary', onclick: () => { const t = ta.value.trim(); if (!t) return; sh.close(); app.importText(t); } }, 'Check karo')] });
  }

  function aboutSheet() {
    const app = A();
    const sec = (t, ...c) => h('section', { class: 'about-sec' }, h('h3', null, t), c);
    const body = h('div', { class: 'about' },
      h('div', { class: 'about-hero' }, h('div', { class: 'seal big' }, 'K'), h('h2', null, 'KEC'), h('p', null, 'Attendance Tracker for Katihar Engineering College, Katihar'), h('span', { class: 'chip' }, 'Version ' + K.VERSION + '.0')),
      sec('Ye kya hai', h('p', null, 'KEC ek personal attendance register hai jo tumhare timetable ke hisaab se chalta hai. Roz class mark karo, aur app batata hai ki kitni bunk safe hai ya recover karne ke liye kitni classes lagataar attend karni hongi.')),
      sec('Kaise use karein',
        h('ol', null, h('li', null, 'Stats → subjects add karo (code, target, purani attendance).'), h('li', null, 'Timetable → har din ki classes aur lunch ka time set karo.'), h('li', null, 'Today → Present / Absent / Cancelled mark karo. Left-right swipe se din badlo.'), h('li', null, 'Calc → safe bunk, recovery aur bunk planner dekho.'), h('li', null, 'More → backup lo. Phone badalne par import kar lena.'))),
      sec('Edge cases jo handle hote hain',
        h('ul', null, h('li', null, 'Class cancelled — count nahi hoti.'), h('li', null, 'Holiday / break — poore din ya range ki classes bahar.'), h('li', null, 'Extra / makeup class — timetable ke bahar.'), h('li', null, 'Substitute teacher ya subject swap.'), h('li', null, 'Duty / Medical leave — present ya excluded (tumhari choice).'), h('li', null, 'Lab / double period — ek slot 2–4 classes ke barabar.'), h('li', null, 'Timetable badalne par purani attendance safe.'), h('li', null, 'App se pehle ki attendance — carry-over.'), h('li', null, 'Subject-wise alag target.'))),
      sec('Formula',
        h('p', null, 'Attended = A, Total = T, Target = t%.'),
        h('p', null, h('b', null, 'Safe bunk'), ' = floor((100·A − t·T) / t)'),
        h('p', null, h('b', null, 'Recovery'), ' = ceil((t·T − 100·A) / (100 − t)) lagataar classes'),
        h('p', { class: 'fine' }, 'Percentage hamesha neeche ki taraf truncate hota hai (74.96% → 74.9%), taaki target se thoda neeche hone par bhi 75% na dikhe.')),
      sec('Privacy', h('p', null, 'Koi login nahi, koi server nahi, koi tracking nahi. Sara data sirf is device ke browser storage mein rehta hai. Browser data clear karne se ye jayega — isliye backup lete raho.')),
      sec('Install', h('p', null, 'Android Chrome: menu → Install app. iPhone Safari: Share → Add to Home Screen. Install hone ke baad offline bhi chalta hai.')),
      sec('Developer', h('p', null, 'Made by ', h('b', null, app.DEV), ' with ', ic('heart', 14), ' for KEC students.')),
      h('p', { class: 'fine' }, 'Ye ek unofficial student tool hai, college ya university se affiliated nahi. Official attendance wahi hai jo college record mein hai — is app ko sirf apne hisaab ke liye use karo.'));
    U.sheet({ title: 'About', body });
  }

  root.Views = Views;
})(window);
