package com.yg.schrecorder.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yg.schrecorder.data.ScheduleStore

/** 开机后如果定时录音处于开启状态，尝试自动恢复前台服务 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == "android.intent.action.QUICKBOOT_POWERON") {
            val store = ScheduleStore(context)
            if (store.isServiceEnabled()) {
                try {
                    RecorderService.start(context)
                } catch (e: Exception) {
                    // Android 14+ 可能禁止从后台启动麦克风类型前台服务，
                    // 用户手动打开 App 并重新点「开启定时录音」即可恢复。
                }
            }
        }
    }
}
