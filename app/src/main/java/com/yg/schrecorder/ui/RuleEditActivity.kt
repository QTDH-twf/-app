package com.yg.schrecorder.ui

import android.app.TimePickerDialog
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.yg.schrecorder.R
import com.yg.schrecorder.data.DayType
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.data.ScheduleStore
import com.yg.schrecorder.data.Segment
import com.yg.schrecorder.util.TimeUtil

class RuleEditActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "rule_id"
        private const val MAX_END_MINUTE = 1439
    }

    private lateinit var store: ScheduleStore
    private var ruleId = 0L
    private var isNew = true
    private var dayType = DayType.WORKDAY
    private val customDays = ArrayList<Int>()
    private val segments = ArrayList<Segment>()

    private lateinit var etName: EditText
    private lateinit var spDayType: Spinner
    private lateinit var llCustomDays: LinearLayout
    private lateinit var llSegments: LinearLayout
    private lateinit var tvTitle: TextView
    private lateinit var btnDelete: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rule_edit)
        store = ScheduleStore(this)

        etName = findViewById(R.id.etName)
        spDayType = findViewById(R.id.spDayType)
        llCustomDays = findViewById(R.id.llCustomDays)
        llSegments = findViewById(R.id.llSegments)
        tvTitle = findViewById(R.id.tvTitle)
        btnDelete = findViewById(R.id.btnDelete)

        ruleId = intent.getLongExtra(EXTRA_ID, 0L)
        val existing = if (ruleId > 0) store.getRules().firstOrNull { it.id == ruleId } else null

        if (existing != null) {
            isNew = false
            etName.setText(existing.name)
            dayType = existing.dayType
            customDays.addAll(existing.customDays)
            segments.addAll(existing.segments)
            tvTitle.text = "编辑规则"
            btnDelete.visibility = View.VISIBLE
        } else {
            ruleId = System.currentTimeMillis()
            isNew = true
            dayType = DayType.WORKDAY
            segments.add(Segment(9 * 60, 10 * 60))
            tvTitle.text = "新建规则"
            btnDelete.visibility = View.GONE
        }

        setupDayTypeSpinner()
        setupCustomDays()
        llCustomDays.visibility = if (dayType == DayType.CUSTOM_DAYS) View.VISIBLE else View.GONE
        renderSegments()

        findViewById<Button>(R.id.btnAddSegment).setOnClickListener {
            val last = segments.lastOrNull()
            val start = last?.endMinute ?: (9 * 60)
            val safeStart = if (start > MAX_END_MINUTE) 0 else start
            val end = minOf(safeStart + 60, MAX_END_MINUTE)
            if (end > safeStart) {
                segments.add(Segment(safeStart, end))
            } else {
                segments.add(Segment(0, 60))
            }
            renderSegments()
        }
        findViewById<Button>(R.id.btnSave).setOnClickListener { saveRule() }
        btnDelete.setOnClickListener { confirmDelete() }
    }

    private fun setupDayTypeSpinner() {
        val types = DayType.values()
        val labels = types.map { TimeUtil.dayTypeLabel(it) }
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spDayType.adapter = adapter
        spDayType.setSelection(types.indexOf(dayType).coerceAtLeast(0), false)
        spDayType.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                dayType = types[position]
                llCustomDays.visibility =
                    if (dayType == DayType.CUSTOM_DAYS) View.VISIBLE else View.GONE
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
            }
        }
    }

    private fun setupCustomDays() {
        val labels = arrayOf("一", "二", "三", "四", "五", "六", "日")
        for (i in 0 until 7) {
            val day = i + 1
            val cb = CheckBox(this)
            cb.text = labels[i]
            cb.gravity = Gravity.CENTER
            cb.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            cb.isChecked = customDays.contains(day)
            cb.setOnCheckedChangeListener { _, checked ->
                if (checked) {
                    if (!customDays.contains(day)) customDays.add(day)
                } else {
                    customDays.remove(day)
                }
            }
            llCustomDays.addView(cb)
        }
    }

    private fun renderSegments() {
        llSegments.removeAllViews()
        for (index in segments.indices) {
            val seg = segments[index]
            val row = LayoutInflater.from(this).inflate(R.layout.item_segment, llSegments, false)
            val tvStart = row.findViewById<TextView>(R.id.tvSegStart)
            val tvEnd = row.findViewById<TextView>(R.id.tvSegEnd)
            val btnRemove = row.findViewById<TextView>(R.id.btnSegRemove)

            tvStart.text = TimeUtil.formatMinute(seg.startMinute)
            tvEnd.text = TimeUtil.formatMinute(seg.endMinute)

            tvStart.setOnClickListener {
                pickTime(seg.startMinute) { m ->
                    segments[index] = Segment(m, seg.endMinute)
                    renderSegments()
                }
            }
            tvEnd.setOnClickListener {
                pickTime(seg.endMinute) { m ->
                    segments[index] = Segment(seg.startMinute, m)
                    renderSegments()
                }
            }
            btnRemove.setOnClickListener {
                if (segments.size <= 1) {
                    toast("至少保留一个时间段")
                } else {
                    segments.removeAt(index)
                    renderSegments()
                }
            }
            llSegments.addView(row)
        }
    }

    private fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        val safe = current.coerceIn(0, MAX_END_MINUTE)
        val h = safe / 60
        val m = safe % 60
        TimePickerDialog(this, { _, hour, minute -> onPicked(hour * 60 + minute) }, h, m, true).show()
    }

    private fun saveRule() {
        val name = etName.text.toString().trim()
        if (name.isEmpty()) {
            toast("请填写规则名称")
            return
        }
        if (segments.isEmpty()) {
            toast("请至少添加一个时间段")
            return
        }

        val cleaned = ArrayList<Segment>()
        for (seg in segments) {
            val s = seg.startMinute.coerceIn(0, MAX_END_MINUTE)
            val e = seg.endMinute.coerceIn(0, 1440)
            if (e <= s) {
                toast("结束时间必须晚于开始时间：" + TimeUtil.segmentLabel(seg))
                return
            }
            cleaned.add(Segment(s, e))
        }
        if (dayType == DayType.CUSTOM_DAYS && customDays.isEmpty()) {
            toast("请至少勾选一个星期几")
            return
        }

        val oldEnabled = if (isNew) true else store.getRules().firstOrNull { it.id == ruleId }?.enabled ?: true
        val rule = Rule(
            id = ruleId,
            name = name,
            enabled = oldEnabled,
            dayType = dayType,
            customDays = customDays.sorted(),
            segments = cleaned
        )
        store.addOrUpdateRule(rule)
        toast("已保存")
        finish()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle("删除规则")
            .setMessage("确定删除「" + etName.text.toString() + "」吗？")
            .setPositiveButton("删除") { _, _ ->
                store.deleteRule(ruleId)
                finish()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
