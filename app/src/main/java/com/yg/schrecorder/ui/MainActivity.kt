package com.yg.schrecorder.ui

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yg.schrecorder.R
import com.yg.schrecorder.core.ScheduleEngine
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.data.ScheduleStore
import com.yg.schrecorder.service.RecorderService
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private lateinit var store: ScheduleStore
    private lateinit var tvStatus: TextView
    private lateinit var tvNext: TextView
    private lateinit var tvToday: TextView
    private lateinit var btnToggle: Button
    private lateinit var tvEmpty: TextView
    private lateinit var ruleAdapter: RuleAdapter

    private val handler = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 3000L)
        }
    }

    private val fmtNext: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
    private val fmtDate: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = ScheduleStore(this)

        tvStatus = findViewById(R.id.tvStatus)
        tvNext = findViewById(R.id.tvNext)
        tvToday = findViewById(R.id.tvToday)
        btnToggle = findViewById(R.id.btnToggle)
        tvEmpty = findViewById(R.id.tvEmpty)
        val rvRules: RecyclerView = findViewById(R.id.rvRules)

        ruleAdapter = RuleAdapter(
            onClick = { rule -> openRuleEdit(rule.id) },
            onToggle = { rule, enabled ->
                store.addOrUpdateRule(rule.copy(enabled = enabled))
                refreshAll()
            },
            onLongClick = { rule -> confirmDelete(rule) }
        )
        rvRules.layoutManager = LinearLayoutManager(this)
        rvRules.adapter = ruleAdapter

        btnToggle.setOnClickListener { onToggleService() }
        findViewById<Button>(R.id.btnKeepAlive).setOnClickListener { showKeepAliveDialog() }
        findViewById<Button>(R.id.btnNewRule).setOnClickListener { openRuleEdit(0L) }
        findViewById<Button>(R.id.btnSpecialDates).setOnClickListener {
            startActivity(Intent(this, SpecialDatesActivity::class.java))
        }
        findViewById<Button>(R.id.btnRecords).setOnClickListener {
            startActivity(Intent(this, RecordsActivity::class.java))
        }

        ensurePermissions()
    }

    override fun onResume() {
        super.onResume()
        if (store.isServiceEnabled()) {
            // 服务可能被系统回收过，回到前台时重新拉一下
            RecorderService.sync(this)
        }
        refreshAll()
        handler.removeCallbacks(refresher)
        handler.post(refresher)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refresher)
    }

    private fun refreshAll() {
        val rules = store.getRules()
        ruleAdapter.submit(rules)
        tvEmpty.visibility = if (rules.isEmpty()) View.VISIBLE else View.GONE
        btnToggle.text = if (store.isServiceEnabled()) "停止定时录音" else "开启定时录音"
        refreshStatus()
    }

    private fun refreshStatus() {
        val enabled = store.isServiceEnabled()
        val recording = store.getRecordingRule()
        tvStatus.text = when {
            !enabled -> "未开启 · 点下面按钮开启定时录音"
            recording != null -> "正在录音：$recording"
            else -> "运行中 · 等待到点录音"
        }

        val rules = store.getRules()
        val special = store.getSpecialMap()
        val now = LocalDateTime.now()
        val next = ScheduleEngine.nextTransition(rules, now, special)
        tvNext.text = if (next == null) {
            "没有启用的规则"
        } else {
            "下次状态切换：" + next.format(fmtNext)
        }

        val kind = ScheduleEngine.dayKind(now.toLocalDate(), special)
        val kindText = when (kind) {
            ScheduleEngine.DayKind.WORKDAY -> "工作日"
            ScheduleEngine.DayKind.WEEKEND -> "周末"
            ScheduleEngine.DayKind.HOLIDAY -> "法定节假日"
        }
        tvToday.text = "今天：" + now.format(fmtDate) + "（" + kindText + "）"
    }

    private fun onToggleService() {
        if (store.isServiceEnabled()) {
            store.setServiceEnabled(false)
            stopService(Intent(this, RecorderService::class.java))
            refreshAll()
            return
        }
        if (!ensurePermissions()) {
            Toast.makeText(this, "请先授予麦克风权限", Toast.LENGTH_SHORT).show()
            return
        }
        if (store.getRules().isEmpty()) {
            Toast.makeText(this, "请先新建一条录音规则", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            store.setServiceEnabled(true)
            RecorderService.start(this)
            refreshAll()
        } catch (e: Exception) {
            store.setServiceEnabled(false)
            Toast.makeText(this, "启动失败，请检查麦克风权限", Toast.LENGTH_LONG).show()
        }
    }

    private fun openRuleEdit(id: Long) {
        val intent = Intent(this, RuleEditActivity::class.java)
        intent.putExtra(RuleEditActivity.EXTRA_ID, id)
        startActivity(intent)
    }

    private fun confirmDelete(rule: Rule) {
        AlertDialog.Builder(this)
            .setTitle("删除规则")
            .setMessage("确定删除「" + rule.name + "」吗？")
            .setPositiveButton("删除") { _, _ ->
                store.deleteRule(rule.id)
                refreshAll()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    // ---------- 权限 ----------

    private fun ensurePermissions(): Boolean {
        val need = ArrayList<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            need.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            need.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (need.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, need.toTypedArray(), REQ_PERMISSIONS)
            return false
        }
        return true
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_PERMISSIONS) {
            val audioOk = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (audioOk) {
                Toast.makeText(this, "麦克风权限已授予，可以开启定时录音了", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ---------- 红米 / 小米 保活引导 ----------

    private fun showKeepAliveDialog() {
        val items = arrayOf(
            "自启动（MIUI 安全中心）",
            "省电策略 → 无限制（电池优化）",
            "显示在其他应用上层（可选）",
            "打开应用详情"
        )
        AlertDialog.Builder(this)
            .setTitle("红米 / 小米 保活设置")
            .setMessage(
                "为保证锁屏、后台也能到点录音，建议依次完成：\n" +
                    "1. 自启动：允许\n" +
                    "2. 省电策略：无限制\n" +
                    "3. 最近任务里锁定本应用\n" +
                    "4. 显示在其他应用上层：允许（可选，提升后台唤醒成功率）"
            )
            .setItems(items) { _, which ->
                when (which) {
                    0 -> openMiuiAutoStart()
                    1 -> openBatterySetting()
                    2 -> openOverlaySetting()
                    3 -> openAppDetails()
                }
            }
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun openAppDetails() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (e: Exception) {
        }
    }

    private fun openMiuiAutoStart() {
        try {
            val i = Intent()
            i.component = ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity"
            )
            startActivity(i)
        } catch (e: Exception) {
            openAppDetails()
        }
    }

    private fun openBatterySetting() {
        try {
            val pm = getSystemService(PowerManager::class.java)
            if (pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } else {
                startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (ex: Exception) {
            }
        }
    }

    private fun openOverlaySetting() {
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (e: Exception) {
        }
    }

    companion object {
        private const val REQ_PERMISSIONS = 100
    }
}
