package com.bchess.android.data.rating.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "profiles")
@Serializable
data class ProfileEntity(
    @PrimaryKey
    var id: String = "",             // UUID del perfil / nombre de usuario
    @ColumnInfo(name = "username")
    var username: String = "Jugador",
    @ColumnInfo(name = "display_name")
    var displayName: String = "",
    @ColumnInfo(name = "current_mode")
    var currentMode: String = "clasico",
    @ColumnInfo(name = "current_elo")
    var currentElo: Int = 1500,
    @ColumnInfo(name = "current_sigma")
    var currentSigma: Double = 200.0,
    @ColumnInfo(name = "status")
    var status: String = "uncalibrated", // uncalibrated / provisional / official / stable / elite
    @ColumnInfo(name = "calibration_games")
    var calibrationGames: Int = 0,
    @ColumnInfo(name = "global_score")
    var globalScore: Double = 1500.0,    // Puntaje Global (promedio ponderado 1/σ²)
    @ColumnInfo(name = "config_hash")
    var configHash: String = "",
    @ColumnInfo(name = "last_calibration")
    var lastCalibration: Long = 0,
    @ColumnInfo(name = "created_at")
    var createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    var updatedAt: Long = System.currentTimeMillis()
)
