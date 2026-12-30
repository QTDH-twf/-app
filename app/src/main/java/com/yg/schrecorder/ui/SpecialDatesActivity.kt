package com.yg.schrecorder.ui

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yg.schrecorder.R
import com.yg.schrecorder.data.ScheduleStore
import com.yg.schrecorder.data.SpecialDate
import com.yg.schrecorder.data.SpecialKind
import java.time.LocalDate

class SpecialDatesActivity : AppCompatActivity() {

    private lateinit var store: ScheduleStore
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: SpecialAdapter
    private var items: List<SpecialDate> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_special_dates)
        store = ScheduleStore(this)
        tvEmpty = findViewById(R.id.tvEmpty)
        val rv: RecyclerView = findViewById(R.id.rvSpecial)
        adapter = SpecialAdapter()
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        findViewById<Button>(R.id.btnAddSpecial).setOnClickListener { addFlow() }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        items = store.getSpecialDates()
        adapter.notifyDataSetChanged()
        tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun addFlow() {
        val today = LocalDate.now()
        val dp = DatePickerDialog(
            this,
            { _, year, month, day ->
                val date = LocalDate.of(year, month + 1, day).toString()
                chooseKind(date)
            },
            today.year,
            today.monthValue - 1,
            today.dayOfMonth
        )
        dp.show()
    }

    private fun chooseKind(date: String) {
        val options = arrayOf("法定节假日（非工作日）", "调休上班日（工作日）")
        AlertDialog.Builder(this)
            .setTitle(date)
            .setItems(options) { _, which ->
                val kind = if (which == 0) SpecialKind.HOLIDAY else SpecialKind.WORKDAY
                store.addSpecialDate(SpecialDate(date, kind, ""))
                refresh()
            }
            .show()
    }

    private inner class SpecialAdapter : RecyclerView.Adapter<SpecialVH>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SpecialVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_special_date, parent, false)
            return SpecialVH(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: SpecialVH, position: Int) {
            val item = items[position]
            holder.tvDate.text = item.date
            holder.tvKind.text = when (item.kind) {
                SpecialKind.HOLIDAY -> "法定节假日（非工作日）"
                SpecialKind.WORKDAY -> "调休上班日（工作日）"
            }
            holder.btnDelete.setOnClickListener {
                store.deleteSpecialDate(item.date)
                refresh()
            }
        }
    }
}

private class SpecialVH(view: View) : RecyclerView.ViewHolder(view) {
    val tvDate: TextView = view.findViewById(R.id.tvSpecialDate)
    val tvKind: TextView = view.findViewById(R.id.tvSpecialKind)
    val btnDelete: TextView = view.findViewById(R.id.btnDeleteSpecial)
}
