package com.example.rhaudio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.AlarmManager
import android.app.PendingIntent
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.*

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val shared = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
            val json = shared.getString("alarm_list", null)
            if (!json.isNullOrEmpty()) {
                val type = object : TypeToken<MutableList<AlarmData>>() {}.type
                val alarmList: MutableList<AlarmData> = Gson().fromJson(json, type)

                alarmList.filter { it.active }.forEach { alarm ->
                    alarm.diasSemana.forEach { dia ->
                        val fecha = calcularFechaParaDia(dia, alarm.hour, alarm.minute)
                        val intentAlarm = Intent(context, AlarmReceiver::class.java).apply {
                            putExtra("audioUri", alarm.audioUri)
                            putExtra("alarmId", alarm.id)
                        }
                        val pendingIntent = PendingIntent.getBroadcast(
                            context,
                            alarm.id * 10 + dia,
                            intentAlarm,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            fecha.timeInMillis,
                            pendingIntent
                        )
                    }
                }
            }
        }
    }

    private fun calcularFechaParaDia(dia: Int, hour: Int, minute: Int): Calendar {
        val now = Calendar.getInstance()
        val todayIndex = now.get(Calendar.DAY_OF_WEEK) - 1
        var daysUntilNext = (dia - todayIndex + 7) % 7
        if (daysUntilNext == 0 && now.get(Calendar.HOUR_OF_DAY) > hour ||
            (now.get(Calendar.HOUR_OF_DAY) == hour && now.get(Calendar.MINUTE) >= minute)) {
            daysUntilNext = 7
        }

        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysUntilNext)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}