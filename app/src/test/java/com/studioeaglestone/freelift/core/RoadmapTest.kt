package com.studioeaglestone.freelift.core

import com.studioeaglestone.freelift.data.TrainingPreset
import com.studioeaglestone.freelift.data.trainingPreset
import com.studioeaglestone.freelift.data.withPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadmapTest {

    @Test
    fun `stages are ordered by progression frequency`() {
        assertEquals(1, RoadmapStage.BEGINNER.rank)
        assertEquals(2, RoadmapStage.INTERMEDIATE.rank)
        assertEquals(3, RoadmapStage.ADVANCED.rank)
        assertEquals(RoadmapStage.INTERMEDIATE, RoadmapStage.BEGINNER.next())
        assertEquals(RoadmapStage.ADVANCED, RoadmapStage.INTERMEDIATE.next())
        assertNull(RoadmapStage.ADVANCED.next())
    }

    @Test
    fun `highest stage never goes down`() {
        assertEquals(
            RoadmapStage.INTERMEDIATE,
            RoadmapStage.highest(RoadmapStage.INTERMEDIATE, RoadmapStage.BEGINNER),
        )
        assertEquals(
            RoadmapStage.ADVANCED,
            RoadmapStage.highest(RoadmapStage.INTERMEDIATE, RoadmapStage.ADVANCED),
        )
        assertEquals(
            RoadmapStage.BEGINNER,
            RoadmapStage.highest(RoadmapStage.BEGINNER, RoadmapStage.BEGINNER),
        )
    }

    @Test
    fun `stage code decoding falls back to beginner`() {
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode("BEGINNER"))
        assertEquals(RoadmapStage.INTERMEDIATE, RoadmapStage.fromCode("intermediate"))
        assertEquals(RoadmapStage.ADVANCED, RoadmapStage.fromCode("ADVANCED"))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode(null))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode(""))
        assertEquals(RoadmapStage.BEGINNER, RoadmapStage.fromCode("UNKNOWN"))
    }

    @Test
    fun `new data starts on the beginner stage`() {
        val data = AppData()
        assertEquals(RoadmapStage.BEGINNER, data.roadmapStage)
        assertEquals(RoadmapStage.BEGINNER, data.highestStage)
    }

    @Test
    fun `training style is not the roadmap stage`() {
        val data = AppData(roadmapStage = RoadmapStage.INTERMEDIATE)
        val style = com.studioeaglestone.freelift.data.UserSettings()
            .withPreset(TrainingPreset.WAVE_5X5)
        assertEquals(TrainingPreset.WAVE_5X5, style.trainingPreset())
        assertEquals(RoadmapStage.INTERMEDIATE, data.copy().roadmapStage)
    }

    @Test
    fun `only the base program belongs to the roadmap`() {
        assertTrue(isRoadmapProgram(DEFAULT_PROGRAM_ID))
        assertFalse(isRoadmapProgram("base-5x5-plus"))
        assertFalse(isRoadmapProgram("custom-123"))
    }
}
