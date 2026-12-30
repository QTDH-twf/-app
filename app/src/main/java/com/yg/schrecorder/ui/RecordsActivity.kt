package com.yg.schrecorder.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yg.schrecorder.R
import com.yg.schrecorder.data.RecordingMeta
import com.yg.schrecorder.data.ScheduleStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class RecordsActivity : AppCompatActivity() {

    private lateinit var store: ScheduleStore
    private lateinit var tvEmpty: TextView
    private lateinit var adapter: RecordAdapter
    private var items: List<RecordingMeta> = emptyList()
    private val dateFmt = SimpleDateFormat("MM-dd HH:mm", Locale.US)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_records)
        store = ScheduleStore(this)
        tvEmpty = findViewById(R.id.tvEmpty)
        val rv: RecyclerView = findViewById(R.id.rvRecords)
        adapter = RecordAdapter()
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        items = store.getRecordings()
        adapter.notifyDataSetChanged()
        tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun play(meta: RecordingMeta) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(meta.uri), "audio/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "没有可用的音频播放器", Toast.LENGTH_SHORT).show()
        }
    }

    private fun share(meta: RecordingMeta) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mp4"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(meta.uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(intent, "分享录音"))
        } catch (e: Exception) {
            Toast.makeText(this, "分享失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun askDelete(meta: RecordingMeta) {
        AlertDialog.Builder(this)
            .setTitle("删除录音")
            .setMessage("确定删除「" + meta.name + "」这条录音吗？")
            .setPositiveButton("删除") { _, _ ->
                try {
                    contentResolver.delete(Uri.parse(meta.uri), null, null)
                } catch (e: Exception) {
                }
                store.removeRecording(meta.uri)
                refresh()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showActions(meta: RecordingMeta) {
        val options = arrayOf("分享", "删除")
        AlertDialog.Builder(this)
            .setTitle(meta.name)
            .setItems(options) { _, which ->
                if (which == 0) share(meta) else askDelete(meta)
            }
            .show()
    }

    private fun formatDuration(sec: Int): String {
        return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)
    }

    private fun formatSize(bytes: Long): String {
        val mb = bytes / 1024.0 / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    private inner class RecordAdapter : RecyclerView.Adapter<RecordVH>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_record, parent, false)
            return RecordVH(v)
        }

        override fun getItemCount(): Int = items.size

        override fun onBindViewHolder(holder: RecordVH, position: Int) {
            val meta = items[position]
            holder.tvName.text = meta.name
            holder.tvInfo.text = dateFmt.format(Date(meta.startMs)) +
                " · 时长 " + formatDuration(meta.durationSec) +
                " · " + formatSize(meta.sizeBytes)
            holder.itemView.setOnClickListener { play(meta) }
            holder.itemView.setOnLongClickListener {
                showActions(meta)
                true
            }
        }
    }
}

private class RecordVH(view: View) : RecyclerView.ViewHolder(view) {
    val tvName: TextView = view.findViewById(R.id.tvRecName)
    val tvInfo: TextView = view.findViewById(R.id.tvRecInfo)
}
