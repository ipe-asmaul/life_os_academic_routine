package com.lifeos.domain

import java.time.DayOfWeek
import java.time.DayOfWeek.*
import java.time.LocalTime

/** Starting routine for BUET IPE Level 2 Term 2, section B2. Everything is editable in the app. */
object Seed {
    val entries: List<Entry> = buildList {
        val all = DayOfWeek.values().toSet()
        val uni = setOf(SATURDAY, SUNDAY, MONDAY, TUESDAY, WEDNESDAY)
        fun add(
            title: String, from: String, to: String, days: Set<DayOfWeek>, detail: String = "", before: Int = 0,
            kind: Kind = Kind.ACTIVITY, follows: Prayer? = null
        ) {
            add(Entry(size + 1L, title, detail, LocalTime.parse(from), LocalTime.parse(to), days, true, before, kind, follows))
        }
        fun lesson(title: String, from: String, to: String, day: DayOfWeek, detail: String) =
            add(title, from, to, setOf(day), detail, 10, Kind.CLASS)
        fun prayer(title: String, from: String, to: String, days: Set<DayOfWeek>, which: Prayer) =
            add(title, from, to, days, kind = Kind.PRAYER, follows = which)
        fun after(title: String, from: String, to: String, days: Set<DayOfWeek>, which: Prayer, before: Int = 0) =
            add(title, from, to, days, before = before, follows = which)

        prayer("Prayer - I", "04:35", "05:05", all, Prayer.PRAYER_I)
        prayer("Fajr", "05:20", "05:40", all, Prayer.FAJR)
        after("Quran recitation", "05:40", "06:00", all, Prayer.FAJR)
        after("Morning revision or new topic", "06:00", "07:00", all, Prayer.FAJR)
        add("Prepare for university", "08:00", "08:45", uni)

        lesson("ME 243", "09:00", "09:50", SATURDAY, "Class")
        lesson("ME 265", "10:00", "10:50", SATURDAY, "Class")
        lesson("ME 266", "11:00", "13:30", SATURDAY, "HT Lab / FT Lab")
        lesson("IPE 206", "14:30", "17:00", SATURDAY, "FW & SM Shop")
        lesson("ME 265", "09:00", "09:50", SUNDAY, "Class")
        lesson("ME 243", "10:00", "10:50", SUNDAY, "Class")
        lesson("IPE 207", "11:00", "12:50", SUNDAY, "Theory · IPE 402")
        lesson("ME 265", "09:00", "09:50", MONDAY, "Class")
        lesson("IPE 205", "10:00", "10:50", MONDAY, "AKMM / NRD")
        lesson("IPE 209", "12:00", "12:50", MONDAY, "P5 · IPE 402")
        lesson("IPE 207", "09:00", "09:50", TUESDAY, "MA · IPE 402")
        lesson("ME 243", "10:00", "10:50", TUESDAY, "Class")
        lesson("IPE 207", "12:00", "12:50", TUESDAY, "SP · IPE 402")
        lesson("ME 244", "14:30", "17:00", TUESDAY, "SM Lab / AM Lab")
        lesson("ME 265", "10:00", "10:50", WEDNESDAY, "Class")
        lesson("IPE 209", "11:00", "11:50", WEDNESDAY, "NA · IPE 402")
        lesson("IPE 205", "12:00", "12:50", WEDNESDAY, "MA · IPE 402")

        // Times inside a class move to the end of that class when the day is built.
        prayer("Dhuhr", "12:15", "12:35", all - FRIDAY, Prayer.DHUHR)
        prayer("Jumu'ah", "12:15", "13:15", setOf(FRIDAY), Prayer.DHUHR)
        prayer("Asr", "15:50", "16:10", all, Prayer.ASR)
        prayer("Maghrib", "17:25", "17:40", all, Prayer.MAGHRIB)
        after("Complete today's lectures", "17:40", "18:45", uni, Prayer.MAGHRIB)
        prayer("Isha", "18:45", "19:05", all, Prayer.ISHA)
        after("Dinner and rest", "19:05", "19:35", all, Prayer.ISHA)

        after("Solid Mechanics", "19:35", "20:35", setOf(SATURDAY), Prayer.ISHA, 10)
        after("Heat Transfer and Thermodynamics", "19:35", "21:05", setOf(SUNDAY), Prayer.ISHA, 10)
        after("Statistics", "19:35", "21:05", setOf(MONDAY), Prayer.ISHA, 10)
        after("Manufacturing Process", "19:35", "20:35", setOf(TUESDAY), Prayer.ISHA, 10)
        after("Engineering Economy", "19:35", "21:05", setOf(WEDNESDAY), Prayer.ISHA, 10)

        add("Sessional study and lab revision", "14:00", "15:00", setOf(SUNDAY, MONDAY), before = 10)
        add("Plan next week's CTs and labs", "14:00", "14:30", setOf(WEDNESDAY), before = 10)
        add("CT preparation / deep study", "09:00", "10:30", setOf(THURSDAY, FRIDAY), before = 10)
        add("Unfinished and weak chapters", "14:00", "15:30", setOf(THURSDAY, FRIDAY), before = 10)
    }
}
