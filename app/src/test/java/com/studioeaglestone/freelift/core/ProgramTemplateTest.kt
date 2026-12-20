package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProgramTemplateTest {

    private fun templateDir(): File =
        File(System.getProperty("workoutTemplateDir") ?: "workout-template")

    private fun parse(text: String, locale: String = "en"): TemplateParseResult =
        ProgramTemplateParser.parse("test", text.trimIndent(), locale, TestExercises.catalog)

    @Test
    fun `every built in template file parses in all languages`() {
        val files = templateDir().listFiles { file -> file.extension == "txt" }.orEmpty()
        assertTrue(files.size >= 3)
        val ids = files.map { it.name.removeSuffix(".txt") }
        assertTrue(ids.containsAll(listOf("base-5x5", "beginner-linear-5x5", "base-5x5-plus")))

        val locales = (TestLanguagePacks.locales + listOf("ja", "pt-BR")).distinct()
        for (file in files) {
            for (locale in locales) {
                val id = file.name.removeSuffix(".txt")
                val result = ProgramTemplateParser.parse(id, file.readText(Charsets.UTF_8), locale, TestExercises.catalog)
                assertTrue("$id ($locale): ${result.errors}", result.isValid)
                val program = result.program!!
                assertTrue(program.name.isNotBlank())
                assertTrue(program.description.isNotBlank())
                assertTrue(program.days.isNotEmpty())
                assertTrue(program.days.all { day -> day.title.isNotBlank() && day.exercises.isNotEmpty() })
            }
        }
    }

    @Test
    fun `built in templates have no korean text outside korean`() {
        val files = templateDir().listFiles { file -> file.extension == "txt" }.orEmpty()
        val hangul = Regex("[\\uAC00-\\uD7A3]")
        val locales = (TestLanguagePacks.nonKoreanLocales + listOf("ja", "fr")).distinct()
        for (locale in locales) {
            for (file in files) {
                val id = file.name.removeSuffix(".txt")
                val program = ProgramTemplateParser.parse(id, file.readText(Charsets.UTF_8), locale, TestExercises.catalog).program!!
                assertFalse("$id ($locale) name has Korean", hangul.containsMatchIn(program.name))
                assertFalse("$id ($locale) description has Korean", hangul.containsMatchIn(program.description))
                for (day in program.days) {
                    assertFalse("$id ($locale) day has Korean", hangul.containsMatchIn(day.title))
                }
            }
        }
    }

    @Test
    fun `base template matches the original program`() {
        val program = TestTemplates.load()
        assertEquals("기본 5×5", program.name)
        assertEquals(listOf("운동 A", "운동 B"), program.days.map { it.title })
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
            [ko] 플랭크 | [en] Plank | [vi] Plank | [ja] プランク / 3x30s / 60s
        """
        val ja = parse(text, "ja").program!!
        assertEquals("私のプログラム", ja.name)
        assertEquals("説明", ja.description)
        assertEquals("ワークアウト A", ja.days.first().title)
        assertEquals("플랭크", parse(text, "ko-KR").program!!.days.first().exercises[1].name)
        assertEquals("Chương trình của tôi", parse(text, "vi-VN").program!!.name)
        assertEquals("Buổi A", parse(text, "vi-VN").program!!.days.first().title)
        assertEquals("My Workout", parse(text, "th-TH").program!!.name)
        assertEquals("Workout A", parse(text, "th-TH").program!!.days.first().title)
        assertEquals("custom-plank", ja.days.first().exercises[1].id)
        assertEquals("プランク", ja.days.first().exercises[1].name)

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
            [ko] 플랭크 | [en] Plank / 3x30 / 0kg
            [ja] スクワット / 5x5 / 20kg
            [ar] ضغط الصدر / 5x5 / 20kg
            [ar] ضغط الكتف / 5x5 / 20kg
        """
        val ko = parse(text, "ko").program!!.days.first().exercises
        val en = parse(text, "en").program!!.days.first().exercises
        val ja = parse(text, "ja").program!!.days.first().exercises
        assertEquals("custom-plank", ko[0].id)
        assertEquals("custom-plank", en[0].id)
        assertEquals("플랭크", ko[0].name)
        assertEquals("Plank", en[0].name)
        assertEquals("Plank", ja[0].name)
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
            Plank / 3x30 / 0kg / +0kg / 60s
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
        assertEquals("custom-plank", plank.id)
        assertNull(plank.nameKey)
        assertEquals("Plank", plank.name)
    }

    @Test
    fun `bodyweight and timed exercises parse their own types`() {
        val result = parse(
            """
            name: Types
            ## Day 1
            Pull-Up / 3x8 / bw / 90s
            Plank / 3x30s / 60s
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
        val text = "name: Bilingual\n## 운동 | Day\n플랭크 | Plank / 3x30 / 0kg"
        val ko = parse(text, "ko").program!!.days.first().exercises.first()
        val en = parse(text, "en").program!!.days.first().exercises.first()

        assertEquals("custom-plank", ko.id)
        assertEquals("custom-plank", en.id)
        assertEquals("플랭크", ko.name)
        assertEquals("Plank", en.name)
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
    fun `popular split templates declare their default schedule`() {
        val ppl = ProgramTemplateParser.parse(
            "push-pull-legs",
            File(templateDir(), "push-pull-legs.txt").readText(Charsets.UTF_8),
            "en",
            TestExercises.catalog,
        ).program!!
        assertEquals(3, ppl.days.size)
        assertEquals(setOf(1, 3, 5), ppl.schedule?.normalizedWeekdays)
        val plank = ppl.days.last().exercises.last()
        assertEquals("custom-plank", plank.id)
        assertEquals(ExerciseType.TIME, plank.type)
        assertEquals(30, plank.reps)

        val upperLower = ProgramTemplateParser.parse(
            "upper-lower-4-day",
            File(templateDir(), "upper-lower-4-day.txt").readText(Charsets.UTF_8),
            "en",
            TestExercises.catalog,
        ).program!!
        assertEquals(4, upperLower.days.size)
        assertEquals(setOf(1, 2, 4, 5), upperLower.schedule?.normalizedWeekdays)
        assertEquals(3, TestTemplates.load().schedule?.normalizedWeekdays?.size)
    }

    @Test
    fun `language pack template text overlays built in names descriptions and day titles`() {
        val text = """
            name: [ko] 기본 5×5 | [en] Base 5×5 | [ja] ベース 5×5
            description: [ko] 설명 | [en] Description | [ja] 説明
            ## [ko] 운동 A | [en] Workout A | [ja] ワークアウト A
            Squat / 5x5 / 20kg
            ## [ko] 운동 B | [en] Workout B | [ja] ワークアウト B
            Deadlift / 1x5 / 40kg
        """
        val overlay = ProgramTemplateText(
            name = "5×5 ベース",
            description = "筋力プログラム",
            days = listOf("初日"),
        )
        val result = ProgramTemplateParser.parse("base-5x5", text.trimIndent(), "ja", TestExercises.catalog, overlay)
        assertTrue(result.isValid)
        val program = result.program!!
        assertEquals("5×5 ベース", program.name)
        assertEquals("筋力プログラム", program.description)
        assertEquals(listOf("初日", "ワークアウト B"), program.days.map { it.title })
        assertEquals(listOf("squat", "deadlift"), program.days.flatMap { day -> day.exercises.map { it.id } })

        val partial = ProgramTemplateParser.parse(
            "base-5x5",
            text.trimIndent(),
            "ja",
            TestExercises.catalog,
            ProgramTemplateText(name = "5×5 ベース"),
        ).program!!
        assertEquals("5×5 ベース", partial.name)
        assertEquals("説明", partial.description)
        assertEquals(listOf("ワークアウト A", "ワークアウト B"), partial.days.map { it.title })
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

        val tooMany = parse("name: Bad\n## Day\nSquat / 5x5 / 20kg / +2.5kg / 180s / extra")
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
            "template.error.schedule",
        )
        for (locale in TestLanguagePacks.locales) {
            val strings = TestLanguagePacks.packs.getValue(locale).strings
            for (key in keys) {
                assertNotNull("$locale missing $key", strings[key])
            }
        }
    }
}
