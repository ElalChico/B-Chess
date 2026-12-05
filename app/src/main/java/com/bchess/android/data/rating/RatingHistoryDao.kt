package com.bchess.android.data.rating.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.bchess.android.data.rating.entity.RatingHistoryEntity

@Dao
interface RatingHistoryDao {

    @Query("SELECT * FROM rating_history ORDER BY rating_date DESC")
    fun getAll(): List<RatingHistoryEntity>

    @Query("SELECT * FROM rating_history ORDER BY rating_date DESC LIMIT :limit")
    fun getLast(limit: Int): List<RatingHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(history: RatingHistoryEntity)

    @Query("DELETE FROM rating_history WHERE id IN (SELECT id FROM rating_history ORDER BY rating_date ASC LIMIT (SELECT MAX(0, COUNT(*) - :keep) FROM rating_history))")
    fun cleanOldHistory(keep: Int)

    @Query("SELECT * FROM rating_history WHERE mode = :mode ORDER BY rating_date DESC")
    fun findByMode(mode: String): List<RatingHistoryEntity>

    @Query("SELECT * FROM rating_history WHERE is_bot = 1 ORDER BY rating_date DESC")
    fun findBotHistory(): List<RatingHistoryEntity>

    @Query("DELETE FROM rating_history")
    fun deleteAll()
}
