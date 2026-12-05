package com.bchess.android.data.rating.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bchess.android.data.rating.entity.ProfileEntity

@Dao
interface ProfileDao {

    @Query("SELECT * FROM profiles LIMIT 1")
    fun getCurrent(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(profile: ProfileEntity)

    @Query("UPDATE profiles SET current_elo = :elo, current_sigma = :sigma, status = :status, updated_at = :now WHERE id = :id")
    fun update(id: String, elo: Int, sigma: Double, status: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE profiles SET current_mode = :mode, current_elo = :elo, current_sigma = :sigma, status = :status, calibration_games = calibration_games + 1, updated_at = :now WHERE id = :id")
    fun updateMode(id: String, mode: String, elo: Int, sigma: Double, status: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM profiles WHERE id = :id")
    fun delete(id: String)

    @Query("DELETE FROM profiles")
    fun deleteAll()
}
