/* ==========================================================================
   KEC — tiny UI kit (DOM helpers, icons, sheets, toasts, ring, sparkline)
   ========================================================================== */
(function (root) {
  'use strict';
  const K = root.KEC;
  const NS = 'http://www.w3.org/2000/svg';
  const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
  const MONTHS_LONG = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

  /* ---------- hyperscript ---------- */
  function append(el, kids) {
    for (let i = 0; i < kids.length; i++) {
      const k = kids[i];
      if (k == null || k === false || k === true) continue;
      if (Array.isArray(k)) append(el, k);
      else if (k instanceof Node) el.appendChild(k);
      else el.appendChild(document.createTextNode(String(k)));
    }
  }
  function h(tag, attrs) {
    const el = document.createElement(tag);
    const kids = Array.prototype.slice.call(arguments, 2);
    let value;
    if (attrs) {
      for (const k in attrs) {
        const v = attrs[k];
        if (v == null || v === false) continue;
        if (k === 'class') el.className = v;
        else if (k === 'style' && typeof v === 'object') {
          for (const p in v) { if (p.indexOf('--') === 0) el.style.setProperty(p, v[p]); else el.style[p] = v[p]; }
        } else if (k.slice(0, 2) === 'on' && typeof v === 'function') el.addEventListener(k.slice(2), v);
        else if (k === 'value') value = v;
        else if (k === 'checked' || k === 'disabled' || k === 'selected' || k === 'hidden') el[k] = v;
        else el.setAttribute(k, v === true ? '' : v);
      }
    }
    append(el, kids);
    if (value !== undefined) el.value = value;
    return el;
  }

  /* ---------- icons ---------- */
  const ICONS = {
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M4.6 4.6l1.4 1.4M18 18l1.4 1.4M2.5 12h2M19.5 12h2M4.6 19.4L6 18M18 6l1.4-1.4"/>',
    moon: '<path d="M20.5 13.5A8.5 8.5 0 1 1 10.5 3.5a6.8 6.8 0 0 0 10 10z"/>',
    today: '<rect x="3.5" y="4.5" width="17" height="16" rx="2.5"/><path d="M3.5 9.5h17M8 2.5v4M16 2.5v4M8.5 14.5l2.5 2.5 4.5-4.5"/>',
    table: '<rect x="3" y="3.5" width="18" height="17" rx="2.5"/><path d="M3 9h18M9 9v11.5M3 14.5h18"/>',
    stats: '<path d="M5 20V12M12 20V4M19 20v-6"/><path d="M3 20.5h18"/>',
    calc: '<rect x="5" y="2.5" width="14" height="19" rx="2.5"/><path d="M8.5 7h7M8.5 12h.01M12 12h.01M15.5 12h.01M8.5 16h.01M12 16h.01M15.5 16h.01"/>',
    more: '<path d="M4 7h16M4 12h16M4 17h10"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    minus: '<path d="M5 12h14"/>',
    check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
    x: '<path d="M6 6l12 12M18 6L6 18"/>',
    ban: '<circle cx="12" cy="12" r="8.5"/><path d="M6 6l12 12"/>',
    duty: '<path d="M12 3l7.5 2.8v5.6c0 4.4-3.1 8-7.5 9.6-4.4-1.6-7.5-5.2-7.5-9.6V5.8L12 3z"/><path d="M12 8.5v6M9 11.5h6"/>',
    shield: '<path d="M12 3l7.5 2.8v5.6c0 4.4-3.1 8-7.5 9.6-4.4-1.6-7.5-5.2-7.5-9.6V5.8L12 3z"/><path d="M8.8 12l2.2 2.2 4.2-4.4"/>',
    download: '<path d="M12 3.5v11M7.5 10l4.5 4.5 4.5-4.5M4.5 20h15"/>',
    upload: '<path d="M12 15.5v-12M7.5 8L12 3.5 16.5 8M4.5 20h15"/>',
    trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
    edit: '<path d="M4 20h4L19.5 8.5l-4-4L4 16v4zM13.5 6.5l4 4"/>',
    swap: '<path d="M7 8h12l-3-3.5M17 16H5l3 3.5"/>',
    left: '<path d="M14.5 5l-7 7 7 7"/>',
    right: '<path d="M9.5 5l7 7-7 7"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5v.01"/>',
    flame: '<path d="M12 3c.8 3.8 5 5.2 5 10a5 5 0 0 1-10 0c0-2 .8-3.2 2-4.2 0 2 .8 3 2 3 .2-3-1-5 1-8.8z"/>',
    copy: '<rect x="9" y="9" width="11" height="11" rx="2"/><path d="M5 15V6.5A2.5 2.5 0 0 1 7.5 4H16"/>',
    print: '<path d="M7 9V3.5h10V9M7 17.5H4.5v-8h15v8H17M7.5 14h9v6.5h-9z"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5.5l3.5 2"/>',
    lunch: '<path d="M7 3.5v7M4 3.5v4.5a3 3 0 0 0 6 0V3.5M7 11v9.5M17 3.5c-2.2 2-3 4.8-3 8h3v9"/>',
    alert: '<path d="M12 4l9 15.5H3L12 4zM12 10v4.5M12 17.2v.01"/>',
    target: '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="5"/><circle cx="12" cy="12" r=".6"/>',
    reset: '<path d="M4.5 12a7.5 7.5 0 1 0 2.4-5.5M4.5 4.5v4h4"/>',
    share: '<circle cx="6" cy="12" r="2.4"/><circle cx="18" cy="6" r="2.4"/><circle cx="18" cy="18" r="2.4"/><path d="M8.2 10.8l7.6-3.6M8.2 13.2l7.6 3.6"/>',
    heart: '<path d="M12 20s-7.5-4.6-7.5-10.2A4.2 4.2 0 0 1 12 7.4a4.2 4.2 0 0 1 7.5 2.4C19.5 15.4 12 20 12 20z"/>',
    book: '<path d="M4.5 4.5h9A3.5 3.5 0 0 1 17 8v12.5H8A3.5 3.5 0 0 1 4.5 17V4.5zM17 8h2.5v12.5H17"/>',
    spark: '<path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3z"/>',
    cal: '<rect x="3.5" y="4.5" width="17" height="16" rx="2.5"/><path d="M3.5 9.5h17M8 2.5v4M16 2.5v4"/>',
    list: '<path d="M8.5 6.5h11M8.5 12h11M8.5 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01"/>',
    dots: '<path d="M5 12h.01M12 12h.01M19 12h.01"/>',
    users: '<circle cx="9" cy="8.5" r="3.2"/><path d="M3 20c.4-3.6 2.8-5.5 6-5.5s5.6 1.9 6 5.5M16.5 5.6a3.2 3.2 0 0 1 0 5.8M18.5 14.8c1.6.7 2.6 2.4 2.9 5"/>',
    star: '<path d="M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8-5.2-2.8-5.2 2.8 1-5.8-4.3-4.1 5.9-.8L12 3.5z"/>',
    undo: '<path d="M9 7L4.5 11.5 9 16M5 11.5h9.5a5 5 0 0 1 0 10H11"/>',
  };
  function icon(name, size) {
    const s = document.createElementNS(NS, 'svg');
    s.setAttribute('viewBox', '0 0 24 24');
    s.setAttribute('width', size || 20);
    s.setAttribute('height', size || 20);
    s.setAttribute('fill', 'none');
    s.setAttribute('stroke', 'currentColor');
    s.setAttribute('stroke-width', '1.8');
    s.setAttribute('stroke-linecap', 'round');
    s.setAttribute('stroke-linejoin', 'round');
    s.setAttribute('aria-hidden', 'true');
    s.setAttribute('class', 'ic');
    s.innerHTML = ICONS[name] || '';
    return s;
  }

  /* ---------- dates for display ---------- */
  function dateLong(s) {
    const d = K.parse(s);
    return K.DAY_NAMES[d.getDay()] + ', ' + d.getDate() + ' ' + MONTHS[d.getMonth()] + ' ' + d.getFullYear();
  }
  function dateShort(s) {
    const d = K.parse(s);
    return d.getDate() + ' ' + MONTHS[d.getMonth()];
  }
  function dateMid(s) {
    const d = K.parse(s);
    return K.DAY_SHORT[d.getDay()] + ', ' + d.getDate() + ' ' + MONTHS[d.getMonth()];
  }

  /* ---------- feedback ---------- */
  const UI = { hapticsOn: true, animOn: true };
  function haptic(ms) {
    if (UI.hapticsOn && navigator.vibrate) { try { navigator.vibrate(ms || 12); } catch (e) { /* ignore */ } }
  }

  function toast(msg, o) {
    o = o || {};
    let box = document.getElementById('toasts');
    if (!box) { box = h('div', { id: 'toasts', 'aria-live': 'polite' }); document.body.appendChild(box); }
    const t = h('div', { class: 'toast' }, h('span', null, msg));
    let gone = false;
    const kill = () => {
      if (gone) return; gone = true;
      t.classList.add('out');
      setTimeout(() => t.remove(), UI.animOn ? 220 : 0);
    };
    if (o.label) t.appendChild(h('button', { class: 'toast-act', onclick: () => { kill(); o.onClick && o.onClick(); } }, o.label));
    box.appendChild(t);
    while (box.children.length > 3) box.firstChild.remove();
    setTimeout(kill, o.ms || (o.label ? 5200 : 2800));
    return kill;
  }

  /* ---------- sheets (bottom sheet / dialog) with back-button support ----------
     One history entry covers the whole sheet stack. Back closes the top sheet.
     history.back() is async, so a sheet opened right after another closed must not race it. */
  const stack = [];
  let entryPushed = false;
  let backPending = false;
  function pushEntry() {
    try { history.pushState({ kecSheet: 1 }, ''); entryPushed = true; } catch (e) { entryPushed = false; }
  }
  function popEntryIfIdle() {
    if (stack.length === 0 && entryPushed && !backPending) {
      backPending = true;
      entryPushed = false;
      try { history.back(); } catch (e) { backPending = false; }
    }
  }
  function sheet(o) {
    const body = h('div', { class: 'sheet-body' }, o.body);
    const closeBtn = h('button', { class: 'icon-btn', 'aria-label': 'Close', onclick: () => api.close() }, icon('x', 20));
    const panel = h('div', { class: 'sheet ' + (o.size || ''), role: 'dialog', 'aria-modal': 'true', 'aria-label': o.title || 'Dialog' },
      h('div', { class: 'sheet-grip' }),
      o.title ? h('header', { class: 'sheet-head' }, h('h2', null, o.title), closeBtn) : null,
      body,
      o.footer ? h('footer', { class: 'sheet-foot' }, o.footer) : null);
    const back = h('div', { class: 'backdrop' }, panel);
    back.addEventListener('mousedown', (e) => { if (e.target === back) api.close(); });
    const api = {
      el: panel, body, closed: false,
      close() {
        if (api.closed) return;
        api.closed = true;
        const i = stack.indexOf(api);
        if (i >= 0) stack.splice(i, 1);
        back.classList.add('out');
        setTimeout(() => back.remove(), UI.animOn ? 220 : 0);
        if (!document.querySelector('.backdrop:not(.out)')) document.body.classList.remove('noscroll');
        popEntryIfIdle();
        if (o.onClose) o.onClose();
      },
    };
    stack.push(api);
    if (!entryPushed && !backPending) pushEntry();
    document.body.classList.add('noscroll');
    document.body.appendChild(back);
    return api;
  }
  root.addEventListener('popstate', () => {
    if (backPending) {
      // our own history.back() finished; if a sheet opened meanwhile, restore the entry for it
      backPending = false;
      if (stack.length) pushEntry();
      return;
    }
    // the user pressed Back (or swiped): that consumed our entry
    entryPushed = false;
    const top = stack[stack.length - 1];
    if (top) top.close();
    if (stack.length && !entryPushed) pushEntry();
  });
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && stack.length) stack[stack.length - 1].close();
  });

  function confirmBox(o) {
    return new Promise((resolve) => {
      let done = false;
      const fin = (v) => { if (done) return; done = true; resolve(v); sh.close(); };
      const sh = sheet({
        title: o.title || 'Sure?', size: 'sm',
        body: h('p', { class: 'muted' }, o.msg || ''),
        footer: [
          h('button', { class: 'btn ghost', onclick: () => fin(false) }, o.cancel || 'Cancel'),
          h('button', { class: 'btn ' + (o.danger ? 'danger' : 'primary'), onclick: () => fin(true) }, o.ok || 'Confirm'),
        ],
        onClose: () => { if (!done) { done = true; resolve(false); } },
      });
    });
  }

  /* ---------- form controls ---------- */
  function field(label, control, hint) {
    return h('label', { class: 'field' }, h('span', { class: 'lbl' }, label), control, hint ? h('small', { class: 'hint' }, hint) : null);
  }
  function seg(options, value, onChange, cls) {
    const el = h('div', { class: 'seg ' + (cls || ''), role: 'tablist' });
    const btns = options.map((op) => {
      const b = h('button', {
        type: 'button', role: 'tab', class: op.v === value ? 'on' : '', 'aria-selected': op.v === value ? 'true' : 'false',
        onclick: () => { set(op.v); onChange && onChange(op.v); },
      }, op.i ? icon(op.i, 16) : null, op.l);
      b._v = op.v;
      return b;
    });
    function set(v) { btns.forEach((b) => { const on = b._v === v; b.classList.toggle('on', on); b.setAttribute('aria-selected', on ? 'true' : 'false'); }); }
    append(el, btns);
    el.set = set;
    return el;
  }
  function stepper(o) {
    let v = o.value;
    const inp = h('input', { type: 'number', inputmode: 'numeric', value: v, min: o.min, max: o.max, 'aria-label': o.label || 'value' });
    const el = h('div', { class: 'stepper' },
      h('button', { type: 'button', class: 'icon-btn', 'aria-label': 'Decrease', onclick: () => put(v - (o.step || 1)) }, icon('minus', 18)),
      inp,
      h('button', { type: 'button', class: 'icon-btn', 'aria-label': 'Increase', onclick: () => put(v + (o.step || 1)) }, icon('plus', 18)),
      o.unit ? h('span', { class: 'unit' }, o.unit) : null);
    function put(n, silent) {
      n = Math.round(Number(n));
      if (!isFinite(n)) n = o.min;
      n = K.clamp(n, o.min, o.max);
      v = n; inp.value = n;
      if (!silent && o.onChange) o.onChange(n);
    }
    inp.addEventListener('change', () => put(inp.value));
    inp.addEventListener('focus', () => inp.select());
    el.get = () => v;
    el.put = put;
    return el;
  }
  function switchRow(label, hint, checked, onChange) {
    const cb = h('input', { type: 'checkbox', checked: !!checked, onchange: () => onChange(cb.checked) });
    return h('label', { class: 'row-switch' },
      h('span', { class: 'rs-text' }, h('b', null, label), hint ? h('small', null, hint) : null),
      h('span', { class: 'switch' }, cb, h('i', null)));
  }
  function swatches(colors, value, onPick) {
    const el = h('div', { class: 'swatches', role: 'radiogroup' });
    colors.forEach((c) => {
      const b = h('button', {
        type: 'button', class: 'sw' + (c === value ? ' on' : ''), style: { '--c': c }, role: 'radio', 'aria-checked': c === value ? 'true' : 'false', 'aria-label': c,
        onclick: () => { el.querySelectorAll('.sw').forEach((x) => { x.classList.remove('on'); x.setAttribute('aria-checked', 'false'); }); b.classList.add('on'); b.setAttribute('aria-checked', 'true'); onPick(c); },
      });
      el.appendChild(b);
    });
    return el;
  }

  /* ---------- number count-up ---------- */
  function countUp(el, to, dec) {
    const final = K.fmtPct(to);
    if (to == null || !UI.animOn) { el.textContent = final; return; }
    const t0 = performance.now(), dur = 700;
    function tick(now) {
      const p = Math.min(1, (now - t0) / dur);
      const e = 1 - Math.pow(1 - p, 3);
      el.textContent = p >= 1 ? final : (to * e).toFixed(dec == null ? 1 : dec) + '%';
      if (p < 1) requestAnimationFrame(tick);
    }
    el.textContent = '0%';
    requestAnimationFrame(tick);
  }

  /* ---------- ring (overall / subject dial) ---------- */
  function ring(pct, o) {
    o = o || {};
    const size = o.size || 150, sw = o.stroke || 11, r = (size - sw) / 2, c = 2 * Math.PI * r;
    const target = o.target || 75;
    const state = pct == null ? 'none' : pct >= target ? 'ok' : pct >= target - 5 ? 'warn' : 'bad';
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('viewBox', '0 0 ' + size + ' ' + size);
    svg.setAttribute('width', size); svg.setAttribute('height', size);
    svg.setAttribute('class', 'ring-svg');
    const mkc = (cls) => {
      const e = document.createElementNS(NS, 'circle');
      e.setAttribute('cx', size / 2); e.setAttribute('cy', size / 2); e.setAttribute('r', r);
      e.setAttribute('fill', 'none'); e.setAttribute('stroke-width', sw); e.setAttribute('class', cls);
      return e;
    };
    const bg = mkc('ring-bg');
    const fg = mkc('ring-fg ' + state);
    fg.setAttribute('stroke-linecap', 'round');
    fg.setAttribute('stroke-dasharray', c);
    const off = pct == null ? c : c * (1 - Math.min(100, pct) / 100);
    fg.setAttribute('stroke-dashoffset', UI.animOn ? c : off);
    fg.setAttribute('transform', 'rotate(-90 ' + size / 2 + ' ' + size / 2 + ')');
    svg.appendChild(bg); svg.appendChild(fg);
    // target tick
    const ang = (target / 100) * 2 * Math.PI - Math.PI / 2;
    const tick = document.createElementNS(NS, 'line');
    const r1 = r - sw / 2 - 3, r2 = r + sw / 2 + 3, cx = size / 2;
    tick.setAttribute('x1', cx + r1 * Math.cos(ang)); tick.setAttribute('y1', cx + r1 * Math.sin(ang));
    tick.setAttribute('x2', cx + r2 * Math.cos(ang)); tick.setAttribute('y2', cx + r2 * Math.sin(ang));
    tick.setAttribute('class', 'ring-tick');
    svg.appendChild(tick);
    if (UI.animOn) requestAnimationFrame(() => requestAnimationFrame(() => fg.setAttribute('stroke-dashoffset', off)));
    const num = h('b', { class: 'ring-num' });
    const wrap = h('div', { class: 'ring' + (size < 105 ? ' sm' : size < 130 ? ' md' : ''), style: { width: size + 'px', height: size + 'px' } }, svg,
      h('div', { class: 'ring-center' }, num, o.caption ? h('small', null, o.caption) : null));
    countUp(num, pct);
    return wrap;
  }

  /* ---------- sparkline of running % ---------- */
  function spark(points, target, w, hgt) {
    w = w || 300; hgt = hgt || 80;
    const svg = document.createElementNS(NS, 'svg');
    svg.setAttribute('viewBox', '0 0 ' + w + ' ' + hgt);
    svg.setAttribute('class', 'spark');
    svg.setAttribute('preserveAspectRatio', 'none');
    if (points.length < 2) return null;
    const vals = points.map((p) => p.pct);
    const lo = Math.max(0, Math.min.apply(null, vals.concat([target])) - 8);
    const hi = Math.min(100, Math.max.apply(null, vals.concat([target])) + 4);
    const X = (i) => 4 + (i / (points.length - 1)) * (w - 8);
    const Y = (v) => hgt - 6 - ((v - lo) / (hi - lo || 1)) * (hgt - 12);
    const d = points.map((p, i) => (i ? 'L' : 'M') + X(i).toFixed(1) + ' ' + Y(p.pct).toFixed(1)).join(' ');
    const ty = Y(target).toFixed(1);
    svg.innerHTML = '<line class="sp-t" x1="0" x2="' + w + '" y1="' + ty + '" y2="' + ty + '"/><path class="sp-a" d="' + d + ' L' + X(points.length - 1) + ' ' + hgt + ' L' + X(0) + ' ' + hgt + ' Z"/><path class="sp-l" d="' + d + '"/>';
    return svg;
  }

  Object.assign(UI, { h, append, icon, toast, sheet, confirmBox, field, seg, stepper, switchRow, swatches, ring, countUp, spark, haptic, dateLong, dateShort, dateMid, MONTHS, MONTHS_LONG });
  root.UI = UI;
})(window);
