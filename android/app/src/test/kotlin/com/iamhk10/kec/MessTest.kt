package com.iamhk10.kec

import com.iamhk10.kec.core.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MessTest {
    private val start = LocalDate.of(2026, 7, 1)
    private fun fee(days: Int = 180, from: LocalDate? = start) = FeePayment("f1", FeeKind.MESS, 21000.0, "", LocalDate.of(2026, 6, 28), from, days)

    @Test fun noMessPaymentMeansNoSummary() {
        assertNull(Mess.summary(Db(fees = listOf(FeePayment("m", FeeKind.MAINTENANCE, 5000.0))), start))
    }

    @Test fun plainCoverEndsAfterPaidDays() {
        val db = Db(fees = listOf(fee()))
        val today = start.plusDays(59) // 60 days eaten (day 0..59)
        val s = Mess.summary(db, today)!!
        assertEquals(60, s.usedDays)
        assertEquals(120, s.remaining)
        assertEquals(start.plusDays(179), s.coveredUntil)
        assertEquals(start.plusDays(180), s.dueOn)
        assertEquals(121, s.daysToDue)
        assertEquals(Mess.State.OK, s.state)
    }

    @Test fun holidaysAndLeavesExtendTheCover() {
        var db = Db(fees = listOf(fee()))
        db = Mess.markRange(db, start.plusDays(10), start.plusDays(19), MessStatus.HOLIDAY) // 10 days
        db = Mess.markRange(db, start.plusDays(30), start.plusDays(34), MessStatus.MEDICAL) // 5 days
        db = Mess.markRange(db, start.plusDays(40), start.plusDays(41), MessStatus.PERSONAL) // 2 days
        val s = Mess.summary(db, start.plusDays(99))!!
        assertEquals(100 - 17, s.usedDays)
        assertEquals(10, s.holiday); assertEquals(5, s.medical); assertEquals(2, s.personal)
        assertEquals(start.plusDays(179 + 17), s.coveredUntil)
    }

    @Test fun leaveCanBeSetToUseUpDays() {
        val base = Db(fees = listOf(fee()), settings = Settings(messCountMedical = true))
        val db = Mess.markRange(base, start.plusDays(5), start.plusDays(9), MessStatus.MEDICAL)
        val s = Mess.summary(db, start.plusDays(19))!!
        assertEquals(20, s.usedDays)
        assertEquals(start.plusDays(179), s.coveredUntil)
    }

    @Test fun plannedFutureLeaveIsUsedInTheProjection() {
        var db = Db(fees = listOf(fee()))
        db = Mess.markRange(db, start.plusDays(100), start.plusDays(129), MessStatus.HOLIDAY) // winter break planned
        val s = Mess.summary(db, start.plusDays(10))!!
        assertEquals(start.plusDays(179 + 30), s.coveredUntil)
    }

    @Test fun overdueAndSoonStates() {
        val db = Db(fees = listOf(fee(30)))
        val soon = Mess.summary(db, start.plusDays(24))!! // 25 used, covered till day 29, due on day 30
        assertEquals(Mess.State.SOON, soon.state)
        assertEquals(6, soon.daysToDue)
        val due = Mess.summary(db, start.plusDays(35))!!
        assertEquals(Mess.State.DUE, due.state)
        assertEquals(-5, due.daysToDue)
        assertTrue(due.remaining < 0)
    }

    @Test fun secondPaymentAddsDays() {
        val db = Db(fees = listOf(fee(), FeePayment("f2", FeeKind.MESS, null, "", null, start.plusDays(180), 180)))
        val s = Mess.summary(db, start.plusDays(10))!!
        assertEquals(360, s.paidDays)
        assertEquals(start.plusDays(359), s.coveredUntil)
    }

    @Test fun unmarkedDaysCanBeIgnored() {
        val db = Db(fees = listOf(fee()), settings = Settings(messAssumeAte = false))
        assertEquals(0, Mess.summary(db, start.plusDays(20))!!.usedDays)
        val ate = Mess.markRange(db, start.plusDays(0), start.plusDays(4), MessStatus.ATE)
        assertEquals(5, Mess.summary(ate, start.plusDays(20))!!.usedDays)
    }

    @Test fun utrIsCleaned() {
        assertEquals("SBIN2612345678", Backup.cleanUtr(" sbin 2612-345678 "))
        val db = Mess.saveFee(Db(), FeePayment("x", FeeKind.MAINTENANCE, 4500.0, "ab-12 34", null, null, 999, "  hostel  "))
        assertEquals("AB1234", db.fees.single().utr)
        assertEquals(400, db.fees.single().days)
        assertEquals("hostel", db.fees.single().note)
    }

    @Test fun messDataSurvivesBackup() {
        var db = Db(
            fees = listOf(fee(), FeePayment("m", FeeKind.MAINTENANCE, 5000.5, "UTR123456789012", LocalDate.of(2026, 7, 2), null, 180, "sem 5")),
            settings = Settings(hostel = true, messPayDays = 150, messCountMedical = true, messRemind = 10),
        )
        db = Mess.markRange(db, start, start.plusDays(2), MessStatus.HOLIDAY)
        db = Mess.withMenu(db, 1, MessMenuDay("Poha", "Dal Rice", "Tea", "Roti Sabzi"))
        val back = Backup.sanitize(Backup.toJson(db))
        assertEquals(db.fees, back.fees)
        assertEquals(db.messDays, back.messDays)
        assertEquals(db.menu, back.menu)
        assertTrue(back.settings.hostel)
        assertEquals(150, back.settings.messPayDays)
        assertTrue(back.settings.messCountMedical)
        assertEquals(10, back.settings.messRemind)
    }

    @Test fun menuDayIndexAndClear() {
        assertEquals(0, Mess.dayIndex(LocalDate.of(2026, 12, 20))) // Sunday
        assertEquals(1, Mess.dayIndex(LocalDate.of(2026, 12, 21))) // Monday
        val db = Mess.withMenu(Db(), 3, MessMenuDay("a", "", "", ""))
        assertEquals("a", Mess.menuFor(db, 3).breakfast)
        assertTrue(Mess.withMenu(db, 3, MessMenuDay()).menu.isEmpty())
    }

    @Test fun dishIconsFollowTheName() {
        assertEquals(DishKind.PANEER, Dish.kindOf("Matar Paneer"))
        assertEquals(DishKind.CHICKEN, Dish.kindOf("Chicken curry"))
        assertEquals(DishKind.FISH, Dish.kindOf("Fish fry"))
        assertEquals(DishKind.PURI, Dish.kindOf("Puri sabzi"))
        assertEquals(DishKind.ROTI, Dish.kindOf("Tawa roti"))
        assertEquals(DishKind.RICE_DAL, Dish.kindOf("Dal chawal"))
        assertEquals(DishKind.RICE, Dish.kindOf("Jeera rice"))
        assertEquals(DishKind.DAL, Dish.kindOf("Arhar dal"))
        assertEquals(DishKind.BHATURE, Dish.kindOf("Chhote bhature"))
        assertEquals(DishKind.CHOLE, Dish.kindOf("Chole"))
        assertEquals(DishKind.EGG, Dish.kindOf("Egg bhurji"))
        assertEquals(DishKind.SABZI, Dish.kindOf("Mix veg"))
        assertEquals(DishKind.OTHER, Dish.kindOf("Something new"))
        assertFalse(DishKind.CHICKEN.veg)
        assertTrue(DishKind.PANEER.veg)
        assertEquals(listOf("Roti", "Dal", "Aloo sabzi"), Dish.split("Roti, Dal,\nAloo sabzi"))
    }

    @Test fun mealTimesParseAndPickTheMeal() {
        val t = Mess.parseTimes(Mess.DEFAULT_TIMES)!!
        assertEquals(4, t.size)
        assertNull(Mess.parseTimes("1-2,3"))
        assertNull(Mess.parseTimes("500-400,1-2,3-4,5-6"))
        assertEquals(0, Mess.mealAt(t, 8 * 60))
        assertEquals(1, Mess.mealAt(t, 12 * 60 + 40))
        assertEquals(2, Mess.mealAt(t, 17 * 60 + 10))
        assertEquals(3, Mess.mealAt(t, 23 * 60))
        val s = Settings(messTimes = Mess.encodeTimes(listOf(420 to 500, 700 to 800, 1000 to 1050, 1150 to 1250)))
        assertEquals(Backup.sanitize(Backup.toJson(Db(settings = s))).settings.messTimes, s.messTimes)
    }

    @Test fun everySubjectGetsItsOwnColour() {
        val subs = (1..6).map { Subject("s$it", "S$it", color = "#E8590C") }
        val fixed = Core.uniqueColors(Db(subjects = subs))
        assertEquals(6, fixed.subjects.map { it.color.lowercase() }.toSet().size)
        assertEquals("#E8590C", fixed.subjects.first().color)
        assertSame(fixed, Core.uniqueColors(fixed))
        assertEquals(Core.SUBJECT_COLORS[1], Core.nextColor(Db(subjects = listOf(Subject("a", "A", color = Core.SUBJECT_COLORS[0])))))
    }

    @Test fun serifDigitsSettingSurvivesBackup() {
        val db = Db(settings = Settings(serifDigits = true))
        assertTrue(Backup.sanitize(Backup.toJson(db)).settings.serifDigits)
        assertFalse(Backup.sanitize(Backup.toJson(Db())).settings.serifDigits)
    }
}
