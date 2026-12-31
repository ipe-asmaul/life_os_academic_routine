package com.lifeos.domain

import java.time.DayOfWeek
import java.time.DayOfWeek.*
import java.time.LocalTime

/** First-launch data only. Everything here becomes editable database rows. */
object SeedData {
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)

    val classes: List<ClassSlot> = buildList {
        fun add(day: DayOfWeek, code: String, detail: String, start: LocalTime, end: LocalTime) {
            add(ClassSlot(size + 1L, code, "", detail, day, start, end))
        }
        add(SATURDAY, "ME 243", "Class", t(9), t(9, 50))
        add(SATURDAY, "ME 265", "Class", t(10), t(10, 50))
        add(SATURDAY, "ME 266", "HT Lab / FT Lab", t(11), t(13, 30))
        add(SATURDAY, "IPE 206", "FW & SM Shop", t(14, 30), t(17))
        add(SUNDAY, "ME 265", "Class", t(9), t(9, 50))
        add(SUNDAY, "ME 243", "Class", t(10), t(10, 50))
        add(SUNDAY, "IPE 207", "Theory · IPE 402", t(11), t(12, 50))
        add(MONDAY, "ME 265", "Class", t(9), t(9, 50))
        add(MONDAY, "IPE 205", "AKMM / NRD", t(10), t(10, 50))
        add(MONDAY, "IPE 209", "P5 · IPE 402", t(12), t(12, 50))
        add(TUESDAY, "IPE 207", "MA · IPE 402", t(9), t(9, 50))
        add(TUESDAY, "ME 243", "Class", t(10), t(10, 50))
        add(TUESDAY, "IPE 207", "SP · IPE 402", t(12), t(12, 50))
        add(TUESDAY, "ME 244", "SM Lab / AM Lab", t(14, 30), t(17))
        add(WEDNESDAY, "ME 265", "Class", t(10), t(10, 50))
        add(WEDNESDAY, "IPE 209", "NA · IPE 402", t(11), t(11, 50))
        add(WEDNESDAY, "IPE 205", "MA · IPE 402", t(12), t(12, 50))
    }

    val focus: List<FocusDefault> = listOf(
        FocusDefault(SATURDAY, listOf("Solid Mechanics")),
        FocusDefault(SUNDAY, listOf("Heat Transfer and Thermodynamics")),
        FocusDefault(MONDAY, listOf("Statistics")),
        FocusDefault(TUESDAY, listOf("Manufacturing Process")),
        FocusDefault(WEDNESDAY, listOf("Engineering Economy")),
        FocusDefault(THURSDAY, listOf("CT Preparation / Deep Study")),
        FocusDefault(FRIDAY, listOf("CT Preparation / Deep Study"))
    )

    val routines: List<Routine> = buildList {
        val every = DayOfWeek.values().toSet()
        fun rel(p: Prayer, offset: Int, fallback: LocalTime) = Anchor.Relative(p, offset, fallback)
        fun fixed(title: String, category: Category, at: Anchor, minutes: Int) {
            add(Routine(size + 1L, title, category, Priority.FIXED, every, at, at, minutes))
        }
        fun flexible(
            title: String, category: Category, days: Set<DayOfWeek>, from: Anchor, to: Anchor,
            minutes: Int, min: Int, priority: Priority = Priority.MANDATORY
        ) {
            add(Routine(size + 1L, title, category, priority, days, from, to, minutes, min))
        }

        fixed("Tahajjud", Category.PRAYER, rel(Prayer.FAJR, -45, t(4, 30)), 30)
        fixed("Fajr", Category.PRAYER, rel(Prayer.FAJR, 0, t(5, 15)), 20)
        fixed("Quran recitation", Category.QURAN, rel(Prayer.FAJR, 20, t(5, 35)), 20)
        fixed("Maghrib", Category.PRAYER, rel(Prayer.MAGHRIB, 0, t(17, 30)), 15)
        fixed("Isha", Category.PRAYER, rel(Prayer.ISHA, 0, t(19)), 20)

        flexible("Morning revision or new topic", Category.REVISION, every,
            rel(Prayer.FAJR, 40, t(5, 55)), Anchor.Clock(t(8, 15)), 60, 30)
        flexible("Prepare for university", Category.PERSONAL, setOf(SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY),
            Anchor.Clock(t(8)), Anchor.Clock(t(9)), 45, 20)
        flexible("Dhuhr", Category.PRAYER, every,
            rel(Prayer.DHUHR, 0, t(12, 15)), rel(Prayer.ASR, 0, t(15, 30)), 20, 10)
        flexible("Asr", Category.PRAYER, every,
            rel(Prayer.ASR, 0, t(15, 30)), rel(Prayer.MAGHRIB, 0, t(17, 30)), 20, 10)
        flexible("Dinner and rest", Category.BREAK, every,
            rel(Prayer.ISHA, 20, t(19, 20)), Anchor.Clock(t(22)), 30, 20)
        flexible("Sessional study and lab revision", Category.SESSIONAL, setOf(SUNDAY, MONDAY),
            Anchor.Clock(t(14)), Anchor.Clock(t(23)), 60, 30)
        flexible("Plan next week's CTs and labs", Category.CT_PREPARATION, setOf(WEDNESDAY),
            Anchor.Clock(t(14)), Anchor.Clock(t(23)), 30, 20)
        flexible("Unfinished and weak chapters", Category.STUDY, setOf(THURSDAY, FRIDAY),
            Anchor.Clock(t(14)), Anchor.Clock(t(23)), 90, 45, Priority.FLEXIBLE)
    }
}
