package com.bchess.android.data.rating.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rating_history")
data class RatingHistoryEntity(
    @PrimaryKey
    var id: String = "",               // UUID único por entrada de historial
    @ColumnInfo(name = "profile_id")
    var profileId: String = "",
    @ColumnInfo(name = "rating_date")
    var ratingDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "elo_before")
    var eloBefore: Int = 1500,
    @ColumnInfo(name = "sigma_before")
    var sigmaBefore: Double = 200.0,
    @ColumnInfo(name = "elo_after")
    var eloAfter: Int = 1500,
    @ColumnInfo(name = "sigma_after")
    var sigmaAfter: Double = 200.0,
    @ColumnInfo(name = "opponent_elo")
    var opponentElo: Int = 1500,
    @ColumnInfo(name = "opponent_sigma")
    var opponentSigma: Double = 200.0,
    @ColumnInfo(name = "mode")
    var mode: String = "clasico",
    @ColumnInfo(name = "location")
    var location: String = "offline",  // offline, p2p, lan, bot
    @ColumnInfo(name = "game_result")
    var gameResult: String = "0-1",    // 1-0, 0-1, 1/2-1/2
    @ColumnInfo(name = "is_bot")
    var isBot: Boolean = false,
    @ColumnInfo(name = "notes")
    var notes: String = ""
)
