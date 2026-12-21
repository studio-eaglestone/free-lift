package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentTest {

    @Test
    fun `typical profiles match the planned gym inventory`() {
        val kg = EquipmentProfile.typical(WeightUnit.KG)
        assertEquals(20.0, kg.barWeight, 0.001)
        assertEquals(listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25), kg.plates.map { it.weight })
        assertEquals(listOf(2, 2, 1, 2, 1, 1, 1), kg.plates.map { it.pairsPerSide })
        assertEquals(133.75, kg.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertEquals(287.5, kg.barWeight + 2.0 * kg.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertFalse(kg.customized)

        val lb = EquipmentProfile.typical(WeightUnit.LB)
        assertEquals(45.0, lb.barWeight, 0.001)
        assertEquals(listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5), lb.plates.map { it.weight })
        assertEquals(listOf(2, 1, 2, 2, 1, 1), lb.plates.map { it.pairsPerSide })
        assertEquals(202.5, lb.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
        assertEquals(450.0, lb.barWeight + 2.0 * lb.plates.sumOf { it.weight * it.pairsPerSide }, 0.001)
    }

    @Test
    fun `sanitize keeps bar weight clamps pairs drops invalid weights and merges duplicate sizes`() {
        val raw = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = 12.5,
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

        assertEquals(12.5, clean.barWeight, 0.001)
        assertTrue(clean.plates.any { it.weight == 20.0 && it.pairsPerSide == 10 })
        assertTrue(clean.plates.any { it.weight == 5.0 && it.pairsPerSide == 0 })
        assertTrue(clean.plates.any { it.weight == 2.5 && it.pairsPerSide == 10 })
        assertTrue(clean.plates.none { it.weight == 0.0 })
        assertTrue(clean.customized)
        // Deleted standard sizes are not silently added back.
        assertEquals(listOf(20.0, 5.0, 2.5), clean.plates.map { it.weight })
    }

    @Test
    fun `sanitize keeps an empty plate list and falls back for a non-positive bar`() {
        val raw = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = -5.0,
            plates = emptyList(),
            customized = true,
        )

        val clean = EquipmentProfile.sanitize(raw, WeightUnit.KG)

        assertEquals(EquipmentProfile.typicalBarWeight(WeightUnit.KG), clean.barWeight, 0.001)
        assertTrue(clean.plates.isEmpty())
        assertTrue(clean.customized)
    }

    @Test
    fun `codec round trips bar weight and plates and allows deleting every plate`() {
        val custom = EquipmentProfile.typical(WeightUnit.KG).copy(
            barWeight = 12.5,
            plates = EquipmentProfile.typical(WeightUnit.KG).plates + PlateStock(0.5, 2),
            customized = true,
        )
        val encoded = EquipmentCodec.encode(custom, WeightUnit.KG)
        val decoded = EquipmentCodec.decode(encoded, WeightUnit.KG)

        assertEquals(custom, decoded)
        assertFalse(decoded.plates.any { it.weight == 45.0 })

        val lb = EquipmentCodec.decode(encoded, WeightUnit.LB)
        assertEquals(WeightUnit.LB, lb.unit)
        assertEquals(12.5, lb.barWeight, 0.001)

        val noPlates = EquipmentProfile(
            unit = WeightUnit.KG,
            barWeight = 15.0,
            plates = emptyList(),
            customized = true,
        )
        assertEquals(noPlates, EquipmentCodec.decode(EquipmentCodec.encode(noPlates), WeightUnit.KG))
    }

    @Test
    fun `codec migrates legacy bars and default bar selection to a bar weight`() {
        val legacy = """
            {
              "defaultBarId": "home",
              "customized": true,
              "bars": [
                {"id": "olympic", "name": "", "weight": 20.0},
                {"id": "home", "name": "Home", "weight": 12.5},
                {"id": "bad", "name": "Bad", "weight": 0.0}
              ],
              "plates": [
                {"weight": 20.0, "pairsPerSide": 1},
                {"weight": 5.0, "pairsPerSide": 2}
              ]
            }
        """.trimIndent()

        val decoded = EquipmentCodec.decode(legacy, WeightUnit.KG)

        assertEquals(12.5, decoded.barWeight, 0.001)
        assertEquals(listOf(20.0, 5.0), decoded.plates.map { it.weight })
        assertEquals(listOf(1, 2), decoded.plates.map { it.pairsPerSide })
        assertTrue(decoded.customized)
    }

    @Test
    fun `codec falls back to typical profile on malformed or unusable legacy json`() {
        assertEquals(
            EquipmentProfile.typical(WeightUnit.KG),
            EquipmentCodec.decode("not json", WeightUnit.KG),
        )
        assertEquals(
            EquipmentProfile.typical(WeightUnit.LB),
            EquipmentCodec.decode("{\"bars\":[],\"plates\":[]}", WeightUnit.LB),
        )
        assertEquals(
            EquipmentProfile.typical(WeightUnit.KG),
            EquipmentCodec.decode("{\"bars\":[{\"weight\":-5.0}],\"plates\":[]}", WeightUnit.KG),
        )
    }

    @Test
    fun `milli helpers keep two decimal weights stable`() {
        assertEquals(67_500L, EquipmentProfile.toMilli(67.5))
        assertEquals(1_250L, EquipmentProfile.toMilli(1.25))
        assertEquals(0.1 + 0.2, EquipmentProfile.fromMilli(EquipmentProfile.toMilli(0.1) + EquipmentProfile.toMilli(0.2)), 0.0001)
    }
}
