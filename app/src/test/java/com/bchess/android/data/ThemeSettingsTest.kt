package com.bchess.android.data

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeSettingsTest {
    @Test
    fun lichessThemeUsesBrownPalette() {
        assertEquals("Lichess", BoardTheme.LICHESS.labelEn)
        assertEquals(Color(0xFFF0D9B5), BoardTheme.LICHESS.lightSquare)
        assertEquals(Color(0xFFB58863), BoardTheme.LICHESS.darkSquare)
    }

    @Test
    fun pieceSetDefaultsToLichessClassic() {
        // El default se cambió de LICHESS ("Vector", glitcheado) a CBURNETT
        // ("Lichess · Clásico") en dadbd58; el test quedó desactualizado.
        assertEquals(PieceSet.CBURNETT, PieceSet.DEFAULT)
        assertEquals("Lichess · Clásico", PieceSet.DEFAULT.labelEs)
    }

    @Test
    fun soundPackDefaultsToLichess() {
        assertEquals(SoundPack.LICHESS, SoundPack.DEFAULT)
    }
}
