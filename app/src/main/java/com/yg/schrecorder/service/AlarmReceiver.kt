package com.yg.schrecorder.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.yg.schrecorder.data.ScheduleStore

/** 精确闹钟触发时，唤醒服务做一次状态检查 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = ScheduleStore(context)
        if (!store.isServiceEnabled()) return
        RecorderService.sync(context)
    }
}
