package com.example.diarytripeljump.ui.catalog

import com.example.diarytripeljump.presentation.ExerciseResultInput
import com.example.diarytripeljump.presentation.title

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.diarytripeljump.data.Exercise

/*
 * Упражнение определяется не только названием, но и свойствами: нога, шиповки, снаряд.
 * «Бросок ядра назад 5 кг» и «Бросок ядра назад 7,26 кг» — разные упражнения со своими рекордами,
 * поэтому сравнение идёт по ключу варианта, а на экране показывается полное название (см. [styledTitle]).
 */

private val SpikesText = Regex("в шиповках", RegexOption.IGNORE_CASE)
private val LegText = Regex("поочерёдно на обеих ногах|на (левой|правой|одной) ноге|(левая|правая|одна) нога", RegexOption.IGNORE_CASE)
private val WordRegex = Regex("\\S+")
private const val START_MARK = "(старт)"

/**
 * Название с цветовым выделением свойств: шиповки — бирюзовым, снаряд — оранжевым, нога — синим.
 * Свойства могут стоять в любом месте названия, поэтому текст разбирается по словам:
 * всё, чего нет в исходном названии [name] и что не нога и не шиповки, относится к снаряду.
 * Подходит и для целей, сохранённых в старом формате через точку.
 */
fun titleWithColors(full: String, name: String, spikes: Color, inventory: Color, leg: Color): AnnotatedString {
    val clean = full.replace("·", " ").replace(Regex("\\s+"), " ").trim()
    val nameWords = name.lowercase().split(Regex("\\s+")).toMutableList()
    val spikesRanges = SpikesText.findAll(clean).map { it.range }.toList()
    val legRanges = LegText.findAll(clean).map { it.range }.toList()
    fun styleOf(color: Color) = SpanStyle(color = color, fontWeight = FontWeight.Medium)
    return buildAnnotatedString {
        append(clean)
        spikesRanges.forEach { addStyle(styleOf(spikes), it.first, it.last + 1) }
        legRanges.forEach { addStyle(styleOf(leg), it.first, it.last + 1) }
        WordRegex.findAll(clean).forEach { word ->
            val marked = (spikesRanges + legRanges).any { word.range.first in it }
            if (!marked && !nameWords.remove(word.value.lowercase()) && word.value != START_MARK) {
                addStyle(styleOf(inventory), word.range.first, word.range.last + 1)
            }
        }
    }
}

/**
 * Название для экрана — обычным текстом, без цветового выделения свойств: цвет отвлекал и
 * пестрил в списках. [name] оставлен, чтобы выделение при необходимости можно было вернуть ([titleWithColors]).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun styledTitle(full: String, name: String): AnnotatedString =
    remember(full) { AnnotatedString(full.replace("·", " ").replace(Regex("\\s+"), " ").trim()) }

@Composable
fun Exercise.styledTitle(): AnnotatedString = styledTitle(title(), name)

@Composable
fun ExerciseResultInput.styledTitle(): AnnotatedString = styledTitle(title(), exerciseName)
