package com.yg.schrecorder.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.yg.schrecorder.R
import com.yg.schrecorder.data.DayType
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.util.TimeUtil

class RuleAdapter(
    private val onClick: (Rule) -> Unit,
    private val onToggle: (Rule, Boolean) -> Unit,
    private val onLongClick: (Rule) -> Unit
) : RecyclerView.Adapter<RuleAdapter.RuleVH>() {

    private val items = ArrayList<Rule>()

    fun submit(list: List<Rule>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RuleVH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_rule, parent, false)
        return RuleVH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: RuleVH, position: Int) {
        holder.bind(items[position])
    }

    inner class RuleVH(view: View) : RecyclerView.ViewHolder(view) {
        private val sw: Switch = view.findViewById(R.id.swEnabled)
        private val name: TextView = view.findViewById(R.id.tvRuleName)
        private val desc: TextView = view.findViewById(R.id.tvRuleDesc)

        fun bind(rule: Rule) {
            name.text = rule.name
            val dayLabel = if (rule.dayType == DayType.CUSTOM_DAYS) {
                "自定义：" + TimeUtil.weekdaysLabel(rule.customDays)
            } else {
                TimeUtil.dayTypeShortLabel(rule.dayType)
            }
            desc.text = dayLabel + " · " + TimeUtil.segmentsLabel(rule.segments)

            sw.setOnCheckedChangeListener(null)
            sw.isChecked = rule.enabled
            sw.setOnCheckedChangeListener { _, checked -> onToggle(rule, checked) }

            itemView.setOnClickListener { onClick(rule) }
            itemView.setOnLongClickListener {
                onLongClick(rule)
                true
            }
        }
    }
}
