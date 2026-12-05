package com.bchess.android.data.rating.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bchess.android.data.rating.entity.ModalityEntity

@Dao
interface ModalityDao {

    @Query("SELECT * FROM modalities ORDER BY modeName")
    fun getAll(): List<ModalityEntity>

    @Query("SELECT * FROM modalities WHERE modeName = :name")
    fun getByName(name: String): ModalityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(modality: ModalityEntity)

    @Query("UPDATE modalities SET techo_maximo = :ceiling, calibration_delta = :delta, floor_minimo = :floor WHERE modeName = :name")
    fun updateCeiling(name: String, ceiling: Int, delta: Double, floor: Int)

    @Query("DELETE FROM modalities WHERE modeName = :name")
    fun delete(name: String)

    @Query("DELETE FROM modalities")
    fun deleteAll()
}
