/* Run: node tests/core.test.js */
const K = require('../js/core.js');
const assert = require('assert');
let n = 0;
const t = (name, fn) => { try { fn(); n++; console.log('  ok  ', name); } catch (e) { console.error('  FAIL', name, '\n      ', e.message); process.exitCode = 1; } };

console.log('math');
t('exactly at target: edge, 0 bunk', () => { const a = K.advice(3, 4, 75); assert.deepStrictEqual([a.state, a.bunk], ['edge', 0]); });
t('safe bunk count', () => { assert.strictEqual(K.advice(9, 10, 75).bunk, 2); assert.strictEqual(K.advice(18, 20, 75).bunk, 4); });
t('bunk never exceeds target after', () => {
  for (let tot = 1; tot <= 60; tot++) for (let att = 0; att <= tot; att++) for (const tg of [50, 60, 75, 80, 85, 90, 99, 100]) {
    const a = K.advice(att, tot, tg);
    if (a.state === 'safe' || a.state === 'edge') {
      assert(att * 100 >= tg * (tot + a.bunk), `after bunk fails ${att}/${tot}@${tg}`);
      assert(att * 100 < tg * (tot + a.bunk + 1), `bunk not maximal ${att}/${tot}@${tg}`);
    } else {
      const y = a.need;
      if (tg === 100) { assert.strictEqual(y, Infinity); continue; }
      assert((att + y) * 100 >= tg * (tot + y), `recovery fails ${att}/${tot}@${tg}`);
      assert((att + y - 1) * 100 < tg * (tot + y - 1), `recovery not minimal ${att}/${tot}@${tg}`);
    }
  }
});
t('recovery', () => { assert.strictEqual(K.advice(6, 10, 75).need, 6); assert.strictEqual(K.advice(0, 5, 75).need, 15); });
t('zero classes', () => { assert.strictEqual(K.advice(0, 0, 75).state, 'none'); });
t('100% target', () => { assert.strictEqual(K.advice(5, 5, 100).state, 'edge'); assert.strictEqual(K.advice(4, 5, 100).need, Infinity); });
t('fmtPct truncates', () => { assert.strictEqual(K.fmtPct(74.99), '74.9%'); assert.strictEqual(K.fmtPct(75), '75%'); assert.strictEqual(K.fmtPct(100), '100%'); assert.strictEqual(K.fmtPct(null), '—'); assert.strictEqual(K.fmtPct(82.46), '82.4%'); });
t('whatIf', () => { assert.strictEqual(K.whatIf(3, 4, 0, 1), 60); assert.strictEqual(K.whatIf(0, 0, 0, 0), null); });

console.log('dates / time');
t('ymd roundtrip + validation', () => { assert(K.isYmd('2026-02-28')); assert(!K.isYmd('2026-02-30')); assert(!K.isYmd('26-1-1')); assert.strictEqual(K.addDays('2026-12-31', 1), '2027-01-01'); assert.strictEqual(K.dow('2026-12-19'), 6); });
t('time', () => { assert.strictEqual(K.fmtTime('13:05'), '1:05 PM'); assert.strictEqual(K.fmtTime('00:30'), '12:30 AM'); assert.strictEqual(K.fmtTime('09:00', true), '09:00'); assert(!K.isTime('25:00')); assert(!K.isTime('9')); });

console.log('sanitize');
t('garbage in -> valid db', () => {
  for (const g of [null, undefined, 5, 'x', [], {}, { subjects: 'no', records: 5, settings: 4 }, { settings: { target: -5, days: [], lunch: { start: 'zz' } } }]) {
    const d = K.sanitize(g);
    assert.strictEqual(d.app, 'KEC'); assert(Array.isArray(d.subjects)); assert(d.settings.target >= 1 && d.settings.target <= 100);
    assert(d.settings.days.length > 0);
  }
});
t('drops orphan data, fixes bad values', () => {
  const d = K.sanitize({
    subjects: [{ id: 's1', name: ' Math ', baseAtt: 9, baseTot: 4, target: 500 }, { id: 's1', name: 'Dup id' }, { name: '' }],
    timetable: { 1: [{ id: 'e1', sid: 's1', start: '10:00', end: '09:00' }, { id: 'e2', sid: 'nope', start: '10:00', end: '11:00' }, { id: 'e3', sid: 's1', start: '11:00', end: '12:00', w: 99 }] },
    records: { '2026-13-45': { holiday: true }, '2026-12-01': { slots: { e3: { sid: 's1', st: 'X' }, e4: { sid: 's1', st: 'P' } }, extras: [{ sid: 'zz', st: 'P' }] } },
  });
  assert.strictEqual(d.subjects.length, 2); assert.strictEqual(d.subjects[0].name, 'Math');
  assert.strictEqual(d.subjects[0].baseAtt, 4); assert.strictEqual(d.subjects[0].target, 100);
  assert.notStrictEqual(d.subjects[0].id, d.subjects[1].id);
  assert.strictEqual(d.timetable[1].length, 1); assert.strictEqual(d.timetable[1][0].w, 1);
  assert.deepStrictEqual(Object.keys(d.records), ['2026-12-01']); assert.deepStrictEqual(Object.keys(d.records['2026-12-01'].slots), ['e4']);
});

