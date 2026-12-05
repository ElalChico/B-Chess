package com.bchess.android.data.rating.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bchess.android.data.rating.entity.MatchEntity

@Dao
interface MatchDao {

    @Query("SELECT * FROM matches ORDER BY date_ms DESC")
    fun getAll(): List<MatchEntity>

    @Query("SELECT * FROM matches ORDER BY date_ms DESC LIMIT :limit")
    fun getLast(limit: Int): List<MatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertAll(vararg matches: MatchEntity)

    @Query("DELETE FROM matches WHERE id IN (SELECT id FROM matches ORDER BY date_ms ASC LIMIT (SELECT MAX(0, COUNT(*) - :keep) FROM matches))")
    fun cleanOldMatches(keep: Int)

    @Query("SELECT * FROM matches WHERE mode = :mode ORDER BY date_ms DESC")
    fun findByMode(mode: String): List<MatchEntity>

    @Query("SELECT * FROM matches WHERE is_bot = 1 ORDER BY date_ms DESC")
    fun findBotMatches(): List<MatchEntity>

    @Query("DELETE FROM matches")
    fun deleteAll()
}
