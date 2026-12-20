package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentTest {

    @Test
    fun `typical profiles match the planned gym inventory`() {
        val kg = EquipmentProfile.typical(WeightUnit.KG)
        assertEquals(EquipmentProfile.OLYMPIC_BAR_ID, kg.defaultBarId)
        assertEquals(20.0, kg.defaultBar.weight, 0.001)
        assertEquals(listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25), kg.plates.map { it.weight })
        assertEquals(listOf(2, 2, 1, 2, 1, 1, 1), kg.plates.map { it.pairsPerSide })
        assertEquals(133.75, kg.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertEquals(287.5, kg.defaultBar.weight + 2.0 * kg.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertFalse(kg.customized)

        val lb = EquipmentProfile.typical(WeightUnit.LB)
        assertEquals(45.0, lb.defaultBar.weight, 0.001)
        assertEquals(listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5), lb.plates.map { it.weight })
        assertEquals(listOf(2, 1, 2, 2, 1, 1), lb.plates.map { it.pairsPerSide })
        assertEquals(202.5, lb.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertEquals(450.0, lb.defaultBar.weight + 2.0 * lb.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
    }

    @Test
    fun `sanitize clamps pairs drops invalid weights and merges duplicate sizes`() {
        val raw = EquipmentProfile(
            unit = WeightUnit.KG,
            defaultBarId = "missing",
            bars = listOf(
                BarOption("a", "Home", 20.0),
                BarOption("b", "Bad", 0.0),
                BarOption("a", "Duplicate", 25.0),
            ),
            plates = listOf(
                PlateStock(20.0, 99),
                PlateStock(20.0, 1),
                PlateStock(5.0, -3),
                PlateStock(0.0, 4),
                PlateStock(2.5, 11),
            ),
            customized = true,
        )

        val clean = EquipmentProfile.sanitize(raw, WeightUnit.KG)

        assertEquals("a", clean.defaultBarId)
        assertEquals(listOf("a"), clean.bars.map { it.id })
        assertEquals(20.0, clean.bars.first().weight, 0.001)
        assertTrue(clean.plates.any { it.weight == 20.0 && it.pairsPerSide == 10 })
        assertTrue(clean.plates.any { it.weight == 5.0 && it.pairsPerSide == 0 })
        assertTrue(clean.plates.any { it.weight == 2.5 && it.pairsPerSide == 10 })
        assertTrue(clean.plates.none { it.weight == 0.0 })
        assertTrue(clean.customized)
        // Standard sizes stay available in the editor.
        assertEquals(EquipmentProfile.standardPlateWeights(WeightUnit.KG), clean.plates.map { it.weight })
    }

    @Test
    fun `sanitize falls back to one standard bar and typical plates when empty`() {
        val raw = EquipmentProfile(
            unit = WeightUnit.KG,
            defaultBarId = "",
            bars = emptyList(),
            plates = emptyList(),
        )

        val clean = EquipmentProfile.sanitize(raw, WeightUnit.KG)

        assertEquals(EquipmentProfile.standardBars(WeightUnit.KG), clean.bars)
        assertEquals(EquipmentProfile.typical(WeightUnit.KG).plates, clean.plates)
        assertEquals(EquipmentProfile.OLYMPIC_BAR_ID, clean.defaultBarId)
    }

    @Test
    fun `codec round trips custom equipment and unit profiles stay separate`() {
        val custom = EquipmentProfile.typical(WeightUnit.KG).copy(
            defaultBarId = "custom-bar-1",
            bars = EquipmentProfile.standardBars(WeightUnit.KG) + BarOption("custom-bar-1", "Home", 12.5),
            plates = EquipmentProfile.typical(WeightUnit.KG).plates + PlateStock(0.5, 2),
            customized = true,
        )
        val encoded = EquipmentCodec.encode(custom, WeightUnit.KG)
        val decoded = EquipmentCodec.decode(encoded, WeightUnit.KG)

        assertEquals(custom, decoded)
        assertFalse(decoded.plates.any { it.weight == 45.0 })

        val lb = EquipmentCodec.decode(encoded.replace("12.5", "45.0"), WeightUnit.LB)
        assertEquals(WeightUnit.LB, lb.unit)
        assertTrue(lb.bars.any { it.weight == 45.0 })
    }

    @Test
    fun `codec falls back to typical profile on malformed json`() {
        assertEquals(
            EquipmentProfile.typical(WeightUnit.KG),
            EquipmentCodec.decode("not json", WeightUnit.KG),
        )
        assertEquals(
            EquipmentProfile.typical(WeightUnit.LB),
            EquipmentCodec.decode("{\"bars\":[],\"plates\":[]}", WeightUnit.LB),
        )
    }

    @Test
    fun `milli helpers keep two decimal weights stable`() {
        assertEquals(67_500L, EquipmentProfile.toMilli(67.5))
        assertEquals(1_250L, EquipmentProfile.toMilli(1.25))
        assertEquals(0.1 + 0.2, EquipmentProfile.fromMilli(EquipmentProfile.toMilli(0.1) + EquipmentProfile.toMilli(0.2)), 0.0001)
    }
}
