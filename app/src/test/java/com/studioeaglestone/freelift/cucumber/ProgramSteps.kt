package com.studioeaglestone.freelift.cucumber

import com.studioeaglestone.freelift.core.ExerciseType
import com.studioeaglestone.freelift.core.LocaleTags
import com.studioeaglestone.freelift.core.ProgramScriptDay
import com.studioeaglestone.freelift.core.ProgramScriptImport
import com.studioeaglestone.freelift.core.ProgramTemplateParser
import com.studioeaglestone.freelift.core.ScheduleMode
import com.studioeaglestone.freelift.core.TemplateParseResult
import com.studioeaglestone.freelift.core.TestExercises
import com.studioeaglestone.freelift.core.TestLanguagePacks
import com.studioeaglestone.freelift.core.WorkoutProgram
import io.cucumber.datatable.DataTable
import io.cucumber.java.en.Given
import io.cucumber.java.en.Then
import io.cucumber.java.en.When
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class ProgramSteps {
    private val catalog = TestExercises.catalog

    private var templateResult: TemplateParseResult? = null
    private var builtInCanonical: WorkoutProgram? = null
    private var builtInText: String? = null
    private var scriptDays: List<ProgramScriptDay>? = null
    private var generatedTemplate: String? = null

    private val parsed: TemplateParseResult
        get() = templateResult ?: error("No template has been parsed in this scenario")

    private val program: WorkoutProgram
        get() = parsed.program ?: error("Expected a valid program but got errors: ${parsed.errors}")

    // ---- Given: templates -------------------------------------------------------------

    @Given("a template in locale {string}:")
    fun template(locale: String, text: String) {
        parseTemplate("custom-test", text, locale)
    }

    @Given("a template named {string} in locale {string}:")
    fun namedTemplate(id: String, locale: String, text: String) {
        parseTemplate(id, text, locale)
    }

    @Given("a template with a UTF-8 BOM in locale {string}:")
    fun templateWithBom(locale: String, text: String) {
        parseTemplate("custom-test", "\uFEFF" + text, locale)
    }

    @Given("a template with CRLF line endings in locale {string}:")
    fun templateWithCrlf(locale: String, text: String) {
        parseTemplate("custom-test", text.replace("\n", "\r\n"), locale)
    }

    @Given("the built-in template {string} in locale {string}")
    fun builtInTemplate(id: String, locale: String) {
        val canonicalText = TestLanguagePacks.templates.getValue("en").getValue(id)
        val canonical = ProgramTemplateParser.parse(id, canonicalText, "en", catalog).program
            ?: error("Canonical English template $id did not parse")
        val text = TestLanguagePacks.templates.getValue(locale).getValue(id)
        builtInCanonical = canonical
        builtInText = text
        templateResult = ProgramTemplateParser.parseBuiltIn(id, text, locale, catalog, canonical)
    }

    @Given("the built-in template {string} in locale {string} with change {string}")
    fun builtInTemplateWithChange(id: String, locale: String, change: String) {
        val canonicalText = TestLanguagePacks.templates.getValue("en").getValue(id)
        val canonical = ProgramTemplateParser.parse(id, canonicalText, "en", catalog).program
            ?: error("Canonical English template $id did not parse")
        val changed = mutateTemplate(TestLanguagePacks.templates.getValue(locale).getValue(id), change)
        builtInCanonical = canonical
        templateResult = ProgramTemplateParser.parseBuiltIn(id, changed, locale, catalog, canonical)
    }

    @Given("the built-in template {string} in locale {string} without canonical English")
    fun builtInTemplateWithoutCanonical(id: String, locale: String) {
        val text = TestLanguagePacks.templates.getValue(locale).getValue(id)
        builtInCanonical = null
        builtInText = text
        templateResult = ProgramTemplateParser.parseBuiltIn(id, text, locale, catalog, canonical = null)
    }

    // ---- Given/When: program scripts --------------------------------------------------

    @Given("a program script:")
    fun programScript(text: String) {
        scriptDays = ProgramScriptImport.parse(text)
    }

    @Given("a program script with a UTF-8 BOM and CRLF line endings:")
    fun programScriptWithBomAndCrlf(text: String) {
        scriptDays = ProgramScriptImport.parse("\uFEFF" + text.replace("\n", "\r\n"))
    }

    @Given("an empty program script")
    fun emptyProgramScript() {
        scriptDays = ProgramScriptImport.parse("  \n\t \r\n")
    }

    @When("I generate a template named {string} with description {string} from the parsed script")
    fun generateTemplate(name: String, description: String) {
        val days = scriptDays ?: error("No parsed program script in this scenario")
        generatedTemplate = ProgramScriptImport.toFreeLiftTemplate(days, name, description)
    }

    @When("the generated template parses in locale {string}")
    fun generatedTemplateParses(locale: String) {
        val text = generatedTemplate ?: error("No generated template in this scenario")
        parseTemplate("custom-script", text, locale)
    }

    // ---- Then: template result --------------------------------------------------------

    @Then("the template is valid")
    fun templateIsValid() {
        val result = parsed
        assertTrue("Expected valid template but got errors: ${result.errors}", result.isValid)
        assertNotNull("Valid template must have a program", result.program)
    }

    @Then("the template is invalid")
    fun templateIsInvalid() {
        val result = parsed
        assertFalse("Expected invalid template but parsed: ${result.program}", result.isValid)
        assertNull("Invalid template must not have a program", result.program)
    }

    @Then("the template is invalid with error {string}")
    fun templateIsInvalidWithError(errorKey: String) {
        val result = parsed
        assertFalse("Expected invalid template but parsed: ${result.program}", result.isValid)
        assertTrue(
            "Expected error $errorKey but got ${result.errors.map { it.messageKey to it.line }}",
            result.errors.any { it.messageKey == errorKey },
        )
    }

    @Then("the template is invalid with error {string} on line {int}")
    fun templateIsInvalidWithErrorOnLine(errorKey: String, line: Int) {
        val result = parsed
        assertFalse("Expected invalid template but parsed: ${result.program}", result.isValid)
        assertTrue(
            "Expected $errorKey on line $line but got ${result.errors.map { it.messageKey to it.line }}",
            result.errors.any { it.messageKey == errorKey && it.line == line },
        )
    }

    @Then("the template errors are:")
    fun templateErrors(table: DataTable) {
        val expected = tableRows(table).map { it.getValue("error") to it.getValue("line").toInt() }
        val actual = parsed.errors.map { it.messageKey to it.line }
        assertEquals(expected, actual)
    }

    @Then("the program id is {string}")
    fun programIdIs(expected: String) {
        assertEquals(expected, program.id)
    }

    @Then("the program name is {string}")
    fun programNameIs(expected: String) {
        assertEquals(expected, program.name)
    }

    @Then("the program description is {string}")
    fun programDescriptionIs(expected: String) {
        assertEquals(expected, program.description)
    }

    @Then("the program description is blank")
    fun programDescriptionIsBlank() {
        assertTrue("Expected blank description but got '${program.description}'", program.description.isBlank())
    }

    @Then("the program schedule is {string}")
    fun programScheduleIs(expected: String) {
        val schedule = program.schedule
        val actual = when {
            schedule == null -> "none"
            schedule.mode == ScheduleMode.INTERVAL -> "interval ${schedule.normalizedIntervalDays}"
            else -> {
                val names = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
                schedule.normalizedWeekdays.sorted().joinToString(",") { names[it - 1] }
            }
        }
        assertEquals(expected, actual)
    }

    @Then("the program has {int} day(s)")
    fun programHasDays(expected: Int) {
        assertEquals(expected, program.days.size)
    }

    @Then("the day titles are:")
    fun dayTitlesAre(table: DataTable) {
        val expected = singleColumn(table)
        assertEquals(expected, program.days.map { it.title })
    }

    @Then("the program day titles joined by comma are {string}")
    fun dayTitlesJoinedAre(expected: String) {
        assertEquals(expected, program.days.joinToString(",") { it.title })
    }

    @Then("the exercise ids on day {int} are:")
    fun exerciseIdsOnDayAre(dayNumber: Int, table: DataTable) {
        val day = program.days.getOrNull(dayNumber - 1)
            ?: error("Program has no day $dayNumber: ${program.days.map { it.title }}")
        assertEquals(singleColumn(table), day.exercises.map { it.id })
    }

    @Then("the program has exactly these exercises:")
    fun programHasExactlyTheseExercises(table: DataTable) {
        val rows = tableRows(table)
        val grouped = rows.groupBy { it.getValue("Day").toInt() }
        assertEquals("Day count", program.days.size, grouped.size)
        for (dayNumber in 1..program.days.size) {
            val expected = grouped[dayNumber] ?: error("Missing expected rows for day $dayNumber")
            val day = program.days[dayNumber - 1]
            assertEquals("Exercise count on day $dayNumber", expected.size, day.exercises.size)
            expected.forEachIndexed { index, row ->
                val exercise = day.exercises[index]
                val where = "day $dayNumber exercise ${index + 1}"
                assertEquals("$where id", row.getValue("Exercise"), exercise.id)
                assertEquals("$where type", ExerciseType.valueOf(row.getValue("Type")), exercise.type)
                assertEquals("$where sets", row.getValue("Sets").toInt(), exercise.sets)
                assertEquals("$where target", row.getValue("Target").toInt(), exercise.reps)
                assertEquals("$where weight", row.getValue("Weight").toDouble(), exercise.defaultWeightKg, 0.001)
                assertOptionalDouble(row.getValue("Increment"), exercise.incrementKg)
                assertOptionalInt(row.getValue("Rest"), exercise.restSeconds)
            }
        }
    }

    @Then("exercise {int} on day {int} has:")
    fun exerciseOnDayHas(exerciseNumber: Int, dayNumber: Int, table: DataTable) {
        val exercise = program.days.getOrNull(dayNumber - 1)?.exercises?.getOrNull(exerciseNumber - 1)
            ?: error("Missing exercise $exerciseNumber on day $dayNumber")
        val fields = table.asLists().associate { it[0].trim() to it.getOrElse(1) { "" }.trim() }
        for ((key, raw) in fields) {
            when (key) {
                "id" -> assertEquals(raw, exercise.id)
                "name" -> assertEquals(raw, exercise.name)
                "nameKey" -> assertEquals(if (raw == "null") null else raw, exercise.nameKey)
                "type" -> assertEquals(ExerciseType.valueOf(raw), exercise.type)
                "sets" -> assertEquals(raw.toInt(), exercise.sets)
                "reps" -> assertEquals(raw.toInt(), exercise.reps)
                "weightKg" -> assertEquals(raw.toDouble(), exercise.defaultWeightKg, 0.001)
                "incrementKg" -> assertOptionalDouble(raw, exercise.incrementKg)
                "restSeconds" -> assertOptionalInt(raw, exercise.restSeconds)
                else -> error("Unknown exercise field: $key")
            }
        }
    }

    @Then("the built-in template is aligned with its English canonical")
    fun builtInTemplateIsAligned() {
        val result = parsed
        assertTrue("Expected valid built-in template but got errors: ${result.errors}", result.isValid)
        val localized = result.program ?: error("Expected a built-in program")
        val canonical = builtInCanonical ?: error("No canonical English template in this scenario")
        assertEquals("Schedule", canonical.schedule, localized.schedule)
        assertEquals("Day count", canonical.days.size, localized.days.size)
        assertTrue("Blank program name", localized.name.isNotBlank())
        canonical.days.forEachIndexed { dayIndex, canonicalDay ->
            val day = localized.days[dayIndex]
            assertTrue("Blank localized day title on day ${dayIndex + 1}", day.title.isNotBlank())
            assertEquals(
                "Exercise count on day ${dayIndex + 1}",
                canonicalDay.exercises.size,
                day.exercises.size,
            )
            canonicalDay.exercises.forEachIndexed { exerciseIndex, expected ->
                val actual = day.exercises[exerciseIndex]
                val where = "day ${dayIndex + 1} exercise ${exerciseIndex + 1}"
                assertEquals("$where id", expected.id, actual.id)
                assertEquals("$where nameKey", expected.nameKey, actual.nameKey)
                assertEquals("$where type", expected.type, actual.type)
                assertEquals("$where sets", expected.sets, actual.sets)
                assertEquals("$where reps", expected.reps, actual.reps)
                assertEquals("$where weight", expected.defaultWeightKg, actual.defaultWeightKg, 0.001)
                assertEquals("$where increment", expected.incrementKg, actual.incrementKg)
                assertEquals("$where rest", expected.restSeconds, actual.restSeconds)
                if (expected.nameKey == null) {
                    assertTrue("$where blank custom exercise name", actual.name.isNotBlank())
                }
            }
        }
    }

    @Then("the built-in template text uses only {string} text")
    fun builtInTemplateUsesOnlyLocaleText(locale: String) {
        val text = builtInText ?: error("No built-in template text in this scenario")
        val localeTags = Regex("\\[[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})?]")
        assertFalse("Built-in template contains locale tags", localeTags.containsMatchIn(text))
        if (LocaleTags.language(locale) != "ko") {
            assertFalse("Built-in template contains Korean text", Regex("[\\uAC00-\\uD7A3]").containsMatchIn(text))
        }
    }

    // ---- Then: program scripts --------------------------------------------------------

    @Then("the program script is rejected")
    fun programScriptIsRejected() {
        assertNull("Expected script import to reject the text", scriptDays)
    }

    @Then("the program script has {int} day(s)")
    fun programScriptHasDays(expected: Int) {
        val days = scriptDays ?: error("Expected a parsed script but it was null")
        assertEquals(expected, days.size)
    }

    @Then("the script day titles are:")
    fun scriptDayTitlesAre(table: DataTable) {
        val days = scriptDays ?: error("Expected a parsed script but it was null")
        assertEquals(singleColumn(table), days.map { it.title })
    }

    @Then("the script day {int} exercise names are:")
    fun scriptDayExerciseNamesAre(dayNumber: Int, table: DataTable) {
        val day = scriptDays?.getOrNull(dayNumber - 1)
            ?: error("Missing script day $dayNumber")
        assertEquals(singleColumn(table), day.exercises.map { it.name })
    }

    @Then("script exercise {int} on day {int} has:")
    fun scriptExerciseOnDayHas(exerciseNumber: Int, dayNumber: Int, table: DataTable) {
        val exercise = scriptDays?.getOrNull(dayNumber - 1)?.exercises?.getOrNull(exerciseNumber - 1)
            ?: error("Missing script exercise $exerciseNumber on day $dayNumber: $scriptDays")
        val fields = table.asLists().associate { it[0].trim() to it.getOrElse(1) { "" }.trim() }
        for ((key, raw) in fields) {
            when (key) {
                "name" -> assertEquals(raw, exercise.name)
                "sets" -> assertEquals(raw.toInt(), exercise.sets)
                "reps" -> assertEquals(raw.toInt(), exercise.reps)
                "weightValue" -> assertOptionalDouble(raw, exercise.weightValue)
                "weightUnit" -> assertEquals(raw, exercise.weightUnit)
                "incrementValue" -> assertOptionalDouble(raw, exercise.incrementValue)
                "incrementUnit" -> assertEquals(raw, exercise.incrementUnit)
                "builtInId" -> assertEquals(
                    if (raw == "null") null else raw,
                    catalog.find(exercise.name)?.id,
                )
                else -> error("Unknown script exercise field: $key")
            }
        }
    }

    @Then("the generated template is:")
    fun generatedTemplateIs(expected: String) {
        val actual = generatedTemplate ?: error("No generated template in this scenario")
        assertEquals(
            expected.trim().replace("\r\n", "\n"),
            actual.trim().replace("\r\n", "\n"),
        )
    }

    // ---- Helpers ----------------------------------------------------------------------

    private fun parseTemplate(id: String, text: String, locale: String) {
        builtInCanonical = null
        builtInText = null
        templateResult = ProgramTemplateParser.parse(id, text, locale, catalog)
    }

    private fun tableRows(table: DataTable): List<Map<String, String>> {
        val rows = table.asLists()
        val headers = rows.first().map { it.trim() }
        return rows.drop(1).map { row ->
            headers.mapIndexed { index, header ->
                header to row.getOrElse(index) { "" }.trim()
            }.toMap()
        }
    }

    private fun singleColumn(table: DataTable): List<String> =
        table.asLists().map { row -> row.firstOrNull().orEmpty().trim() }

    private fun assertOptionalDouble(raw: String, actual: Double?) {
        if (raw == "null") {
            assertNull("Expected null but was $actual", actual)
        } else {
            val value = actual ?: error("Expected $raw but was null")
            assertEquals(raw.toDouble(), value, 0.001)
        }
    }

    private fun assertOptionalInt(raw: String, actual: Int?) {
        if (raw == "null") {
            assertNull("Expected null but was $actual", actual)
        } else {
            val value = actual ?: error("Expected $raw but was null")
            assertEquals(raw.toInt(), value)
        }
    }

    private fun mutateTemplate(text: String, mutation: String): String {
        val lineEnding = if (text.contains("\r\n")) "\r\n" else "\n"
        return when (mutation) {
            "weight" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / 25kg")
            "sets" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 3x5 / 20kg")
            "reps" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 5x6 / 20kg")
            "type" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / bw")
            "increment" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / 20kg / +5kg")
            "rest" -> text.replaceFirst("squat / 5x5 / 20kg", "squat / 5x5 / 20kg / auto / 60s")
            "schedule" -> text.replaceFirst("schedule: mon,wed,fri", "schedule: mon,tue")
            "no schedule" -> text.lines()
                .filterNot { it.trim().startsWith("schedule:") }
                .joinToString(lineEnding)
            "day count" -> {
                val lines = text.lines()
                val headings = lines.indices.filter { lines[it].trim().startsWith("##") }
                require(headings.size >= 2) { "Template needs two days for the day count mutation" }
                lines.take(headings[1]).joinToString(lineEnding)
            }
            "extra day" -> text + lineEnding + "## Extra Day" + lineEnding + "squat / 5x5 / 20kg" + lineEnding
            "exercise count" -> text.lines()
                .filterNot { it.trim().startsWith("bench / 5x5 / 20kg") }
                .joinToString(lineEnding)
            "extra exercise" -> text.replaceFirst(
                "row / 5x5 / 30kg",
                "row / 5x5 / 30kg" + lineEnding + "ohp / 5x5 / 20kg",
            )
            "swap exercises" -> text.replaceFirst(
                "squat / 5x5 / 20kg$lineEnding" + "bench / 5x5 / 20kg",
                "bench / 5x5 / 20kg$lineEnding" + "squat / 5x5 / 20kg",
            )
            "custom exercise" -> text.replaceFirst("squat / 5x5 / 20kg", "Front Squat / 5x5 / 20kg")
            else -> error("Unknown template mutation: $mutation")
        }
    }
}
