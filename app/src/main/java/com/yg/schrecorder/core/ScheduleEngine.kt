package com.yg.schrecorder.core

import com.yg.schrecorder.data.DayType
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.data.SpecialKind
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 纯计算逻辑：给定规则、特殊日期、当前时间，判断是否该录音、下一次状态切换在什么时候。
 */
object ScheduleEngine {

    enum class DayKind { WORKDAY, WEEKEND, HOLIDAY }

    private val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    /** 判断某一天属于哪种日子（考虑用户自定义的节假日/调休） */
    fun dayKind(date: LocalDate, special: Map<String, SpecialKind>): DayKind {
        val k = special[date.format(ISO)]
        if (k == SpecialKind.HOLIDAY) return DayKind.HOLIDAY
        if (k == SpecialKind.WORKDAY) return DayKind.WORKDAY
        return if (date.dayOfWeek.value >= 6) DayKind.WEEKEND else DayKind.WORKDAY
    }

    /** 规则是否适用于这一天 */
    fun dayMatches(rule: Rule, date: LocalDate, special: Map<String, SpecialKind>): Boolean {
        val dow = date.dayOfWeek.value // 1=周一 ... 7=周日
        return when (rule.dayType) {
            DayType.WORKDAY -> dayKind(date, special) == DayKind.WORKDAY
            DayType.NON_WORKDAY -> dayKind(date, special) != DayKind.WORKDAY
            DayType.HOLIDAY -> dayKind(date, special) == DayKind.HOLIDAY
            DayType.WEEKEND -> dayKind(date, special) == DayKind.WEEKEND
            DayType.CUSTOM_DAYS -> rule.customDays.contains(dow)
        }
    }

    /** 当前时刻应该用哪条规则录音；没有则返回 null */
    fun currentRule(
        rules: List<Rule>,
        now: LocalDateTime,
        special: Map<String, SpecialKind>
    ): Rule? {
        val date = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        for (rule in rules) {
            if (!rule.enabled || rule.segments.isEmpty()) continue
            if (!dayMatches(rule, date, special)) continue
            for (seg in rule.segments) {
                if (seg.endMinute > seg.startMinute && minute >= seg.startMinute && minute < seg.endMinute) {
                    return rule
                }
            }
        }
        return null
    }

    /** 下一次状态切换的时刻（开始或结束），用于设置精确闹钟 */
    fun nextTransition(
        rules: List<Rule>,
        now: LocalDateTime,
        special: Map<String, SpecialKind>
    ): LocalDateTime? {
        var best: LocalDateTime? = null
        val today = now.toLocalDate()
        for (rule in rules) {
            if (!rule.enabled) continue
            for (d in 0..8) {
                val date = today.plusDays(d.toLong())
                if (!dayMatches(rule, date, special)) continue
                for (seg in rule.segments) {
                    if (seg.endMinute <= seg.startMinute) continue
                    val start = date.atStartOfDay().plusMinutes(seg.startMinute.toLong())
                    val end = date.atStartOfDay().plusMinutes(seg.endMinute.toLong())
                    if (start.isAfter(now) && (best == null || start.isBefore(best))) best = start
                    if (end.isAfter(now) && (best == null || end.isBefore(best))) best = end
                }
            }
        }
        return best
    }
}
