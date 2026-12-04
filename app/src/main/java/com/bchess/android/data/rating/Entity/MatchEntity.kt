package com.bchess.android.data.rating.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey
    var id: String = "",               // UUID único de la partida
    @ColumnInfo(name = "fen")
    var fen: String = STANDARD_FEN,
    @ColumnInfo(name = "local_color")
    var localColor: String = "white",
    @ColumnInfo(name = "opponent_color")
    var opponentColor: String = "black",
    @ColumnInfo(name = "start_time_ms")
    var startTimeMs: Long = 0L,
    @ColumnInfo(name = "increment_ms")
    var incrementMs: Long = 0L,
    @ColumnInfo(name = "time_control")
    var timeControl: String = "0+0",
    @ColumnInfo(name = "result")
    var result: String = "0-1",        // 1-0, 0-1, 1/2-1/2
    @ColumnInfo(name = "opponent_elo")
    var opponentElo: Int = 1500,
    @ColumnInfo(name = "opponent_sigma")
    var opponentSigma: Double = 200.0,
    @ColumnInfo(name = "engine_level")
    var engineLevel: String = "stockfish",
    @ColumnInfo(name = "is_bot")
    var isBot: Boolean = false,
    @ColumnInfo(name = "pgn")
    var pgn: String = "",
    @ColumnInfo(name = "date_ms")
    var dateMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "mode")
    var mode: String = "clasico"
)

const val STANDARD_FEN="rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQ - 0 1"
