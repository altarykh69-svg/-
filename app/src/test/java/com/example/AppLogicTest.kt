package com.example

import com.example.data.curriculum.CurriculumCatalog
import com.example.data.curriculum.LanguagesAndTasksData
import com.example.data.model.CefrLevel
import com.example.data.model.ExerciseType
import com.example.data.model.GameKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLogicTest {

    @Test
    fun `all 12 languages have full curriculum covering all 20 exercise types`() {
        assertEquals(12, LanguagesAndTasksData.supportedLanguages.size)
        for (lang in LanguagesAndTasksData.supportedLanguages) {
            val units = CurriculumCatalog.getUnitsForLanguage(lang.code)
            assertEquals("Expected 6 CEFR units for ${lang.code}", 6, units.size)

            val allExerciseTypes = units.flatMap { it.lessons }.flatMap { it.exercises }.map { it.type }.toSet()
            assertEquals(
                "Missing exercise types in ${lang.code}: ${ExerciseType.entries.toSet() - allExerciseTypes}",
                ExerciseType.entries.toSet(),
                allExerciseTypes,
            )

            assertTrue(CurriculumCatalog.getVocabSeeds(lang.code).isNotEmpty())
            assertTrue(CurriculumCatalog.getGrammarLessons(lang.code).isNotEmpty())
            assertTrue(CurriculumCatalog.getListeningTracks(lang.code).isNotEmpty())
            assertTrue(CurriculumCatalog.getStories(lang.code).isNotEmpty())
        }
    }

    @Test
    fun `placement scoring maps accurately across CEFR A1 to C2`() {
        assertEquals(CefrLevel.A1, CurriculumCatalog.calculatePlacementLevel(0, 7))
        assertEquals(CefrLevel.A2, CurriculumCatalog.calculatePlacementLevel(2, 7))
        assertEquals(CefrLevel.B1, CurriculumCatalog.calculatePlacementLevel(4, 7))
        assertEquals(CefrLevel.B2, CurriculumCatalog.calculatePlacementLevel(5, 7))
        assertEquals(CefrLevel.C1, CurriculumCatalog.calculatePlacementLevel(6, 7))
        assertEquals(CefrLevel.C2, CurriculumCatalog.calculatePlacementLevel(7, 7))
    }

    @Test
    fun `pronunciation evaluation scores exact vs partial match deterministically`() {
        val exact = CurriculumCatalog.evaluatePronunciation(
            expected = "I drink coffee every morning",
            spoken = "I drink coffee every morning",
            recognizerConfidence = 0.95f,
        )
        assertTrue(exact.scorePercent >= 95)
        assertTrue(exact.matchedFlags.all { it })

        val partial = CurriculumCatalog.evaluatePronunciation(
            expected = "I drink coffee every morning",
            spoken = "I drink tea",
            recognizerConfidence = 0.8f,
        )
        assertTrue(partial.scorePercent < exact.scorePercent)
        assertFalse(partial.matchedFlags.all { it })
    }

    @Test
    fun `all 10 mini-games are defined and award positive free XP`() {
        assertEquals(10, GameKind.entries.size)
        assertTrue(GameKind.entries.all { it.xpReward > 0 && it.titleAr.isNotBlank() })
    }
}
