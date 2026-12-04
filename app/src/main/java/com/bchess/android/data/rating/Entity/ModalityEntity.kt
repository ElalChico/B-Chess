package com.bchess.android.data.rating.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "modalities")
data class ModalityEntity(
    @PrimaryKey
    var modeName: String = "",         // clasico, blitz, rapido, bullet, correspondencia
    @ColumnInfo(name = "k_factor")
    var kFactor: Int = 40,
    @ColumnInfo(name = "sigma_inicial")
    var sigmaInicial: Double = 400.0,
    @ColumnInfo(name = "sigma_comun")
    var sigmaComun: Double = 200.0,
    @ColumnInfo(name = "sigma_modo")
    var sigmaModo: Double = 200.0,
    @ColumnInfo(name = "techo_maximo")
    var techoMaximo: Int = 3500,
    @ColumnInfo(name = "calibration_delta")
    var calibrationDelta: Double = 8.0,
    @ColumnInfo(name = "floor_minimo")
    var floorMinimo: Int = 800,
    @ColumnInfo(name = "created_at")
    var createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    var updatedAt: Long = System.currentTimeMillis()
)
