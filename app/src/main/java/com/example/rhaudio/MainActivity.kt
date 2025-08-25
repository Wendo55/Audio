package com.example.rhaudio

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var btnShowAddAlarm: Button
    private lateinit var layoutAddAlarm: LinearLayout
    private lateinit var timePicker: TimePicker
    private lateinit var btnSelectAudio: Button
    private lateinit var btnAddAlarm: Button
    private lateinit var recyclerAlarms: RecyclerView
    private lateinit var checkDays: List<CheckBox>
    private lateinit var btnMostrarResumen: Button

    private var selectedAudio: Uri? = null
    val alarmList = mutableListOf<AlarmData>()
    private lateinit var adapter: AlarmAdapter
    private var alarmId = 0

    private val pickAudioLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) selectedAudio = uri
            else Toast.makeText(this, "No seleccionaste audio", Toast.LENGTH_SHORT).show()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        btnShowAddAlarm = findViewById(R.id.btnShowAddAlarm)
        layoutAddAlarm = findViewById(R.id.layoutAddAlarm)
        timePicker = findViewById(R.id.timePickerAdd)
        btnSelectAudio = findViewById(R.id.btnSelectAudio)
        btnAddAlarm = findViewById(R.id.btnAddAlarm)
        recyclerAlarms = findViewById(R.id.recyclerAlarms)
        btnMostrarResumen = findViewById(R.id.btnMostrarResumen)

        checkDays = listOf(
            findViewById(R.id.cbDomingo),
            findViewById(R.id.cbLunes),
            findViewById(R.id.cbMartes),
            findViewById(R.id.cbMiercoles),
            findViewById(R.id.cbJueves),
            findViewById(R.id.cbViernes),
            findViewById(R.id.cbSabado)
        )

        adapter = AlarmAdapter(alarmList, this)
        recyclerAlarms.layoutManager = LinearLayoutManager(this)
        recyclerAlarms.adapter = adapter

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.READ_MEDIA_AUDIO), 101)
            }
        } else {
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), 101)
            }
        }

        btnShowAddAlarm.setOnClickListener {
            layoutAddAlarm.visibility =
                if (layoutAddAlarm.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        btnSelectAudio.setOnClickListener { pickAudioLauncher.launch("audio/*") }

        timePicker.setIs24HourView(false)

        loadAlarms()

        btnAddAlarm.setOnClickListener {
            if (selectedAudio == null) {
                Toast.makeText(this, "Selecciona un audio primero", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val hour = timePicker.hour
            val minute = timePicker.minute

            val diasSeleccionados = checkDays.mapIndexedNotNull { index, cb ->
                if (cb.isChecked) index else null
            }
            if (diasSeleccionados.isEmpty()) {
                Toast.makeText(this, "Selecciona al menos un día", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (existeAlarmaDuplicada(hour, minute, diasSeleccionados)) {
                Toast.makeText(this, "Ya existe una alarma a esa hora", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val id = alarmId++
            val alarmData =
                AlarmData(hour, minute, selectedAudio.toString(), diasSeleccionados, id, true)
            alarmList.add(alarmData)
            adapter.notifyDataSetChanged()
            saveAlarms()

            scheduleAlarmForDays(alarmData)

            Toast.makeText(this, "Audio programado", Toast.LENGTH_SHORT).show()

            layoutAddAlarm.visibility = View.GONE
            checkDays.forEach { it.isChecked = false }
        }

        btnMostrarResumen.setOnClickListener {
            mostrarResumenAlarmas()
        }
    }

    private fun existeAlarmaDuplicada(hour: Int, minute: Int, dias: List<Int>): Boolean {
        return alarmList.any { alarm ->
            alarm.hour == hour &&
                    alarm.minute == minute &&
                    alarm.diasSemana.any { it in dias }
        }
    }

    fun scheduleAlarmForDays(alarm: AlarmData) {
        if (!alarm.active) return

        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager

        alarm.diasSemana.forEach { dia ->
            val fecha = calcularFechaParaDia(dia, alarm.hour, alarm.minute)
            val intent = Intent(this, AlarmReceiver::class.java).apply {
                putExtra("audioUri", alarm.audioUri)
                putExtra("alarmId", alarm.id)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                alarm.id * 10 + dia,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        fecha.timeInMillis,
                        pendingIntent
                    )
                } else {
                    Toast.makeText(
                        this,
                        "No se pueden programar alarmas exactas en este dispositivo",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    fecha.timeInMillis,
                    pendingIntent
                )
            }
        }
    }

    fun cancelAlarmById(id: Int, dias: List<Int>) {
        val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        dias.forEach { dia ->
            val intent = Intent(this, AlarmReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                this,
                id * 10 + dia,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        }
    }

    fun calcularFechaParaDia(dia: Int, hour: Int, minute: Int): Calendar {
        val now = Calendar.getInstance()
        val todayIndex = now.get(Calendar.DAY_OF_WEEK) - 1
        var daysUntilNext = (dia - todayIndex + 7) % 7
        if (daysUntilNext == 0 && now.get(Calendar.HOUR_OF_DAY) > hour ||
            (now.get(Calendar.HOUR_OF_DAY) == hour && now.get(Calendar.MINUTE) >= minute)
        ) {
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

    fun calcularProximaFecha(alarm: AlarmData, ahora: Calendar): Calendar {
        val todayIndex = ahora.get(Calendar.DAY_OF_WEEK) - 1

        for (i in 0..6) {
            val checkDay = (todayIndex + i) % 7
            if (alarm.diasSemana.contains(checkDay)) {
                val fecha = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, i)
                    set(Calendar.HOUR_OF_DAY, alarm.hour)
                    set(Calendar.MINUTE, alarm.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                if (fecha.after(ahora)) {
                    return fecha
                }
            }
        }

        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 7)
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun saveAlarms() {
        val shared = getSharedPreferences("alarms", MODE_PRIVATE)
        val editor = shared.edit()
        val gson = Gson()
        val json = gson.toJson(alarmList)
        editor.putString("alarm_list", json)
        editor.apply()
    }

    fun loadAlarms() {
        val shared = getSharedPreferences("alarms", MODE_PRIVATE)
        val json = shared.getString("alarm_list", null)
        if (!json.isNullOrEmpty()) {
            val type = object : TypeToken<MutableList<AlarmData>>() {}.type
            val savedList: MutableList<AlarmData> = Gson().fromJson(json, type)
            alarmList.clear()
            alarmList.addAll(savedList)
            adapter.notifyDataSetChanged()
        }
    }

    private fun mostrarResumenAlarmas() {
        val now = Calendar.getInstance()
        val resumen = StringBuilder()
        val diasNombres = listOf("Dom", "Lun", "Mar", "Mié", "Jue", "Vie", "Sáb")

        val activas = alarmList.filter { it.active }
        if (activas.isEmpty()) {
            Toast.makeText(this, "No hay alarmas activas", Toast.LENGTH_SHORT).show()
            return
        }

        activas.forEach { alarm ->
            val diasStr = alarm.diasSemana.joinToString(", ") { diasNombres[it] }
            resumen.append("Hora: %02d:%02d - Días: %s\n".format(alarm.hour, alarm.minute, diasStr))

            val next = calcularProximaFecha(alarm, now)
            val diffMillis = next.timeInMillis - now.timeInMillis
            val diffMinutes = diffMillis / (1000 * 60)
            val horas = diffMinutes / 60
            val minutos = diffMinutes % 60

            resumen.append("Próxima ejecución: ${next.time} (en ${horas}h ${minutos}m)\n\n")
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("Resumen de alarmas")
            .setMessage(resumen.toString())
            .setPositiveButton("Cerrar", null)
            .show()
    }
}