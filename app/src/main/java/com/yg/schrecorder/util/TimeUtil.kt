package com.yg.schrecorder.util

import com.yg.schrecorder.data.DayType
import com.yg.schrecorder.data.Segment
import java.util.Locale

object TimeUtil {

    fun formatMinute(minute: Int): String =
        String.format(Locale.US, "%02d:%02d", minute / 60, minute % 60)

    fun dayTypeLabel(t: DayType): String = when (t) {
        DayType.WORKDAY -> "工作日（含调休上班日）"
        DayType.NON_WORKDAY -> "非工作日（周末 + 法定节假日）"
        DayType.HOLIDAY -> "法定节假日（特殊日期表）"
        DayType.WEEKEND -> "周末"
        DayType.CUSTOM_DAYS -> "自定义星期"
    }

    fun dayTypeShortLabel(t: DayType): String = when (t) {
        DayType.WORKDAY -> "工作日"
        DayType.NON_WORKDAY -> "非工作日"
        DayType.HOLIDAY -> "法定节假日"
        DayType.WEEKEND -> "周末"
        DayType.CUSTOM_DAYS -> "自定义星期"
    }

    fun weekdayShort(d: Int): String = when (d) {
        1 -> "一"
        2 -> "二"
        3 -> "三"
        4 -> "四"
        5 -> "五"
        6 -> "六"
        7 -> "日"
        else -> "?"
    }

    fun weekdaysLabel(days: List<Int>): String =
        days.sorted().joinToString("、") { "周" + weekdayShort(it) }

    fun segmentLabel(s: Segment): String =
        formatMinute(s.startMinute) + "–" + formatMinute(s.endMinute)

    fun segmentsLabel(segments: List<Segment>): String =
        segments.joinToString("，") { segmentLabel(it) }
}
