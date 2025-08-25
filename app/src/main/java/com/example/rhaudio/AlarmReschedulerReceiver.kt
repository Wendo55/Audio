package com.example.rhaudio

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.*

class AlarmReschedulerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra("alarmId", -1)
        if (alarmId == -1) return

        val shared = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        val json = shared.getString("alarm_list", null) ?: return
        val type = object : TypeToken<MutableList<AlarmData>>() {}.type
        val alarmList: MutableList<AlarmData> = Gson().fromJson(json, type)
        val alarm = alarmList.find { it.id == alarmId } ?: return

        if (alarm.active) {
            val nextDate = calcularProximaFecha(alarm, Calendar.getInstance())
            val newIntent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra("audioUri", alarm.audioUri)
                putExtra("alarmId", alarm.id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                alarm.id,
                newIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        nextDate.timeInMillis,
                        pendingIntent
                    )
                } else {
                    Toast.makeText(context, "No se pueden reprogramar alarmas exactas", Toast.LENGTH_SHORT).show()
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    nextDate.timeInMillis,
                    pendingIntent
                )
            }
        }
    }

    private fun calcularProximaFecha(alarm: AlarmData, ahora: Calendar): Calendar {
        val todayIndex = ahora.get(Calendar.DAY_OF_WEEK) - 1
        for (i in 1..7) {
            val checkDay = (todayIndex + i) % 7
            if (alarm.diasSemana.contains(checkDay)) {
                return Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, i)
                    set(Calendar.HOUR_OF_DAY, alarm.hour)
                    set(Calendar.MINUTE, alarm.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
            }
        }
        return ahora
    }
}