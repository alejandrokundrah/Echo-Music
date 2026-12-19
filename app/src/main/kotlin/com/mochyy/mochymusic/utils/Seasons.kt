// the holidays the app dresses up for: its icon and the animation over the screen

package com.mochyy.mochymusic.utils

import android.icu.util.IslamicCalendar
import java.util.Calendar

enum class Season { Christmas, NewYear, Valentine, Halloween, Ramadan, Eid }

object Seasons {

    /** the holiday [now] falls in, or null on an ordinary day */
    fun today(now: Calendar = Calendar.getInstance()): Season? {
        // the Islamic holidays move about 11 days earlier each year, so they come from that calendar; a day either way doesn't matter
        runCatching {
            val hijri = IslamicCalendar().apply { timeInMillis = now.timeInMillis }
            val month = hijri.get(Calendar.MONTH)
            val day = hijri.get(Calendar.DAY_OF_MONTH)
            when {
                month == IslamicCalendar.SHAWWAL && day <= 3 -> return Season.Eid // Eid al-Fitr
                month == IslamicCalendar.DHU_AL_HIJJAH && day in 9..13 -> return Season.Eid // Eid al-Adha, Tabaski
                month == IslamicCalendar.RAMADAN -> return Season.Ramadan
            }
        }
        val month = now.get(Calendar.MONTH)
        val day = now.get(Calendar.DAY_OF_MONTH)
        return when {
            month == Calendar.DECEMBER && day <= 26 -> Season.Christmas
            month == Calendar.DECEMBER || (month == Calendar.JANUARY && day <= 2) -> Season.NewYear
            month == Calendar.FEBRUARY && day in 10..14 -> Season.Valentine
            month == Calendar.OCTOBER && day >= 24 -> Season.Halloween
            else -> null
        }
    }
}
