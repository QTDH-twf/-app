package com.yg.schrecorder.data

import android.content.Context
import org.json.JSONArray

/**
 * 所有数据的持久化（SharedPreferences + JSON）。
 * 规则、特殊日期、录音元数据、服务开关都存这里。
 */
class ScheduleStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("schedule_store", Context.MODE_PRIVATE)

    // ---------- 规则 ----------

    fun getRules(): List<Rule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<Rule>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(Rule.fromJson(o))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveRules(rules: List<Rule>) {
        val arr = JSONArray()
        for (r in rules) arr.put(r.toJson())
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    fun addOrUpdateRule(rule: Rule) {
        val list = getRules().toMutableList()
        val idx = list.indexOfFirst { it.id == rule.id }
        if (idx >= 0) list[idx] = rule else list.add(rule)
        saveRules(list)
    }

    fun deleteRule(id: Long) {
        saveRules(getRules().filter { it.id != id })
    }

    // ---------- 特殊日期 ----------

    fun getSpecialDates(): List<SpecialDate> {
        val raw = prefs.getString(KEY_SPECIAL, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<SpecialDate>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(SpecialDate.fromJson(o))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveSpecialDates(list: List<SpecialDate>) {
        val arr = JSONArray()
        for (s in list) arr.put(s.toJson())
        prefs.edit().putString(KEY_SPECIAL, arr.toString()).apply()
    }

    fun addSpecialDate(item: SpecialDate) {
        val list = getSpecialDates().filter { it.date != item.date }.toMutableList()
        list.add(item)
        list.sortBy { it.date }
        saveSpecialDates(list)
    }

    fun deleteSpecialDate(date: String) {
        saveSpecialDates(getSpecialDates().filter { it.date != date })
    }

    fun getSpecialMap(): Map<String, SpecialKind> =
        getSpecialDates().associate { it.date to it.kind }

    // ---------- 服务开关 / 运行状态 ----------

    fun isServiceEnabled(): Boolean = prefs.getBoolean(KEY_SERVICE_ENABLED, false)

    fun setServiceEnabled(v: Boolean) {
        prefs.edit().putBoolean(KEY_SERVICE_ENABLED, v).apply()
    }

    fun getRecordingRule(): String? = prefs.getString(KEY_RECORDING_RULE, null)

    fun setRecordingRule(name: String?) {
        prefs.edit().putString(KEY_RECORDING_RULE, name).apply()
    }

    // ---------- 录音文件元数据 ----------

    fun getRecordings(): List<RecordingMeta> {
        val raw = prefs.getString(KEY_RECORDINGS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<RecordingMeta>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(RecordingMeta.fromJson(o))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun addRecording(meta: RecordingMeta) {
        val list = getRecordings().toMutableList()
        list.add(0, meta)
        saveRecordings(list)
    }

    fun removeRecording(uri: String) {
        saveRecordings(getRecordings().filter { it.uri != uri })
    }

    private fun saveRecordings(list: List<RecordingMeta>) {
        val arr = JSONArray()
        for (m in list) arr.put(m.toJson())
        prefs.edit().putString(KEY_RECORDINGS, arr.toString()).apply()
    }

    companion object {
        private const val KEY_RULES = "rules"
        private const val KEY_SPECIAL = "special_dates"
        private const val KEY_SERVICE_ENABLED = "service_enabled"
        private const val KEY_RECORDING_RULE = "recording_rule"
        private const val KEY_RECORDINGS = "recordings"
    }
}
