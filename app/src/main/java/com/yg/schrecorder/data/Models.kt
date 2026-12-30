package com.yg.schrecorder.data

import org.json.JSONArray
import org.json.JSONObject

/** 规则的适用日期类型 */
enum class DayType {
    WORKDAY,        // 工作日（周一至周五 + 调休上班日，排除法定节假日）
    NON_WORKDAY,    // 非工作日（周末 + 法定节假日）
    HOLIDAY,        // 法定节假日（用户在特殊日期表中标记的日期）
    WEEKEND,        // 周末（周六、周日，且不是调休上班日）
    CUSTOM_DAYS     // 自定义星期
}

/** 一天内的一个时间段，单位：分钟，[startMinute, endMinute)，endMinute 最大 1440（24:00） */
data class Segment(val startMinute: Int, val endMinute: Int)

/** 一条录音规则 */
data class Rule(
    val id: Long,
    val name: String,
    val enabled: Boolean,
    val dayType: DayType,
    val customDays: List<Int>,   // 1=周一 ... 7=周日，仅 CUSTOM_DAYS 使用
    val segments: List<Segment>
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id)
        o.put("name", name)
        o.put("enabled", enabled)
        o.put("dayType", dayType.name)
        val days = JSONArray()
        for (d in customDays) days.put(d)
        o.put("customDays", days)
        val segs = JSONArray()
        for (s in segments) {
            val so = JSONObject()
            so.put("start", s.startMinute)
            so.put("end", s.endMinute)
            segs.put(so)
        }
        o.put("segments", segs)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Rule {
            val days = ArrayList<Int>()
            val da = o.optJSONArray("customDays") ?: JSONArray()
            for (i in 0 until da.length()) days.add(da.optInt(i))

            val segs = ArrayList<Segment>()
            val sa = o.optJSONArray("segments") ?: JSONArray()
            for (i in 0 until sa.length()) {
                val so = sa.optJSONObject(i) ?: continue
                segs.add(Segment(so.optInt("start", 0), so.optInt("end", 0)))
            }

            val type = try {
                DayType.valueOf(o.optString("dayType", DayType.WORKDAY.name))
            } catch (e: Exception) {
                DayType.WORKDAY
            }

            return Rule(
                id = o.optLong("id", System.currentTimeMillis()),
                name = o.optString("name", "未命名规则"),
                enabled = o.optBoolean("enabled", true),
                dayType = type,
                customDays = days,
                segments = segs
            )
        }
    }
}

enum class SpecialKind { HOLIDAY, WORKDAY }

/** 特殊日期：法定节假日 或 调休上班日 */
data class SpecialDate(
    val date: String,   // yyyy-MM-dd
    val kind: SpecialKind,
    val note: String
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("date", date)
        o.put("kind", kind.name)
        o.put("note", note)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): SpecialDate {
            val kind = try {
                SpecialKind.valueOf(o.optString("kind", SpecialKind.HOLIDAY.name))
            } catch (e: Exception) {
                SpecialKind.HOLIDAY
            }
            return SpecialDate(
                date = o.optString("date", ""),
                kind = kind,
                note = o.optString("note", "")
            )
        }
    }
}

/** 一段已保存录音的元数据 */
data class RecordingMeta(
    val uri: String,
    val name: String,
    val startMs: Long,
    val durationSec: Int,
    val sizeBytes: Long
) {
    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("uri", uri)
        o.put("name", name)
        o.put("startMs", startMs)
        o.put("durationSec", durationSec)
        o.put("sizeBytes", sizeBytes)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): RecordingMeta {
            return RecordingMeta(
                uri = o.optString("uri", ""),
                name = o.optString("name", ""),
                startMs = o.optLong("startMs", 0L),
                durationSec = o.optInt("durationSec", 0),
                sizeBytes = o.optLong("sizeBytes", 0L)
            )
        }
    }
}
