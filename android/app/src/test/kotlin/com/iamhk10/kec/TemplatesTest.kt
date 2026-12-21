package com.iamhk10.kec

import com.iamhk10.kec.core.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TemplatesTest {
    private fun dir() = File("src/main/assets/timetables")

    @Test fun everyShippedTimetableIsValid() {
        val files = dir().listFiles { f -> f.extension == "json" }.orEmpty()
        assertTrue("no timetable files found in ${dir().absolutePath}", files.isNotEmpty())
        val ids = HashSet<String>()
        for (f in files) {
            val r = Templates.parse(f.readText())
            assertTrue("${f.name}: ${r.errors}", r.template != null)
            assertTrue("${f.name}: duplicate id ${r.template!!.id}", ids.add(r.template!!.id))
            val lv = Branches.level(r.template!!.level)!!
            assertTrue("${f.name}: branch '${r.template!!.branch}' is not in the ${lv.id} list", lv.branches.any { it.equals(r.template!!.branch, true) })
        }
    }

    @Test fun demoEeeLoadsIntoAnEmptyApp() {
        val t = Templates.parse(File(dir(), "eee-sem5-demo.json").readText()).template!!
        val db = Templates.apply(Db(), t)
        assertEquals(7, db.subjects.size)
        assertEquals("EEE", db.settings.branch)
        assertEquals(13 * 60 + 20, db.settings.lunch.start)
        assertTrue(db.timetable[0].orEmpty().isEmpty()) // Sunday stays empty
        val tue = db.timetable[2].orEmpty()
        assertEquals(2, tue.first().w) // double lecture
        val lab = tue.last()
        assertEquals(180, lab.end - lab.start)
        assertEquals(SubjectKind.LAB, db.subject(lab.sid)!!.kind)
        for (d in 1..6) assertTrue(db.timetable[d].orEmpty().isNotEmpty())
    }

    @Test fun badTemplatesAreRejected() {
        val bad = """{"id":"x","title":"t","branch":"EEE","subjects":[{"key":"a","name":"A"}],
            "lunch":{"start":"13:20","end":"14:00"},
            "timetable":{"1":[{"subject":"a","start":"10:00","end":"11:00"},{"subject":"a","start":"10:30","end":"11:30"},{"subject":"a","start":"13:00","end":"14:30"},{"subject":"zz","start":"15:00","end":"16:00"}],"0":[]}}"""
        val r = Templates.parse(bad)
        assertNull(r.template)
        assertTrue(r.errors.any { it.contains("overlap") })
        assertTrue(r.errors.any { it.contains("lunch") })
        assertTrue(r.errors.any { it.contains("unknown subject") })
        assertTrue(r.errors.any { it.contains("Sunday") })
    }

    @Test fun applyingReplacesOldSubjectsAndTheirMarks() {
        val t = Templates.parse(File(dir(), "eee-sem5-demo.json").readText()).template!!
        val old = Core.sampleData(java.time.LocalDate.of(2026, 12, 21))
        assertTrue(old.records.isNotEmpty())
        val db = Templates.apply(old, t)
        assertTrue(db.subjects.none { s -> old.subjects.any { it.id == s.id } })
        assertTrue(db.records.values.all { r -> r.slots.isEmpty() && r.extras.isEmpty() })
        assertTrue(db.records.values.any { it.bio != null }) // biometric record stays
    }

    @Test fun branchListsCoverTheRequestedBranches() {
        val engg = Branches.level("engg")!!.branches
        for (b in listOf("EEE", "EE", "MSM", "ME", "CE", "CSE", "IT")) assertTrue(b, b in engg)
        assertTrue(Branches.LEVELS.map { it.id }.containsAll(listOf("engg", "poly", "iti", "iit")))
    }

    // ---------------------------------------------------------------- GPA

    private fun course(c: Double, gp: Double) = GpaCourse(Core.uid(), "x", c, "", gp, true)

    @Test fun sgpaAndCgpa() {
        val s1 = GpaSem("a", "Sem 1", listOf(course(4.0, 9.0), course(3.0, 8.0), course(2.0, 10.0)))
        assertEquals((36.0 + 24.0 + 20.0) / 9.0, Gpa.sgpa(s1)!!, 1e-9)
        val s2 = GpaSem("b", "Sem 2", listOf(course(4.0, 7.0), course(4.0, 0.0))) // a failed course still counts its credits
        assertEquals(3.5, Gpa.sgpa(s2)!!, 1e-9)
        val c = Gpa.cgpa(listOf(s1, s2))!!
        assertEquals((80.0 + 28.0) / 17.0, c, 1e-9)
        val quick = GpaSem("q", "Sem 0", quickSgpa = 8.0, quickCredits = 20.0)
        assertEquals((80.0 + 28.0 + 160.0) / 37.0, Gpa.cgpa(listOf(s1, s2, quick))!!, 1e-9)
    }

    @Test fun ungradedCoursesAreIgnoredAndEmptyIsNull() {
        val s = GpaSem("a", "S", listOf(GpaCourse("1", "A", 4.0, "", 0.0, false), course(2.0, 9.0)))
        assertEquals(9.0, Gpa.sgpa(s)!!, 1e-9)
        assertNull(Gpa.sgpa(GpaSem("b", "S")))
        assertNull(Gpa.cgpa(emptyList()))
    }

    @Test fun targetPlanner() {
        val need = Gpa.neededSgpa(7.5, 80.0, 20.0, 8.0)!!
        assertEquals(10.0, need, 1e-9)
        assertEquals(8.0, Gpa.cgpaAfter(7.5, 80.0, 20.0, 10.0)!!, 1e-9)
        assertEquals(71.25, Gpa.percent(7.5, 9.5)!!, 1e-9)
    }

    @Test fun gpaSurvivesBackup() {
        val db = Db(gpa = listOf(GpaSem("a", "Sem 1", listOf(GpaCourse("c1", "Maths", 4.0, "A", 8.0, true))), GpaSem("b", "Sem 2", quickSgpa = 8.2, quickCredits = 22.0)))
        val back = Backup.sanitize(Backup.toJson(db))
        assertEquals(db.gpa, back.gpa)
        assertEquals("o10", back.settings.gradeScale)
    }
}