console.log('stats / marking');
function fixture() {
  const db = K.blank();
  const m = K.addSubject(db, { name: 'Maths' }), p = K.addSubject(db, { name: 'Physics' });
  const mon = K.dow('2026-12-14'); // a Monday
  assert.strictEqual(mon, 1);
  K.addEntry(db, 1, { sid: m.id, start: '10:00', end: '10:50' });
  K.addEntry(db, 1, { sid: p.id, start: '10:50', end: '11:40' });
  K.addEntry(db, 1, { sid: m.id, start: '14:00', end: '15:30', w: 2 });
  return { db, m, p };
}
t('present/absent/cancel/duty counting', () => {
  const { db, m, p } = fixture(); const d = '2026-12-14';
  const items = K.dayPlan(db, d).items; assert.strictEqual(items.length, 3);
  K.setStatus(db, d, items[0], 'P'); K.setStatus(db, d, items[1], 'A'); K.setStatus(db, d, items[2], 'D');
  let s = K.summary(db);
  assert.deepStrictEqual([s.per[m.id].att, s.per[m.id].tot], [3, 3]); // 1 P + 2 (duty counts as present, weight 2)
  assert.deepStrictEqual([s.per[p.id].att, s.per[p.id].tot], [0, 1]);
  db.settings.dutyCounts = false; s = K.summary(db);
  assert.deepStrictEqual([s.per[m.id].att, s.per[m.id].tot], [1, 1]); // duty excluded entirely
  K.setStatus(db, d, items[1], 'C'); s = K.summary(db);
  assert.strictEqual(s.per[p.id].tot, 0); assert.strictEqual(s.per[p.id].pct, null);
});
t('holiday excludes slots but keeps marks (reversible)', () => {
  const { db, m } = fixture(); const d = '2026-12-14';
  K.setStatus(db, d, K.dayPlan(db, d).items[0], 'A');
  assert.strictEqual(K.summary(db).per[m.id].tot, 1);
  K.setHoliday(db, d, 'Diwali'); assert.strictEqual(K.summary(db).per[m.id].tot, 0);
  K.setHoliday(db, d, ''); assert.strictEqual(K.summary(db).per[m.id].tot, 1);
});
t('timetable edit does not rewrite history', () => {
  const { db, m } = fixture(); const d = '2026-12-14';
  K.setStatus(db, d, K.dayPlan(db, d).items[0], 'P');
  const entry = db.timetable[1][0]; K.deleteEntry(db, 1, entry.id);
  assert.strictEqual(K.summary(db).per[m.id].att, 1); // still counted
  const plan = K.dayPlan(db, d); assert(plan.items.some((i) => i.orphan && i.st === 'P')); // and visible/clearable
  K.setStatus(db, d, plan.items.find((i) => i.orphan), null); assert.strictEqual(K.summary(db).per[m.id].att, 0);
});
t('swap (substitution) + undo swap', () => {
  const { db, m, p } = fixture(); const d = '2026-12-14';
  let it = K.dayPlan(db, d).items[0]; K.swapSlot(db, d, it, p.id);
  it = K.dayPlan(db, d).items[0]; assert(it.swapped && it.sid === p.id && it.st === null);
  K.setStatus(db, d, it, 'P'); assert.strictEqual(K.summary(db).per[p.id].att, 1); assert.strictEqual(K.summary(db).per[m.id].tot, 0);
  it = K.dayPlan(db, d).items[0]; K.setStatus(db, d, it, null); // unmark but keep swap
  it = K.dayPlan(db, d).items[0]; assert(it.swapped && it.st === null);
  K.swapSlot(db, d, it, m.id); assert.strictEqual(K.dayPlan(db, d).items[0].swapped, false); assert(!K.counts(db).marks);
});
t('extra class + clear removes it', () => {
  const { db, m } = fixture(); const d = '2026-12-20'; // Sunday, non-working
  assert.strictEqual(K.dayPlan(db, d).working, false);
  K.addExtra(db, d, { sid: m.id, start: '09:00', end: '10:00', st: 'P' });
  assert.strictEqual(K.summary(db).per[m.id].att, 1);
  K.setStatus(db, d, K.dayPlan(db, d).items[0], null); assert.strictEqual(K.summary(db).per[m.id].tot, 0); assert(!db.records[d]);
});
t('markAll only touches unmarked', () => {
  const { db } = fixture(); const d = '2026-12-14';
  K.setStatus(db, d, K.dayPlan(db, d).items[0], 'A'); assert.strictEqual(K.markAll(db, d, 'P'), 2);
  assert.strictEqual(K.dayPlan(db, d).items[0].st, 'A');
});
t('carry-over base counts', () => {
  const { db, m } = fixture(); K.updateSubject(db, m.id, { baseAtt: 18, baseTot: 20 });
  assert.deepStrictEqual([K.summary(db).per[m.id].att, K.summary(db).per[m.id].tot], [18, 20]);
});
t('per-subject target overrides global', () => {
  const { db, m } = fixture(); K.updateSubject(db, m.id, { baseAtt: 8, baseTot: 10, target: 80 });
  assert.strictEqual(K.summary(db).per[m.id].target, 80); assert.strictEqual(K.summary(db).per[m.id].bunk, 0);
});
t('deleteSubject purges timetable + records', () => {
  const { db, m } = fixture(); K.setStatus(db, '2026-12-14', K.dayPlan(db, '2026-12-14').items[0], 'P');
  K.deleteSubject(db, m.id); assert.strictEqual(db.timetable[1].length, 1); assert.strictEqual(Object.keys(db.records).length, 0);
});
t('history is cumulative', () => {
  const { db, m } = fixture();
  K.setStatus(db, '2026-12-14', K.dayPlan(db, '2026-12-14').items[0], 'P');
  K.setStatus(db, '2026-12-21', K.dayPlan(db, '2026-12-21').items[0], 'A');
  const h = K.history(db, m.id); assert.deepStrictEqual(h.map((x) => x.pct), [100, 50]);
});
t('streak skips empty/holiday days, breaks on absence', () => {
  const { db } = fixture();
  K.markAll(db, '2026-12-14', 'P'); K.markAll(db, '2026-12-21', 'P'); K.setHoliday(db, '2026-12-17', 'x');
  assert.strictEqual(K.streak(db, '2026-12-22'), 2);
  K.setStatus(db, '2026-12-21', K.dayPlan(db, '2026-12-21').items[0], 'A'); assert.strictEqual(K.streak(db, '2026-12-22'), 0);
});

