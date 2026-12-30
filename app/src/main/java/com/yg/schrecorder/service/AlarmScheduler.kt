package com.yg.schrecorder.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.yg.schrecorder.core.ScheduleEngine
import com.yg.schrecorder.data.Rule
import com.yg.schrecorder.data.SpecialKind
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 在下一个「开始/停止」时间点设置闹钟，作为常驻前台服务轮询之外的第二重保险。
 */
object AlarmScheduler {

    const val ACTION_ALARM = "com.yg.schrecorder.action.ALARM"
    private const val REQUEST_CODE = 200

    fun scheduleNext(
        context: Context,
        rules: List<Rule>,
        special: Map<String, SpecialKind>,
        now: LocalDateTime
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, AlarmReceiver::class.java).setAction(ACTION_ALARM)
        val pi = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val next = ScheduleEngine.nextTransition(rules, now, special)
        if (next == null) {
            am.cancel(pi)
            return
        }

        val triggerAt = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() + 1000L
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }
}
