package com.iamhk10.kec

import com.iamhk10.kec.core.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CoreTest {

    private val MON = LocalDate.of(2026, 12, 14) // a Monday
    private val NEXT_MON = LocalDate.of(2026, 12, 21)

    private class Fx(var db: Db, val m: Subject, val p: Subject)

    private fun fixture(): Fx {
        var db = Db()
        val (d1, m) = Core.addSubject(db, Subject("", "Maths"))
        val (d2, p) = Core.addSubject(d1, Subject("", "Physics"))
        db = d2
        db = Core.addEntry(db, 1, m!!.id, 600, 650, "", 1)
        db = Core.addEntry(db, 1, p!!.id, 650, 700, "", 1)
        db = Core.addEntry(db, 1, m.id, 14 * 60, 15 * 60 + 30, "", 2)
        return Fx(db, m, p)
    }

    // ---------------------------------------------------------------- maths

    @Test fun exactlyAtTargetIsEdge() {
        val a = Core.advice(3, 4, 75)
        assertEquals(AdviceState.EDGE, a.state); assertEquals(0, a.bunk)
    }

    @Test fun safeBunkCounts() {
        assertEquals(2, Core.advice(9, 10, 75).bunk)
        assertEquals(4, Core.advice(18, 20, 75).bunk)
    }

    @Test fun bunkAndRecoveryAreExactAndMinimal() {
        for (tot in 1..60) for (att in 0..tot) for (tg in listOf(50, 60, 75, 80, 85, 90, 99, 100)) {
            val a = Core.advice(att, tot, tg)
            if (a.state == AdviceState.SAFE || a.state == AdviceState.EDGE) {
                assertTrue("after bunk $att/$tot@$tg", att * 100 >= tg * (tot + a.bunk))
                assertTrue("bunk not maximal $att/$tot@$tg", att * 100 < tg * (tot + a.bunk + 1))
            } else if (a.state == AdviceState.LOW) {
                if (tg == 100) { assertNull(a.need); continue }
                val y = a.need!!
                assertTrue("recovery fails $att/$tot@$tg", (att + y) * 100 >= tg * (tot + y))
                assertTrue("recovery not minimal $att/$tot@$tg", (att + y - 1) * 100 < tg * (tot + y - 1))
            }
        }
    }

    @Test fun recoveryExamples() {
        assertEquals(6, Core.advice(6, 10, 75).need)
        assertEquals(15, Core.advice(0, 5, 75).need)
        assertEquals(12, Core.advice(30, 44, 75).need)
    }

    @Test fun zeroClassesAndHundredTarget() {
        assertEquals(AdviceState.NONE, Core.advice(0, 0, 75).state)
        assertEquals(AdviceState.EDGE, Core.advice(5, 5, 100).state)
        assertNull(Core.advice(4, 5, 100).need)
    }

    @Test fun percentTruncates() {
        assertEquals("74.9%", Core.fmtPct(74.99))
        assertEquals("75%", Core.fmtPct(75.0))
        assertEquals("100%", Core.fmtPct(100.0))
        assertEquals("—", Core.fmtPct(null))
        assertEquals("82.4%", Core.fmtPct(82.46))
    }

    @Test fun whatIf() {
        assertEquals(60.0, Core.whatIf(3, 4, 0, 1)!!, 1e-9)
        assertNull(Core.whatIf(0, 0, 0, 0))
    }

    @Test fun timeFormatting() {
        assertEquals("1:05 PM", Core.fmtTime(13 * 60 + 5, false))
        assertEquals("12:30 AM", Core.fmtTime(30, false))
        assertEquals("09:00", Core.fmtTime(9 * 60, true))
        assertNull(Backup.parseTime("25:00"))
        assertNull(Backup.parseTime("9"))
        assertEquals(13 * 60 + 45, Backup.parseTime("13:45"))
    }

    @Test fun dayOfWeekIsSundayZero() {
        assertEquals(6, Core.dow(LocalDate.of(2026, 12, 19)))
        assertEquals(0, Core.dow(LocalDate.of(2026, 12, 20)))
        assertEquals(1, Core.dow(MON))
    }

    // ---------------------------------------------------------------- sanitize

    @Test fun garbageBecomesValidDb() {
        for (g in listOf("{}", "{\"subjects\":\"no\",\"records\":5,\"settings\":4}", "{\"settings\":{\"target\":-5,\"days\":[],\"lunch\":{\"start\":\"zz\"}}}")) {
            val d = Backup.sanitize(JSONObject(g))
            assertTrue(d.settings.target in 1..100)
            assertTrue(d.settings.days.isNotEmpty())
            assertEquals(7, d.timetable.size)
        }
        assertEquals(Db().timetable.keys, Backup.sanitize(null).timetable.keys)
    }

    @Test fun dropsOrphansAndFixesValues() {
        val d = Backup.sanitize(
            JSONObject(
                """{
                "subjects":[{"id":"s1","name":" Math ","baseAtt":9,"baseTot":4,"target":500},{"id":"s1","name":"Dup id"},{"name":""}],
                "timetable":{"1":[{"id":"e1","sid":"s1","start":"10:00","end":"09:00"},{"id":"e2","sid":"nope","start":"10:00","end":"11:00"},{"id":"e3","sid":"s1","start":"11:00","end":"12:00","w":99}]},
                "records":{"2026-13-45":{"holiday":true},"2026-12-01":{"slots":{"e3":{"sid":"s1","st":"X"},"e4":{"sid":"s1","st":"P"}},"extras":[{"sid":"zz","st":"P"}]}}
            }""",
            ),
        )
        assertEquals(2, d.subjects.size)
        assertEquals("Math", d.subjects[0].name)
        assertEquals(4, d.subjects[0].baseAtt)
        assertEquals(100, d.subjects[0].target)
        assertNotEquals(d.subjects[0].id, d.subjects[1].id)
        assertEquals(1, d.timetable[1]!!.size)
        assertEquals(1, d.timetable[1]!![0].w)
        assertEquals(setOf(LocalDate.of(2026, 12, 1)), d.records.keys)
        assertEquals(setOf("e4"), d.records.getValue(LocalDate.of(2026, 12, 1)).slots.keys)
    }

    // ---------------------------------------------------------------- stats / marking

    @Test fun countingRules() {
        val f = fixture()
        var items = Core.dayPlan(f.db, MON).items
        assertEquals(3, items.size)
        var db = Core.setStatus(f.db, MON, items[0], Status.P)
        db = Core.setStatus(db, MON, Core.dayPlan(db, MON).items[1], Status.A)
        db = Core.setStatus(db, MON, Core.dayPlan(db, MON).items[2], Status.D)
        var s = Core.summary(db)
        assertEquals(3 to 3, s.per[f.m.id]!!.att to s.per[f.m.id]!!.tot) // 1 P + 2 (duty counts, weight 2)
        assertEquals(0 to 1, s.per[f.p.id]!!.att to s.per[f.p.id]!!.tot)
        db = db.copy(settings = db.settings.copy(dutyCounts = false)); s = Core.summary(db)
        assertEquals(1 to 1, s.per[f.m.id]!!.att to s.per[f.m.id]!!.tot) // duty leave excluded entirely
        db = Core.setStatus(db, MON, Core.dayPlan(db, MON).items[1], Status.C); s = Core.summary(db)
        assertEquals(0, s.per[f.p.id]!!.tot)
        assertNull(s.per[f.p.id]!!.pct)
    }

    @Test fun holidayExcludesButIsReversible() {
        val f = fixture()
        var db = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[0], Status.A)
        assertEquals(1, Core.summary(db).per[f.m.id]!!.tot)
        db = Core.setHoliday(db, MON, "Diwali"); assertEquals(0, Core.summary(db).per[f.m.id]!!.tot)
        db = Core.setHoliday(db, MON, ""); assertEquals(1, Core.summary(db).per[f.m.id]!!.tot)
    }

    @Test fun timetableEditDoesNotRewriteHistory() {
        val f = fixture()
        var db = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[0], Status.P)
        db = Core.deleteEntry(db, 1, db.timetable[1]!![0].id)
        assertEquals(1, Core.summary(db).per[f.m.id]!!.att)
        val orphan = Core.dayPlan(db, MON).items.first { it.orphan }
        assertEquals(Status.P, orphan.st)
        db = Core.setStatus(db, MON, orphan, null)
        assertEquals(0, Core.summary(db).per[f.m.id]!!.att)
    }

    @Test fun swapAndUndoSwap() {
        val f = fixture()
        var db = Core.swapSlot(f.db, MON, Core.dayPlan(f.db, MON).items[0], f.p.id)
        var it = Core.dayPlan(db, MON).items[0]
        assertTrue(it.swapped); assertEquals(f.p.id, it.sid); assertNull(it.st)
        db = Core.setStatus(db, MON, it, Status.P)
        assertEquals(1, Core.summary(db).per[f.p.id]!!.att)
        assertEquals(0, Core.summary(db).per[f.m.id]!!.tot)
        it = Core.dayPlan(db, MON).items[0]
        db = Core.setStatus(db, MON, it, null) // unmark but keep the swap
        it = Core.dayPlan(db, MON).items[0]
        assertTrue(it.swapped); assertNull(it.st)
        db = Core.swapSlot(db, MON, it, f.m.id)
        assertFalse(Core.dayPlan(db, MON).items[0].swapped)
        assertEquals(0, Core.counts(db).marks)
    }

    @Test fun extraClass() {
        val f = fixture()
        val saturday = LocalDate.of(2026, 12, 19)
        val off = f.db.copy(settings = f.db.settings.copy(days = listOf(1, 2, 3, 4, 5)))
        assertFalse(Core.dayPlan(off, saturday).working)
        var db = Core.addExtra(off, saturday, f.m.id, Status.P, 1, 540, 600)
        assertEquals(1, Core.summary(db).per[f.m.id]!!.att)
        db = Core.setStatus(db, saturday, Core.dayPlan(db, saturday).items[0], null)
        assertEquals(0, Core.summary(db).per[f.m.id]!!.tot)
        assertFalse(db.records.containsKey(saturday))
    }

    @Test fun sundayIsAlwaysAHoliday() {
        val f = fixture()
        val sunday = LocalDate.of(2026, 12, 20)
        val withSunday = f.db.copy(settings = f.db.settings.copy(days = listOf(0, 1, 2, 3, 4, 5, 6)))
        assertFalse(Core.isWorking(withSunday, sunday))
        val plan = Core.dayPlan(withSunday, sunday)
        assertTrue(plan.sunday); assertTrue(plan.items.isEmpty())
        // nothing can be changed on a Sunday
        assertEquals(withSunday, Core.addExtra(withSunday, sunday, f.m.id, Status.P, 1, 540, 600))
        assertEquals(withSunday, Core.setHoliday(withSunday, sunday, "x"))
        assertEquals(withSunday, Core.setNote(withSunday, sunday, "x"))
        assertEquals(DayStatus.HOLIDAY, Core.dayStatus(withSunday, sunday))
        // holiday ranges skip it
        val (db, n) = Core.holidayRange(withSunday, LocalDate.of(2026, 12, 19), LocalDate.of(2026, 12, 21), "Fest", false)
        assertEquals(2, n); assertFalse(db.records.containsKey(sunday))
        // importing days:[0..6] drops Sunday
        val d = com.iamhk10.kec.core.Backup.sanitize(org.json.JSONObject("{\"settings\":{\"days\":[0,1,2]}}"))
        assertEquals(listOf(1, 2), d.settings.days)
    }

    @Test fun markAllOnlyTouchesUnmarked() {
        val f = fixture()
        val db = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[0], Status.A)
        val (next, n) = Core.markAll(db, MON, Status.P)
        assertEquals(2, n)
        assertEquals(Status.A, Core.dayPlan(next, MON).items[0].st)
    }

    @Test fun carryOverAndPerSubjectTarget() {
        val f = fixture()
        var db = Core.updateSubject(f.db, f.m.copy(baseAtt = 18, baseTot = 20))
        assertEquals(18 to 20, Core.summary(db).per[f.m.id]!!.att to Core.summary(db).per[f.m.id]!!.tot)
        db = Core.updateSubject(db, f.m.copy(baseAtt = 8, baseTot = 10, target = 80))
        val st = Core.summary(db).per[f.m.id]!!
        assertEquals(80, st.target); assertEquals(0, st.advice.bunk)
    }

    @Test fun deleteSubjectPurgesEverything() {
        val f = fixture()
        var db = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[0], Status.P)
        db = Core.deleteSubject(db, f.m.id)
        assertEquals(1, db.timetable[1]!!.size)
        assertEquals(0, db.records.size)
    }

    @Test fun historyIsCumulative() {
        val f = fixture()
        var db = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[0], Status.P)
        db = Core.setStatus(db, NEXT_MON, Core.dayPlan(db, NEXT_MON).items[0], Status.A)
        assertEquals(listOf(100.0, 50.0), Core.history(db, f.m.id).map { it.pct })
    }

    @Test fun streakSkipsEmptyAndHolidayBreaksOnAbsence() {
        val f = fixture()
        var db = Core.markAll(f.db, MON, Status.P).first
        db = Core.markAll(db, NEXT_MON, Status.P).first
        db = Core.setHoliday(db, LocalDate.of(2026, 12, 17), "x")
        assertEquals(2, Core.streak(db, LocalDate.of(2026, 12, 22)))
        db = Core.setStatus(db, NEXT_MON, Core.dayPlan(db, NEXT_MON).items[0], Status.A)
        assertEquals(0, Core.streak(db, LocalDate.of(2026, 12, 22)))
    }

    // ---------------------------------------------------------------- timetable helpers

    @Test fun suggestSlotSkipsLunch() {
        var db = Db()
        assertEquals(600 to 650, Core.suggestSlot(db, 1))
        val (d, m) = Core.addSubject(db, Subject("", "M"))
        db = Core.addEntry(d, 1, m!!.id, 12 * 60 + 30, 13 * 60, "", 1)
        assertEquals(14 * 60 to 14 * 60 + 50, Core.suggestSlot(db, 1)) // 13:00-13:50 would cross lunch -> after lunch
        db = Core.clearDay(db, 1)
        db = Core.addEntry(db, 1, m.id, 12 * 60, 12 * 60 + 30, "", 1)
        assertEquals(12 * 60 + 30 to 13 * 60 + 20, Core.suggestSlot(db, 1)) // ends exactly at lunch
        // a 3-hour lab never straddles lunch
        assertEquals(600 to 780, Core.suggestSlot(Db(), 2, 180))
        db = Core.clearDay(db, 1)
        db = Core.addEntry(db, 1, m.id, 10 * 60, 11 * 60, "", 1)
        assertEquals(14 * 60 to 17 * 60, Core.suggestSlot(db, 1, 180))
    }

    @Test fun defaultLunchIsTwentyPastOneToTwo() {
        val l = Db().settings.lunch
        assertEquals(13 * 60 + 20, l.start); assertEquals(14 * 60, l.end); assertEquals(40, l.end - l.start)
    }

    @Test fun lectureAndLabLengths() {
        val (d, lec) = Core.addSubject(Db(), Subject("", "Maths"))
        val (db, lab) = Core.addSubject(d, Subject("", "Phy Lab", kind = SubjectKind.LAB, labW = 1))
        assertEquals(50, Core.entryLength(db, lec, 1))
        assertEquals(100, Core.entryLength(db, lec, 2))        // two lectures = 100 min
        assertEquals(2, Core.entryWeight(lec, 2))              // ...and 2 attendance
        assertEquals(180, Core.entryLength(db, lab, 1))        // a lab is 3 hours
        assertEquals(1, Core.entryWeight(lab, 1))
        val db3 = Core.updateSubject(db, lab!!.copy(labW = 3))
        assertEquals(3, Core.entryWeight(db3.subject(lab.id), 1))
        assertEquals(SubjectKind.LAB, db3.subject(lab.id)!!.kind)
    }

    @Test fun validateEntry() {
        val f = fixture()
        assertFalse(Core.validateEntry(f.db, 1, 660, 600, null).ok)
        assertEquals(2, Core.validateEntry(f.db, 1, 630, 660, null).warnings.size) // overlaps both morning slots
        assertEquals(0, Core.validateEntry(f.db, 1, 12 * 60, 12 * 60 + 50, null).warnings.size)
        assertTrue(Core.validateEntry(f.db, 1, 13 * 60 + 30, 14 * 60 + 30, null).warnings.any { it.contains("lunch") })
    }

    // ---------------------------------------------------------------- projection / planner

    @Test fun projectionMath() {
        val f = fixture()
        var db = f.db.copy(settings = f.db.settings.copy(semEnd = LocalDate.of(2026, 12, 28)))
        db = Core.updateSubject(db, f.m.copy(baseAtt = 15, baseTot = 20))
        val p = Core.projection(db, f.m.id, MON)!!
        assertEquals(9, p.rem) // 3 Mondays x (1 + 2)
        assertEquals(2, p.canMiss); assertEquals(7, p.mustAttend); assertTrue(p.reachable)
        assertEquals(0, Core.projection(db, f.m.id, LocalDate.of(2027, 1, 5))!!.rem)
        assertNull(Core.projection(db.copy(settings = db.settings.copy(semEnd = null)), f.m.id, MON))
    }

    @Test fun projectionUnreachable() {
        val f = fixture()
        var db = f.db.copy(settings = f.db.settings.copy(semEnd = MON))
        db = Core.updateSubject(db, f.m.copy(baseAtt = 0, baseTot = 30))
        assertFalse(Core.projection(db, f.m.id, MON)!!.reachable)
    }

    @Test fun holidayReducesRemaining() {
        val f = fixture()
        val db = f.db.copy(settings = f.db.settings.copy(semEnd = LocalDate.of(2026, 12, 28)))
        val before = Core.remaining(db, MON, f.m.id)!!
        assertEquals(before - 3, Core.remaining(Core.setHoliday(db, NEXT_MON, "x"), MON, f.m.id))
    }

    @Test fun planner() {
        val f = fixture()
        var db = Core.updateSubject(f.db, f.m.copy(baseAtt = 19, baseTot = 20))
        db = Core.updateSubject(db, f.p.copy(baseAtt = 3, baseTot = 4))
        val pl = Core.plannerFor(db, MON)
        val rm = pl.rows.first { it.sid == f.m.id }
        val rp = pl.rows.first { it.sid == f.p.id }
        assertEquals(3, rm.n); assertTrue(rm.ok); assertFalse(rp.ok); assertFalse(pl.allSafe)
    }

    // ---------------------------------------------------------------- backup

    @Test fun exportImportRoundtrip() {
        val db = Core.sampleData(LocalDate.of(2026, 12, 19))
        val r = Backup.parseImport(Backup.export(db))
        assertTrue(r.ok)
        val back = r.db!!
        assertEquals(db.subjects, back.subjects)
        assertEquals(db.records, back.records)
        assertEquals(db.timetable, back.timetable)
        assertEquals(db.settings.semEnd, back.settings.semEnd)
        assertEquals(Core.summary(db).overall, Core.summary(back).overall)
        // the compact storage format roundtrips too
        val again = Backup.sanitize(JSONObject(Backup.toStorage(db)))
        assertEquals(db.records, again.records)
    }

    @Test fun importRejectsJunkButAcceptsBareDb() {
        assertFalse(Backup.parseImport("nope").ok)
        assertFalse(Backup.parseImport("{\"hello\":1}").ok)
        assertFalse(Backup.parseImport("{\"app\":\"Other\",\"data\":{\"subjects\":[]}}").ok)
        assertTrue(Backup.parseImport("{\"subjects\":[]}").ok)
    }

    @Test fun websiteBackupImports() {
        // shape produced by the KEC website
        val web = """{"app":"KEC","v":1,"exportedAt":"2026-12-19T10:00:00.000Z","data":{"app":"KEC","v":1,
            "settings":{"theme":"amoled","accent":"maroon","target":80,"lunch":{"on":true,"start":"13:00","end":"13:45"},"days":[1,2,3,4,5,6],"semStart":"","semEnd":"2027-02-27","periodLen":50,"dutyCounts":true,"h24":false,"anim":true,"haptics":true,"name":"Himanshu","lastBackup":0,"created":1766000000000},
            "subjects":[{"id":"a1","name":"Maths","code":"MA101","teacher":"","color":"#c0392b","target":null,"baseAtt":0,"baseTot":0}],
            "timetable":{"0":[],"1":[{"id":"t1","sid":"a1","start":"10:00","end":"10:50","room":"R-1","w":1}],"2":[],"3":[],"4":[],"5":[],"6":[]},
            "records":{"2026-12-14":{"slots":{"t1":{"sid":"a1","st":"P","w":1,"start":"10:00","end":"10:50"}},"extras":[],"note":"","holiday":""}}}}"""
        val r = Backup.parseImport(web)
        assertTrue(r.error, r.ok)
        val d = r.db!!
        assertEquals(ThemeMode.AMOLED, d.settings.theme); assertEquals(Accent.MAROON, d.settings.accent); assertEquals(80, d.settings.target)
        assertEquals(LocalDate.of(2027, 2, 27), d.settings.semEnd)
        assertEquals(1, d.subjects.size); assertEquals(1, d.timetable[1]!!.size)
        assertEquals(Status.P, d.records.getValue(MON).slots["t1"]!!.st)
    }

    @Test fun merge() {
        val f = fixture()
        var other = f.db
        other = Core.setStatus(other, MON, Core.dayPlan(other, MON).items[0], Status.P)
        other = Core.setStatus(other, NEXT_MON, Core.dayPlan(other, NEXT_MON).items[1], Status.A)
        val mine = Core.setStatus(f.db, MON, Core.dayPlan(f.db, MON).items[1], Status.P)
        val out = Core.merge(mine, other)
        assertEquals(3, Core.counts(out).marks)
        assertEquals(2, out.subjects.size)
        assertEquals(3, out.timetable[1]!!.size)
    }

    @Test fun csvAndSampleData() {
        val db = Core.sampleData(LocalDate.of(2026, 12, 19))
        val csv = Core.toCSV(db)
        assertTrue(csv.lines().size > 20)
        assertTrue(csv.startsWith("Date,Day,Start,End,Subject"))
        assertTrue(csv.contains("Holiday: Fest break"))
        val s = Core.summary(db)
        assertTrue(s.overall.tot > 40)
        assertTrue(s.overall.pct!! > 50 && s.overall.pct!! < 100)
    }

    // ---------------------------------------------------------------- biometric / report / semester prompt

    @Test fun biometricTracking() {
        val f = fixture()
        val mon = LocalDate.of(2026, 12, 14); val tue = mon.plusDays(1); val sun = LocalDate.of(2026, 12, 20)
        var db = Core.setBio(f.db, mon, Bio(true, 9 * 60 + 30, 16 * 60))
        db = Core.setBio(db, tue, Bio(false))
        db = Core.setBio(db, sun, Bio(true)) // ignored: Sunday
        val st = Core.bioStat(db)
        assertEquals(1, st.present); assertEquals(1, st.absent); assertEquals(50.0, st.pct!!, 0.001)
        assertFalse(db.records.containsKey(sun))
        // holidays are not counted
        val hol = Core.setHoliday(db, tue, "Fest")
        assertEquals(1, Core.bioStat(hol).total)
        // survives backup round-trip and merge
        val back = com.iamhk10.kec.core.Backup.parseImport(com.iamhk10.kec.core.Backup.export(db)).db!!
        assertEquals(Bio(true, 9 * 60 + 30, 16 * 60), back.records[mon]!!.bio)
        assertEquals(Bio(false), back.records[tue]!!.bio)
        assertEquals(2, Core.bioStat(Core.merge(f.db, db)).total)
    }

    @Test fun monthReportTotals() {
        val f = fixture()
        val d = LocalDate.of(2026, 12, 14) // Monday
        var db = f.db
        val plan = Core.dayPlan(db, d)
        db = Core.setStatus(db, d, plan.items[0], Status.P)
        db = Core.setStatus(db, d, plan.items[1], Status.A)
        db = Core.setBio(db, d, Bio(true))
        db = Core.setHoliday(db, d.plusDays(1), "Fest")
        val r = Core.monthReport(db, java.time.YearMonth.of(2026, 12))
        assertEquals(1, r.p); assertEquals(1, r.a); assertEquals(1, r.att); assertEquals(2, r.tot)
        assertEquals(50.0, r.pct!!, 0.001)
        assertEquals(1, r.bio.present); assertEquals(1, r.holidays.size); assertEquals(1, r.daysMarked)
        assertTrue(Core.reportText(db, r).contains("December 2026"))
        assertFalse(Core.monthReport(db, java.time.YearMonth.of(2026, 11)).hasData)
        assertEquals(listOf(java.time.YearMonth.of(2026, 12)), Core.reportMonths(db, LocalDate.of(2026, 12, 20)))
    }

    @Test fun semesterPromptOnlyBeforeFirstMark() {
        val f = fixture()
        val fresh = Db(settings = f.db.settings, subjects = f.db.subjects, timetable = f.db.timetable)
        assertTrue(Core.needsSemesterPrompt(fresh))
        assertFalse(Core.needsSemesterPrompt(fresh.copy(settings = fresh.settings.copy(semPrompted = true))))
        assertFalse(Core.needsSemesterPrompt(fresh.copy(settings = fresh.settings.copy(semStart = LocalDate.of(2026, 8, 1)))))
        val d = LocalDate.of(2026, 12, 14)
        assertFalse(Core.needsSemesterPrompt(Core.setBio(fresh, d, Bio(true))))
    }

    @Test fun newSettingsRoundTrip() {
        val f = fixture()
        val s = f.db.settings.copy(nick = "Him", roll = "21", reg = "R-1", branch = "EEE", college = "KEC", bioTarget = 80, semPrompted = true, labLen = 170, lastMonthPrompt = "2026-12")
        val db = Core.updateSubject(f.db.copy(settings = s), f.m.copy(kind = SubjectKind.LAB, labW = 2))
        val back = com.iamhk10.kec.core.Backup.parseImport(com.iamhk10.kec.core.Backup.export(db)).db!!
        assertEquals(s, back.settings.copy(created = s.created, lastBackup = s.lastBackup))
        assertEquals(SubjectKind.LAB, back.subject(f.m.id)!!.kind); assertEquals(2, back.subject(f.m.id)!!.labW)
    }
}
