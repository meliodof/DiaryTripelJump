package com.example.diarytripeljump

import androidx.compose.ui.graphics.Color
import com.example.diarytripeljump.data.CustomPalette
import com.example.diarytripeljump.ui.theme.WidgetColors
import com.example.diarytripeljump.ui.theme.diaryColorScheme
import com.example.diarytripeljump.ui.theme.contrast
import com.example.diarytripeljump.ui.theme.readableOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomPaletteTest {

    @Test
    fun palette_survivesSaving() {
        val palette = CustomPalette(-1, -16777216, 123456)
        assertEquals(palette, CustomPalette.decode(palette.encode()))
    }

    @Test
    fun brokenSavedValue_isIgnored() {
        assertNull(CustomPalette.decode(null))
        assertNull(CustomPalette.decode("1,2"))
        assertNull(CustomPalette.decode("a,b,c"))
    }

    @Test
    fun paleColor_becomesReadable() {
        assertTrue(contrast(readableOn(Color(0xFFFFF59D), Color.White), Color.White) >= 4.5f)
        assertTrue(contrast(readableOn(Color(0xFF1A237E), Color(0xFF171922)), Color(0xFF171922)) >= 4.5f)
    }

    @Test
    fun middleGrayNeedsDarkText() {
        val gray = Color(0xFF888888)
        assertTrue(contrast(readableOn(gray, gray), gray) >= 4.5f)
    }

    @Test
    fun readableColor_staysAsChosen() {
        assertEquals(Color(0xFF2A4DB0), readableOn(Color(0xFF2A4DB0), Color.White))
    }

    @Test
    fun widgetFollowsThemeAndPaletteWithReadableText() {
        val custom = CustomPalette(0xFFFFF59D.toInt(), 0xFF101122.toInt(), 0xFF888888.toInt())
        val light = WidgetColors(diaryColorScheme(false, null))
        val dark = WidgetColors(diaryColorScheme(true, null))
        assertTrue(light.background != dark.background)
        for (night in listOf(false, true)) {
            val standard = WidgetColors(diaryColorScheme(night, null))
            val chosen = WidgetColors(diaryColorScheme(night, custom))
            assertTrue(standard.action != chosen.action)
            for (colors in listOf(standard, chosen)) {
                with(colors) {
                    assertTrue(contrast(text, background) >= 4.5f)
                    assertTrue(contrast(accent, background) >= 4.5f)
                    assertTrue(contrast(recordLabel, recordTile) >= 4.5f)
                    assertTrue(contrast(record, recordTile) >= 4.5f)
                    assertTrue(contrast(lastLabel, lastTile) >= 4.5f)
                    assertTrue(contrast(last, lastTile) >= 4.5f)
                    assertTrue(contrast(onAction, action) >= 4.5f)
                }
            }
        }
    }
}