console.log('timetable helpers');
t('suggestSlot skips lunch & fits before lunch', () => {
  const db = K.blank(); db.settings.lunch = { on: true, start: '13:00', end: '13:45' };
  assert.deepStrictEqual(K.suggestSlot(db, 1), { start: '10:00', end: '10:50' });
  const m = K.addSubject(db, { name: 'M' });
  K.addEntry(db, 1, { sid: m.id, start: '12:30', end: '13:00' });
  assert.deepStrictEqual(K.suggestSlot(db, 1), { start: '13:45', end: '14:35' });
  db.timetable[1] = []; K.addEntry(db, 1, { sid: m.id, start: '12:00', end: '12:30' });
  assert.deepStrictEqual(K.suggestSlot(db, 1), { start: '12:30', end: '13:00' }); // trimmed at lunch
});
t('validateEntry', () => {
  const { db, m } = fixture();
  assert(!K.validateEntry(db, 1, { start: '11:00', end: '10:00' }, null).ok);
  assert.strictEqual(K.validateEntry(db, 1, { start: '10:30', end: '11:00' }, null).warnings.length, 2);
  assert.strictEqual(K.validateEntry(db, 1, { start: '12:00', end: '12:50' }, null).warnings.length, 0);
  assert.strictEqual(K.validateEntry(db, 1, { start: '13:30', end: '14:30' }, null).warnings.some((w) => /Lunch/.test(w)), true);
});

