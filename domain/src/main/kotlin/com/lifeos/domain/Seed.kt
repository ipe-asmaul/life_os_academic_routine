package com.lifeos.domain

import java.time.DayOfWeek
import java.time.DayOfWeek.*
import java.time.LocalTime

/** Starting routine for BUET IPE Level 2 Term 2, section B2. Everything is editable in the app. */
object Seed {
    val entries: List<Entry> = buildList {
        val all = DayOfWeek.values().toSet()
        val uni = setOf(SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY)
        fun add(title: String, from: String, to: String, days: Set<DayOfWeek>, detail: String = "", before: Int = 0) {
            add(Entry(size + 1L, title, detail, LocalTime.parse(from), LocalTime.parse(to), days, true, before))
        }
        fun one(title: String, from: String, to: String, day: DayOfWeek, detail: String = "") =
            add(title, from, to, setOf(day), detail, 10)

        add("Tahajjud", "04:35", "05:05", all)
        add("Fajr", "05:20", "05:40", all)
        add("Quran recitation", "05:40", "06:00", all)
        add("Morning revision or new topic", "06:00", "07:00", all)
        add("Prepare for university", "08:00", "08:45", uni)

        one("ME 243", "09:00", "09:50", SATURDAY, "Class")
        one("ME 265", "10:00", "10:50", SATURDAY, "Class")
        one("ME 266", "11:00", "13:30", SATURDAY, "HT Lab / FT Lab")
        one("IPE 206", "14:30", "17:00", SATURDAY, "FW & SM Shop")
        one("ME 265", "09:00", "09:50", SUNDAY, "Class")
        one("ME 243", "10:00", "10:50", SUNDAY, "Class")
        one("IPE 207", "11:00", "12:50", SUNDAY, "Theory · IPE 402")
        one("ME 265", "09:00", "09:50", MONDAY, "Class")
        one("IPE 205", "10:00", "10:50", MONDAY, "AKMM / NRD")
        one("IPE 209", "12:00", "12:50", MONDAY, "P5 · IPE 402")
        one("IPE 207", "09:00", "09:50", TUESDAY, "MA · IPE 402")
        one("ME 243", "10:00", "10:50", TUESDAY, "Class")
        one("IPE 207", "12:00", "12:50", TUESDAY, "SP · IPE 402")
        one("ME 244", "14:30", "17:00", TUESDAY, "SM Lab / AM Lab")
        one("ME 265", "10:00", "10:50", WEDNESDAY, "Class")
        one("IPE 209", "11:00", "11:50", WEDNESDAY, "NA · IPE 402")
        one("IPE 205", "12:00", "12:50", WEDNESDAY, "MA · IPE 402")

        add("Dhuhr", "13:30", "13:50", setOf(SATURDAY))
        add("Dhuhr", "12:50", "13:10", setOf(SUNDAY, MONDAY, TUESDAY, WEDNESDAY))
        add("Dhuhr", "12:15", "12:35", setOf(THURSDAY))
        add("Jumu'ah", "12:15", "13:15", setOf(FRIDAY))
        add("Asr", "17:00", "17:20", setOf(SATURDAY, TUESDAY))
        add("Asr", "15:50", "16:10", setOf(SUNDAY, MONDAY, WEDNESDAY, THURSDAY, FRIDAY))
        add("Maghrib", "17:25", "17:40", all)
        add("Complete today's lectures", "17:40", "18:45", uni)
        add("Isha", "18:45", "19:05", all)
        add("Dinner and rest", "19:05", "19:35", all)

        one("Solid Mechanics", "19:35", "20:35", SATURDAY)
        one("Heat Transfer and Thermodynamics", "19:35", "21:05", SUNDAY)
        one("Statistics", "19:35", "21:05", MONDAY)
        one("Manufacturing Process", "19:35", "20:35", TUESDAY)
        one("Engineering Economy", "19:35", "21:05", WEDNESDAY)

        add("Sessional study and lab revision", "14:00", "15:00", setOf(SUNDAY, MONDAY), before = 10)
        add("Plan next week's CTs and labs", "14:00", "14:30", setOf(WEDNESDAY), before = 10)
        add("CT preparation / deep study", "09:00", "10:30", setOf(THURSDAY, FRIDAY), before = 10)
        add("Unfinished and weak chapters", "14:00", "15:30", setOf(THURSDAY, FRIDAY), before = 10)
    }
}
