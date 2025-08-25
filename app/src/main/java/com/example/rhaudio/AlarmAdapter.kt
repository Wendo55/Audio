package com.example.rhaudio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.recyclerview.widget.RecyclerView

class AlarmAdapter(
    private val alarmList: MutableList<AlarmData>,
    private val context: MainActivity
) : RecyclerView.Adapter<AlarmAdapter.ViewHolder>() {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTime: TextView = itemView.findViewById(R.id.tvTime)
        val tvAudio: TextView = itemView.findViewById(R.id.tvAudio)
        val tvDays: TextView = itemView.findViewById(R.id.tvDays)
        val switchActivate: Switch = itemView.findViewById(R.id.switchActivate)
        val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_alarm, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = alarmList.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val alarm = alarmList[position]

        val hourStr = if (alarm.hour < 10) "0${alarm.hour}" else "${alarm.hour}"
        val minStr = if (alarm.minute < 10) "0${alarm.minute}" else "${alarm.minute}"
        holder.tvTime.text = "$hourStr:$minStr"
        holder.tvAudio.text = "Audio: ${alarm.audioUri.substringAfterLast('/')}"
        holder.tvDays.text = alarm.diasSemana.joinToString(", ") { day ->
            when (day) {
                0 -> "Dom"
                1 -> "Lun"
                2 -> "Mar"
                3 -> "Mié"
                4 -> "Jue"
                5 -> "Vie"
                6 -> "Sáb"
                else -> ""
            }
        }

        holder.switchActivate.isChecked = alarm.active
        holder.switchActivate.setOnCheckedChangeListener { _, isChecked ->
            alarm.active = isChecked
            if (!isChecked) {
                context.cancelAlarmById(alarm.id, alarm.diasSemana)
            } else {
                context.scheduleAlarmForDays(alarm)
            }
            context.saveAlarms()
        }

        holder.btnDelete.setOnClickListener {
            context.cancelAlarmById(alarm.id, alarm.diasSemana)
            alarmList.removeAt(position)
            notifyItemRemoved(position)
            notifyItemRangeChanged(position, alarmList.size)
            context.saveAlarms()
        }
    }
}