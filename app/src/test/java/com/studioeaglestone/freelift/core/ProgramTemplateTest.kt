package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramTemplateTest {

    private fun parse(text: String, locale: String = "en"): TemplateParseResult =
        ProgramTemplateParser.parse("test", text.trimIndent(), locale, TestExercises.catalog)

    @Test
    fun `every language folder has complete templates that parse and match english`() {
        for (locale in TestLanguagePacks.locales) {
            val templates = TestLanguagePacks.templates.getValue(locale)
            assertEquals("$locale template ids", BUILT_IN_TEMPLATE_IDS, templates.keys)
            for (id in BUILT_IN_TEMPLATE_IDS) {
                val program = TestTemplates.load(id, locale)
                assertTrue("$locale/$id name is blank", program.name.isNotBlank())
                assertTrue("$locale/$id description is blank", program.description.isNotBlank())
                assertTrue("$locale/$id has no days", program.days.isNotEmpty())
                assertTrue(
                    "$locale/$id has an empty day",
                    program.days.all { day -> day.title.isNotBlank() && day.exercises.isNotEmpty() },
                )
            }
        }
    }

    @Test
    fun `built in template files use one language and no korean outside korean`() {
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        val localeTags = Regex("\\[[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})?]")
        for (locale in TestLanguagePacks.locales) {
            for ((id, text) in TestLanguagePacks.templates.getValue(locale)) {
                assertFalse("$locale/$id has locale tags", localeTags.containsMatchIn(text))
                if (LocaleTags.language(locale) != "ko") {
                    assertFalse("$locale/$id has Korean text", hangul.containsMatchIn(text))
                }
            }
        }
    }

    @Test
    fun `localized templates use their own language text`() {
        val en = TestTemplates.load("base-5x5", "en")
        val ko = TestTemplates.load("base-5x5", "ko")
        val vi = TestTemplates.load("base-5x5", "vi")
        assertEquals("Base 5×5", en.name)
        assertEquals("기본 5×5", ko.name)
        assertEquals("5×5 cơ bản", vi.name)
        assertEquals(listOf("Workout A", "Workout B"), en.days.map { it.title })
        assertEquals(listOf("운동 A", "운동 B"), ko.days.map { it.title })
        assertEquals(listOf("Buổi A", "Buổi B"), vi.days.map { it.title })
        for (program in listOf(en, ko, vi)) {
            assertEquals(listOf("squat", "bench", "row"), program.days[0].exercises.map { it.id })
            assertEquals(listOf("squat", "ohp", "deadlift"), program.days[1].exercises.map { it.id })
            assertEquals("exercise.squat", program.days[0].exercises[0].nameKey)
        }
    }

    @Test
    fun `base template matches the original program`() {
        val program = TestTemplates.load(locale = "en")
        assertEquals("Base 5×5", program.name)
        assertEquals(listOf("Workout A", "Workout B"), program.days.map { it.title })
        assertEquals(listOf("squat", "bench", "row"), program.days[0].exercises.map { it.id })
        assertEquals(listOf("squat", "ohp", "deadlift"), program.days[1].exercises.map { it.id })

        val squat = program.days[0].exercises[0]
        assertEquals(5, squat.sets)
        assertEquals(5, squat.reps)
        assertEquals(20.0, squat.defaultWeightKg, 0.001)
        assertEquals("exercise.squat", squat.nameKey)

        val deadlift = program.days[1].exercises[2]
        assertEquals(1, deadlift.sets)
        assertEquals(5, deadlift.reps)
        assertEquals(40.0, deadlift.defaultWeightKg, 0.001)
    }

    @Test
    fun `localized headers and descriptions pick the requested language`() {
        val text = """
            name: 나만의 운동 | My Workout | Chương trình của tôi
            description: 한국어 설명 | English description | Mô tả tiếng Việt
            ## 운동 A | Workout A | Buổi A
            Squat / 5x5 / 20kg
        """
        val ko = parse(text, "ko").program!!
        val en = parse(text, "en").program!!
        val vi = parse(text, "vi").program!!

        assertEquals("나만의 운동", ko.name)
        assertEquals("한국어 설명", ko.description)
        assertEquals("운동 A", ko.days.first().title)
        assertEquals("exercise.squat", ko.days.first().exercises.first().nameKey)
        assertEquals("squat", ko.days.first().exercises.first().id)

        assertEquals("My Workout", en.name)
        assertEquals("English description", en.description)
        assertEquals("Workout A", en.days.first().title)

        assertEquals("Chương trình của tôi", vi.name)
        assertEquals("Mô tả tiếng Việt", vi.description)
        assertEquals("Buổi A", vi.days.first().title)

        val fallback = parse("name: 나만의 운동 | My Workout\n## 운동 A | Workout A\nSquat / 5x5 / 20kg", "vi").program!!
        assertEquals("My Workout", fallback.name)
        assertEquals("Workout A", fallback.days.first().title)
    }

    @Test
    fun `locale tagged text picks matching base language and english fallback`() {
        val text = """
            name: [ko] 나만의 운동 | [en] My Workout | [vi] Chương trình của tôi | [ja] 私のプログラム
            description: [ko] 한국어 설명 | [en] English description | [vi] Mô tả tiếng Việt | [ja] 説明
            ## [ko] 운동 A | [en] Workout A | [vi] Buổi A | [ja] ワークアウト A
            Squat / 5x5 / 20kg
            [ko] 월 싯 | [en] Wall Sit | [vi] Wall Sit | [ja] ウォールシット / 3x30s / 60s
        """
        val ja = parse(text, "ja").program!!
        assertEquals("私のプログラム", ja.name)
        assertEquals("説明", ja.description)
        assertEquals("ワークアウト A", ja.days.first().title)
        assertEquals("월 싯", parse(text, "ko-KR").program!!.days.first().exercises[1].name)
        assertEquals("Chương trình của tôi", parse(text, "vi-VN").program!!.name)
        assertEquals("Buổi A", parse(text, "vi-VN").program!!.days.first().title)
        assertEquals("My Workout", parse(text, "th-TH").program!!.name)
        assertEquals("Workout A", parse(text, "th-TH").program!!.days.first().title)
        assertEquals("custom-wall-sit", ja.days.first().exercises[1].id)
        assertEquals("ウォールシット", ja.days.first().exercises[1].name)

        val noEnglish = parse(
            "name: [ja] 日本語 | [fr] Français\n## [ja] 日 | [fr] Jour\nSquat / 5x5 / 20kg",
            "de",
        ).program!!
        assertEquals("日本語", noEnglish.name)
        assertEquals("日", noEnglish.days.first().title)
    }

    @Test
    fun `tagged custom exercises keep stable unicode ids across languages`() {
        val text = """
            name: Bilingual
            ## Day
            [ko] 월 싯 | [en] Wall Sit / 3x30 / 0kg
            [ja] スクワット / 5x5 / 20kg
            [ar] ضغط الصدر / 5x5 / 20kg
            [ar] ضغط الكتف / 5x5 / 20kg
        """
        val ko = parse(text, "ko").program!!.days.first().exercises
        val en = parse(text, "en").program!!.days.first().exercises
        val ja = parse(text, "ja").program!!.days.first().exercises
        assertEquals("custom-wall-sit", ko[0].id)
        assertEquals("custom-wall-sit", en[0].id)
        assertEquals("월 싯", ko[0].name)
        assertEquals("Wall Sit", en[0].name)
        assertEquals("Wall Sit", ja[0].name)
        assertEquals("custom-スクワット", ko[1].id)
        assertEquals("custom-スクワット", en[1].id)
        assertEquals("custom-スクワット", ja[1].id)
        assertEquals("スクワット", ja[1].name)
        assertEquals("custom-ضغط-الصدر", en[2].id)
        assertEquals("custom-ضغط-الكتف", en[3].id)
        assertFalse(en[2].id == en[3].id)
    }

    @Test
    fun `built in exercises resolve by id and by every language name`() {
        val expected = mapOf(
            "squat" to listOf("squat", "SQUAT", "Squat", "스쿼트", "Gánh đùi"),
            "bench" to listOf("bench", "Bench Press", "벤치프레스", "Đẩy ngực"),
            "row" to listOf("row", "Bent Over Row", "바벨 로우", "Kéo tạ đòn"),
            "ohp" to listOf("ohp", "OHP", "오버헤드 프레스", "Đẩy vai"),
            "deadlift" to listOf("deadlift", "Deadlift", "데드리프트", "Kéo tạ đất"),
        )
        for ((id, names) in expected) {
            for (name in names) {
                val result = parse("name: Names\n## Day 1\n$name / 5x5 / 20kg", "en")
                assertTrue("$name errors: ${result.errors}", result.isValid)
                val exercise = result.program!!.days.first().exercises.first()
                assertEquals(name, id, exercise.id)
                assertEquals(name, "exercise.$id", exercise.nameKey)
            }
        }

        val duplicate = parse("name: Dup\n## Day 1\nsquat / 5x5 / 20kg\n스쿼트 / 5x5 / 20kg", "en")
        assertFalse(duplicate.isValid)
        assertTrue(duplicate.errors.any { it.messageKey == "template.error.duplicate_exercise" })
    }

    @Test
    fun `sets weight increment and rest are parsed`() {
        val result = parse(
            """
            name: Detail
            ## Day 1
            Squat / 5x5 / 22.5kg / +2.5kg / 180s
            Bench Press / 5x5 / 45lb / +5lb / 3m
            Wall Sit / 3x30 / 0kg / +0kg / 60s
            """,
        )
        assertTrue(result.isValid)
        val exercises = result.program!!.days.first().exercises

        val squat = exercises[0]
        assertEquals(22.5, squat.defaultWeightKg, 0.001)
        assertEquals(2.5, squat.incrementKg!!, 0.001)
        assertEquals(180, squat.restSeconds)

        val bench = exercises[1]
        assertEquals(WeightMath.toKg(45.0, WeightUnit.LB), bench.defaultWeightKg, 0.001)
        assertEquals(WeightMath.toKg(5.0, WeightUnit.LB), bench.incrementKg!!, 0.001)
        assertEquals(180, bench.restSeconds)

        val plank = exercises[2]
        assertEquals(0.0, plank.defaultWeightKg, 0.001)
        assertEquals(0.0, plank.incrementKg!!, 0.001)
        assertEquals(60, plank.restSeconds)
        assertEquals("custom-wall-sit", plank.id)
        assertNull(plank.nameKey)
        assertEquals("Wall Sit", plank.name)
    }

    @Test
    fun `bodyweight and timed exercises parse their own types`() {
        val result = parse(
            """
            name: Types
            ## Day 1
            Hanging Knee Raise / 3x8 / bw / 90s
            Wall Sit / 3x30s / 60s
            Squat / 3x5 / 20kg
            """,
        )
        assertTrue(result.isValid)
        val exercises = result.program!!.days.first().exercises

        val pullUp = exercises[0]
        assertEquals(ExerciseType.REPS, pullUp.type)
        assertEquals(3, pullUp.sets)
        assertEquals(8, pullUp.reps)
        assertEquals(0.0, pullUp.defaultWeightKg, 0.001)
        assertEquals(0.0, pullUp.incrementKg!!, 0.001)
        assertEquals(90, pullUp.restSeconds)

        val plank = exercises[1]
        assertEquals(ExerciseType.TIME, plank.type)
        assertEquals(3, plank.sets)
        assertEquals(30, plank.reps)
        assertEquals(60, plank.restSeconds)

        assertEquals(ExerciseType.WEIGHT_REPS, exercises[2].type)
    }

    @Test
    fun `custom exercise id and name stay stable across language switches`() {
        val text = "name: Bilingual\n## 운동 | Day\n월 싯 | Wall Sit / 3x30 / 0kg"
        val ko = parse(text, "ko").program!!.days.first().exercises.first()
        val en = parse(text, "en").program!!.days.first().exercises.first()

        assertEquals("custom-wall-sit", ko.id)
        assertEquals("custom-wall-sit", en.id)
        assertEquals("월 싯", ko.name)
        assertEquals("Wall Sit", en.name)
    }

    @Test
    fun `unknown exercise gets a custom id`() {
        val exercise = parse(
            """
            name: Custom
            ## Day 1
            Landmine Press / 3x8 / 15kg
            """,
        ).program!!.days.first().exercises.first()

        assertEquals("custom-landmine-press", exercise.id)
        assertNull(exercise.nameKey)
        assertEquals("Landmine Press", exercise.name)
    }

    @Test
    fun `schedule metadata sets weekdays or interval`() {
        val weekdays = parse(
            """
            name: Split
            schedule: mon,tue,thu,fri
            ## Day 1
            Squat / 5x5 / 20kg
            """,
        ).program!!.schedule!!
        assertEquals(ScheduleMode.WEEKDAYS, weekdays.mode)
        assertEquals(setOf(1, 2, 4, 5), weekdays.normalizedWeekdays)

        val interval = parse(
            """
            name: Alternating
            schedule: interval 2
            ## Day 1
            Squat / 5x5 / 20kg
            """,
        ).program!!.schedule!!
        assertEquals(ScheduleMode.INTERVAL, interval.mode)
        assertEquals(2, interval.normalizedIntervalDays)

        val bad = parse("name: Bad\nschedule: someday\n## Day\nSquat / 5x5 / 20kg")
        assertFalse(bad.isValid)
        assertTrue(bad.errors.any { it.messageKey == "template.error.schedule" && it.line == 2 })
    }

    @Test
    fun `load percent sets the working weight for that day`() {
        val result = parse("name: Light\n## Day\nSquat / 4x5 / 60kg / +2.5kg / 180s / 72.5%", "en")
        assertTrue(result.isValid)
        val squat = result.program!!.days.first().exercises.first()
        assertEquals(72.5, squat.loadPercent, 0.001)
        assertEquals(42.5, loadAdjustedWeightKg(60.0, squat, WeightUnit.KG), 0.001)
    }

    @Test
    fun `madcow template gives heavy light and medium days`() {
        for (locale in TestLanguagePacks.locales) {
            val program = TestTemplates.load("madcow-5x5", locale)
            assertEquals(3, program.days.size)
            assertEquals(setOf(1, 3, 5), program.schedule?.normalizedWeekdays)
            assertEquals(listOf("squat", "bench", "row"), program.days[0].exercises.map { it.id })
            assertEquals(listOf("squat", "ohp", "deadlift"), program.days[1].exercises.map { it.id })
            assertEquals(listOf("squat", "bench", "row"), program.days[2].exercises.map { it.id })
            assertEquals(100.0, program.days[0].exercises[0].loadPercent, 0.001)
            assertEquals(72.5, program.days[1].exercises[0].loadPercent, 0.001)
            assertEquals(4, program.days[1].exercises[0].sets)
        }
    }

    @Test
    fun `popular split templates declare their default schedule`() {
        val ppl = TestTemplates.load("push-pull-legs", "en")
        assertEquals(3, ppl.days.size)
        assertEquals(setOf(1, 3, 5), ppl.schedule?.normalizedWeekdays)
        val plank = ppl.days.last().exercises.last()
        assertEquals("plank", plank.id)
        assertEquals(ExerciseType.TIME, plank.type)
        assertEquals(30, plank.reps)

        val upperLower = TestTemplates.load("upper-lower-4-day", "en")
        assertEquals(4, upperLower.days.size)
        assertEquals(setOf(1, 2, 4, 5), upperLower.schedule?.normalizedWeekdays)
        assertEquals(3, TestTemplates.load().schedule?.normalizedWeekdays?.size)
    }

    @Test
    fun `built in templates keep exercise ids aligned to english`() {
        val english = TestTemplates.load("base-5x5-plus", "en")
        val vietnamese = TestTemplates.load("base-5x5-plus", "vi")
        val korean = TestTemplates.load("base-5x5-plus", "ko")
        val englishIds = english.days.map { day -> day.exercises.map { it.id } }
        assertEquals(englishIds, vietnamese.days.map { day -> day.exercises.map { it.id } })
        assertEquals(englishIds, korean.days.map { day -> day.exercises.map { it.id } })
        val sitUp = vietnamese.days[0].exercises.last()
        assertEquals("sit-up", sitUp.id)
        assertEquals("exercise.sit-up", sitUp.nameKey)
        val plank = vietnamese.days[1].exercises.last()
        assertEquals("plank", plank.id)
        assertEquals("exercise.plank", plank.nameKey)
        val koreanSitUp = korean.days[0].exercises.last()
        assertEquals("sit-up", koreanSitUp.id)
        assertEquals("exercise.sit-up", koreanSitUp.nameKey)
    }

    @Test
    fun `built in parse rejects structure drift and missing canonical`() {
        val canonicalText = TestTemplates.text("base-5x5", "en")
        val canonical = ProgramTemplateParser.parse(
            "base-5x5",
            canonicalText,
            "en",
            TestExercises.catalog,
        ).program!!
        val viText = TestTemplates.text("base-5x5", "vi")
        assertTrue(
            ProgramTemplateParser.parseBuiltIn("base-5x5", viText, "vi", TestExercises.catalog, canonical).isValid,
        )

        val drift = listOf(
            viText.replace("squat / 5x5 / 20kg", "squat / 5x5 / 25kg"),
            viText.replace("squat / 5x5 / 20kg", "squat / 3x5 / 20kg"),
            viText.replace("schedule: mon,wed,fri", "schedule: mon,tue"),
            viText.substringBefore("## Buổi B").trimEnd(),
            canonicalText.replaceFirst("squat / 5x5 / 20kg", "deadlift / 5x5 / 20kg"),
            canonicalText.replaceFirst("squat / 5x5 / 20kg", "Wall Sit / 5x5 / 20kg"),
            canonicalText.replace("\r\n", "\n").replace("row / 5x5 / 30kg\n", ""),
        )
        for (text in drift) {
            val result = ProgramTemplateParser.parseBuiltIn(
                "base-5x5",
                text,
                "vi",
                TestExercises.catalog,
                canonical,
            )
            assertFalse("accepted drift: $text", result.isValid)
            assertEquals("template.error.structure", result.errors.single().messageKey)
        }
        assertFalse(
            ProgramTemplateParser.parseBuiltIn(
                "base-5x5",
                viText,
                "vi",
                TestExercises.catalog,
                canonical = null,
            ).isValid,
        )
    }

    @Test
    fun `normalized day index keeps the next day when switching programs`() {
        val program = TestTemplates.load()

        assertEquals(1, program.normalizedDayIndex(1))
        assertEquals(0, program.normalizedDayIndex(2))
        assertEquals(1, program.normalizedDayIndex(3))
        assertEquals(1, program.normalizedDayIndex(-1))
    }

    @Test
    fun `comments and week markers are ignored`() {
        val result = parse(
            """
            // comment
            # Week 1
            name: Comments
            ## Day 1
            // another comment
            Squat / 5x5 / 20kg
            """,
        )
        assertTrue(result.isValid)
        assertEquals(1, result.program!!.days.first().exercises.size)
    }

    @Test
    fun `duplicate exercise on the same day reports the line`() {
        val result = parse(
            """
            name: Dup
            ## Day 1
            Squat / 5x5 / 20kg
            Squat / 3x5 / 20kg
            """,
        )
        assertFalse(result.isValid)
        assertNull(result.program)
        val error = result.errors.single()
        assertEquals(4, error.line)
        assertEquals("template.error.duplicate_exercise", error.messageKey)
    }

    @Test
    fun `empty day reports an error`() {
        val result = parse(
            """
            name: Empty
            ## Day 1
            ## Day 2
            Squat / 5x5 / 20kg
            """,
        )
        assertFalse(result.isValid)
        assertEquals("template.error.empty_day", result.errors.first().messageKey)
        assertEquals(2, result.errors.first().line)
    }

    @Test
    fun `missing name and missing days are reported`() {
        val noName = parse("## Day 1\nSquat / 5x5 / 20kg")
        assertFalse(noName.isValid)
        assertTrue(noName.errors.any { it.messageKey == "template.error.missing_name" })

        val noDays = parse("name: Only Name")
        assertFalse(noDays.isValid)
        assertTrue(noDays.errors.any { it.messageKey == "template.error.no_days" })
    }

    @Test
    fun `invalid exercise lines report specific errors`() {
        val badFormat = parse("name: Bad\n## Day\nSquat only")
        assertTrue(badFormat.errors.any { it.messageKey == "template.error.exercise_format" && it.line == 3 })

        val badSets = parse("name: Bad\n## Day\nSquat / five / 20kg")
        assertTrue(badSets.errors.any { it.messageKey == "template.error.sets_reps" })

        val badWeight = parse("name: Bad\n## Day\nSquat / 5x5 / heavy")
        assertTrue(badWeight.errors.any { it.messageKey == "template.error.weight" })

        val badIncrement = parse("name: Bad\n## Day\nSquat / 5x5 / 20kg / 2.5kg")
        assertTrue(badIncrement.errors.any { it.messageKey == "template.error.increment" })

        val badRest = parse("name: Bad\n## Day\nSquat / 5x5 / 20kg / +2.5kg / soon")
        assertTrue(badRest.errors.any { it.messageKey == "template.error.rest" })

        val unknown = parse("name: Bad\nsomething")
        assertTrue(unknown.errors.any { it.messageKey == "template.error.unknown_line" })

        val badLoad = parse("name: Bad\n## Day\nSquat / 5x5 / 20kg / +2.5kg / 180s / heavy")
        assertTrue(badLoad.errors.any { it.messageKey == "template.error.load_percent" })

        val tooMany = parse("name: Bad\n## Day\nSquat / 5x5 / 20kg / +2.5kg / 180s / 70% / extra")
        assertTrue(tooMany.errors.any { it.messageKey == "template.error.too_many_fields" })
    }

    @Test
    fun `all template error keys exist in all language packs`() {
        val keys = listOf(
            "template.error_line",
            "template.error.day_title",
            "template.error.unknown_line",
            "template.error.missing_name",
            "template.error.duplicate_exercise",
            "template.error.no_days",
            "template.error.empty_day",
            "template.error.exercise_format",
            "template.error.too_many_fields",
            "template.error.sets_reps",
            "template.error.weight",
            "template.error.increment",
            "template.error.rest",
            "template.error.load_percent",
            "template.error.schedule",
            "template.error.structure",
        )
        for (locale in TestLanguagePacks.locales) {
            val strings = TestLanguagePacks.packs.getValue(locale).strings
            for (key in keys) {
                assertNotNull("$locale missing $key", strings[key])
            }
        }
    }
}