console.log('projection / planner');
t('projection math', () => {
  const { db, m } = fixture(); db.settings.semEnd = '2026-12-28'; // two more Mondays after 14th: 14th(unmarked),21,28
  K.updateSubject(db, m.id, { baseAtt: 15, baseTot: 20 });
  const p = K.projection(db, m.id, '2026-12-14');
  assert.strictEqual(p.rem, 9); // 3 Mondays * (1 + 2 weight)
  // total 29; need 75% -> 21.75 => att >= 22 -> must attend 7 of 9, can miss 2
  assert.strictEqual(p.canMiss, 2); assert.strictEqual(p.mustAttend, 7); assert(p.reachable);
  assert.strictEqual(K.projection(db, m.id, '2027-01-05').rem, 0);
  db.settings.semEnd = ''; assert.strictEqual(K.projection(db, m.id, '2026-12-14'), null);
});
t('projection unreachable', () => {
  const { db, m } = fixture(); db.settings.semEnd = '2026-12-14'; K.updateSubject(db, m.id, { baseAtt: 0, baseTot: 30 });
  assert.strictEqual(K.projection(db, m.id, '2026-12-14').reachable, false);
});
t('holiday reduces remaining', () => {
  const { db, m } = fixture(); db.settings.semEnd = '2026-12-28';
  const before = K.remaining(db, '2026-12-14', m.id); K.setHoliday(db, '2026-12-21', 'x'); assert.strictEqual(K.remaining(db, '2026-12-14', m.id), before - 3);
});
t('planner', () => {
  const { db, m, p } = fixture(); K.updateSubject(db, m.id, { baseAtt: 19, baseTot: 20 }); K.updateSubject(db, p.id, { baseAtt: 3, baseTot: 4 });
  const pl = K.plannerFor(db, '2026-12-14'); const rm = pl.rows.find((r) => r.sid === m.id), rp = pl.rows.find((r) => r.sid === p.id);
  assert.strictEqual(rm.n, 3); assert.strictEqual(rm.ok, true); assert.strictEqual(rp.ok, false); assert.strictEqual(pl.allSafe, false);
});

console.log('backup');
t('export -> import roundtrip', () => {
  const db = K.sampleData('2026-12-19'); const r = K.parseImport(K.exportBackup(db));
  assert(r.ok); assert.deepStrictEqual(r.db.subjects, db.subjects); assert.deepStrictEqual(r.db.records, db.records); assert.deepStrictEqual(r.db.timetable, db.timetable);
  assert.deepStrictEqual(K.summary(r.db).overall, K.summary(db).overall);
});
t('import rejects junk', () => {
  assert(!K.parseImport('nope').ok); assert(!K.parseImport('[]').ok); assert(!K.parseImport('{"hello":1}').ok); assert(!K.parseImport('{"app":"Other","data":{"subjects":[]}}').ok);
  assert(K.parseImport('{"subjects":[]}').ok); // bare db accepted
});
t('merge', () => {
  const a = fixture(); const bdb = K.clone(a.db); const d = '2026-12-14';
  K.setStatus(bdb, d, K.dayPlan(bdb, d).items[0], 'P'); K.setStatus(bdb, '2026-12-21', K.dayPlan(bdb, '2026-12-21').items[1], 'A');
  K.setStatus(a.db, d, K.dayPlan(a.db, d).items[1], 'P');
  const out = K.merge(a.db, bdb); assert.strictEqual(K.counts(out).marks, 3); assert.strictEqual(out.subjects.length, 2); assert.strictEqual(out.timetable[1].length, 3);
});
t('csv', () => { const csv = K.toCSV(K.sampleData('2026-12-19')); assert(csv.split('\n').length > 20); assert(/^Date,Day,Start,End,Subject/.test(csv)); assert(/Holiday: Fest break/.test(csv)); });
t('sample data sane', () => { const s = K.summary(K.sampleData('2026-12-19')); assert(s.overall.tot > 40); assert(s.overall.pct > 50 && s.overall.pct < 100); });

console.log(`\n${n} passed`);
