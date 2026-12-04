package com.bchess.android.data.rating

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.bchess.android.data.rating.entity.MatchEntity
import com.bchess.android.data.rating.entity.ModalityEntity
import com.bchess.android.data.rating.entity.ProfileEntity
import com.bchess.android.data.rating.entity.RatingHistoryEntity
import com.bchess.android.data.rating.dao.MatchDao
import com.bchess.android.data.rating.dao.ModalityDao
import com.bchess.android.data.rating.dao.ProfileDao
import com.bchess.android.data.rating.dao.RatingHistoryDao

@Database(entities = [ProfileEntity::class, ModalityEntity::class, MatchEntity::class, RatingHistoryEntity::class], version = 1, exportSchema = false)
abstract class RatingDatabase : RoomDatabase() {

    abstract fun profileDao(): ProfileDao
    abstract fun modalityDao(): ModalityDao
    abstract fun matchDao(): MatchDao
    abstract fun ratingHistoryDao(): RatingHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: RatingDatabase? = null

        fun getDatabase(context: Context): RatingDatabase {
            // Si la instancia ya existe, la devolvemos; si no, la creamos
            return INSTANCE ?: synchronized(this) {
                val database = Room.databaseBuilder(
                    context.applicationContext,
                    RatingDatabase::class.java,
                    "bchess_rating.db"
                ).build()
                INSTANCE = database
                database
            }
        }
    }
}
