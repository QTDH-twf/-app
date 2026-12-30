package com.yg.schrecorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.yg.schrecorder.core.ScheduleEngine
import com.yg.schrecorder.data.RecordingMeta
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.data.ScheduleStore
import com.yg.schrecorder.ui.MainActivity
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 常驻前台服务（microphone 类型）：
 * 每 10 秒检查一次当前是否落在某个规则的时间段内，到点自动开始/停止录音。
 * 同时用 AlarmManager 在下一个切换点唤醒，作为第二重保险。
 */
class RecorderService : Service() {

    companion object {
        private const val TAG = "RecorderService"
        private const val CHANNEL_ID = "recorder_channel"
        private const val NOTIF_ID = 1001
        private const val CHECK_INTERVAL_MS = 10_000L
        private const val AUTHORITY = "com.yg.schrecorder.fileprovider"

        const val ACTION_ON = "com.yg.schrecorder.action.ON"
        const val ACTION_SYNC = "com.yg.schrecorder.action.SYNC"

        /** 用户点「开启定时录音」 */
        fun start(context: Context) {
            val i = Intent(context, RecorderService::class.java).setAction(ACTION_ON)
            ContextCompat.startForegroundService(context, i)
        }

        /** 闹钟触发 / 开机恢复：服务已在运行则同步一次，未运行则尝试拉起 */
        fun sync(context: Context) {
            val i = Intent(context, RecorderService::class.java).setAction(ACTION_SYNC)
            try {
                ContextCompat.startForegroundService(context, i)
            } catch (e: Exception) {
                Log.w(TAG, "sync: startForegroundService failed", e)
            }
        }
    }

    private lateinit var store: ScheduleStore
    private val handler = Handler(Looper.getMainLooper())
    private var recorder: MediaRecorder? = null
    private var recordingRuleName: String? = null
    private var recordingUri: Uri? = null
    private var recordingFile: File? = null
    private var recordingStartMs: Long = 0L
    private var ticking = false

    private val ticker = object : Runnable {
        override fun run() {
            if (!ticking) return
            try {
                doTick()
            } catch (e: Exception) {
                Log.e(TAG, "tick failed", e)
            }
            if (ticking) handler.postDelayed(this, CHECK_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = ScheduleStore(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_ON) store.setServiceEnabled(true)

        if (!store.isServiceEnabled()) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            startInForeground()
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            if (action == ACTION_ON) store.setServiceEnabled(false)
            stopSelf()
            return START_NOT_STICKY
        }

        ticking = true
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        return START_STICKY
    }

    private fun startInForeground() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
    }

    private fun createChannel() {
        val ch = NotificationChannel(CHANNEL_ID, "定时录音", NotificationManager.IMPORTANCE_LOW)
        ch.description = "定时录音服务运行状态"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification {
        val open = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            0,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val recName = recordingRuleName
        val title = if (recName != null) "正在录音：$recName" else "定时录音运行中"
        val text = if (recName != null) "到设定时间自动停止" else "到设定时间自动开始录音"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun notifyState() {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.notify(NOTIF_ID, buildNotification())
        } catch (e: Exception) {
            Log.w(TAG, "notify failed", e)
        }
    }

    private fun doTick() {
        if (!store.isServiceEnabled()) {
            ticking = false
            handler.removeCallbacks(ticker)
            stopRecording()
            stopSelf()
            return
        }

        val rules = store.getRules()
        val special = store.getSpecialMap()
        val now = LocalDateTime.now()
        val active = ScheduleEngine.currentRule(rules, now, special)

        if (active != null) {
            if (recorder == null) startRecording(active)
        } else {
            if (recorder != null) stopRecording()
        }

        notifyState()
        AlarmScheduler.scheduleNext(this, rules, special, now)
    }

    @Suppress("DEPRECATION")
    private fun startRecording(rule: Rule) {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val fileName = "REC_$stamp"
        var raw: MediaRecorder? = null
        try {
            val rec: MediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                MediaRecorder()
            }
            raw = rec
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioSamplingRate(44100)
            rec.setAudioEncodingBitRate(128000)
            rec.setAudioChannels(1)

            val uri = createMediaStoreOutput(fileName)
            if (uri != null) {
                rec.setOutputFile(this, uri)
                recordingUri = uri
                recordingFile = null
            } else {
                val file = createPrivateOutput(fileName)
                rec.setOutputFile(file.absolutePath)
                recordingUri = null
                recordingFile = file
            }

            rec.prepare()
            rec.start()
            recorder = rec
            recordingRuleName = rule.name
            recordingStartMs = System.currentTimeMillis()
            store.setRecordingRule(rule.name)
            Log.i(TAG, "recording started: $fileName rule=${rule.name}")
        } catch (e: Exception) {
            Log.e(TAG, "startRecording failed", e)
            try {
                raw?.release()
            } catch (ex: Exception) {
            }
            recorder = null
            recordingUri = null
            recordingFile = null
            recordingRuleName = null
            store.setRecordingRule(null)
        }
        notifyState()
    }

    private fun createMediaStoreOutput(name: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$name.m4a")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/定时录音")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            contentResolver.insert(collection, values)
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore insert failed", e)
            null
        }
    }

    private fun createPrivateOutput(name: String): File {
        val base = getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: filesDir
        val dir = File(base, "定时录音")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$name.m4a")
    }

    private fun stopRecording() {
        val rec = recorder ?: return
        recorder = null
        val uri = recordingUri
        val file = recordingFile
        val startMs = recordingStartMs
        val ruleName = recordingRuleName ?: "定时录音"
        recordingUri = null
        recordingFile = null
        recordingRuleName = null
        recordingStartMs = 0L

        try {
            rec.stop()
        } catch (e: Exception) {
            Log.w(TAG, "MediaRecorder.stop failed", e)
        }
        try {
            rec.release()
        } catch (e: Exception) {
        }

        val durationSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()

        var finalUri: Uri? = uri
        if (uri != null) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                    put(MediaStore.Audio.Media.DURATION, durationSec * 1000)
                }
                contentResolver.update(uri, values, null, null)
            } catch (e: Exception) {
                Log.w(TAG, "finalize MediaStore item failed", e)
            }
        } else if (file != null) {
            finalUri = try {
                FileProvider.getUriForFile(this, AUTHORITY, file)
            } catch (e: Exception) {
                Uri.fromFile(file)
            }
        }

        store.setRecordingRule(null)
        if (finalUri == null) return

        val size = getSize(finalUri, file)
        store.addRecording(RecordingMeta(finalUri.toString(), ruleName, startMs, durationSec, size))
        Log.i(TAG, "recording saved: $finalUri duration=$durationSec size=$size")
        notifyState()
    }

    private fun getSize(uri: Uri, file: File?): Long {
        if (file != null && file.exists()) return file.length()
        return try {
            contentResolver.openFileDescriptor(uri, "r")?.use { pfd -> pfd.statSize } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    override fun onDestroy() {
        ticking = false
        handler.removeCallbacks(ticker)
        stopRecording()
        store.setRecordingRule(null)
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (e: Exception) {
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
