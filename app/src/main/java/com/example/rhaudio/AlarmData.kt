package com.example.rhaudio

import java.io.Serializable

data class AlarmData(
    val hour: Int,
    val minute: Int,
    val audioUri: String,
    val diasSemana: List<Int>, // 0 = domingo ... 6 = sábado
    val id: Int,
    var active: Boolean = true
) : Serializable
