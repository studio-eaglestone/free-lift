package com.studioeaglestone.freelift.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutImportTest {

    @Test
    fun `parses workout csv into sessions and entries`() {
        val csv = """
            Date (yyyy/mm/dd),Workout,Workout Name,Program Name,Body Weight (KG),Exercise,SetsxReps,SetsxTime,Top Set Reps x KG,e1RM  (KG),Reps,Volume (KG),Workout Volume (KG),Duration (hours),Start Time (h:mm),End Time (h:mm),Notes,Set 1 (Reps), Set 1 (KG),Set 2 (Reps), Set 2 (KG),Set 3 (Reps), Set 3 (KG),Set 4 (Reps), Set 4 (KG),Set 5 (Reps), Set 5 (KG)
            "2023/09/29","1","Workout A","","85","Squat","5×5","","5x40","49.3","25","1000","2687.5","0.29","12:14 PM","12:31 PM","","5","40","5","40","5","40","5","40","5","40"
            "2023/09/29","1","Workout A","","85","Bench Press","5/5/4/5/5","","5x37.5","46.2","24","937.5","2687.5","0.29","12:14 PM","12:31 PM","","5","37.5","5","37.5","4","37.5","5","37.5","5","37.5"
            "2023/10/02","2","Workout B","","85","Deadlift","1×5","","5x60","74","5","300","1862.5","0.28","3:58 PM","4:15 PM","","5","60","","","","","","","",""
        """.trimIndent()

        val result = WorkoutImport.classify(csv, TestExercises.catalog)
        assertTrue(result is WorkoutImportResult.Sessions)
        val sessions = (result as WorkoutImportResult.Sessions).sessions

        assertEquals(2, sessions.size)
        assertEquals(0, sessions[0].dayIndex)
        assertEquals(2, sessions[0].entries.size)
        val squat = sessions[0].entries.first { it.exerciseId == "squat" }
        assertEquals(40.0, squat.weightKg, 0.0)
        assertEquals(5, squat.completedSets)
        assertEquals(5, squat.targetSets)
        assertEquals(5, squat.targetReps)
        assertFalse(squat.failed)
        val bench = sessions[0].entries.first { it.exerciseId == "bench" }
        assertEquals(5, bench.completedSets)
        assertTrue(bench.failed)

        assertEquals(1, sessions[1].dayIndex)
        val deadlift = sessions[1].entries.single()
        assertEquals("deadlift", deadlift.exerciseId)
        assertEquals(1, deadlift.targetSets)
        assertEquals(1, deadlift.completedSets)
        assertFalse(deadlift.failed)
    }

    @Test
    fun `parses 5x5 csv and json`() {
        val csv = """
            date,workout_type,exercise,weight_kg,sets,reps,performed_sets_reps,state,notes
            2026-12-02,A,Squat,45.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,Bench Press,50.0,5,5,5;5;4;0;0,COMPLETED,
            2026-12-02,A,Barbell Row,40.0,5,5,5;5;5;5;5,STALLED,
        """.trimIndent()

        val csvResult = WorkoutImport.classify(csv, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals(1, csvResult.sessions.size)
        assertEquals(2, csvResult.sessions[0].entries.size)
        val bench = csvResult.sessions[0].entries.first { it.exerciseId == "bench" }
        assertEquals(3, bench.completedSets)
        assertTrue(bench.failed)

        val json = """
            {
              "source": "5x5 Workout Log",
              "sessions": [
                {
                  "date": "2026-12-04",
                  "workout_type": "B",
                  "exercises": [
                    { "name": "Overhead Press", "weight_kg": 35.0, "sets": 5, "reps": 5, "performed_sets_reps": "5;5;5;5;5", "state": "COMPLETED" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val jsonResult = WorkoutImport.classify(json, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals(1, jsonResult.sessions.size)
        assertEquals(1, jsonResult.sessions[0].dayIndex)
        assertEquals("ohp", jsonResult.sessions[0].entries.single().exerciseId)
    }

    @Test
    fun `parses script csv and json`() {
        val csv = """
            Workout DateTime,Program,Day Name,Exercise,Is Warmup Set?,Required Reps,Completed Reps,Is AMRAP?,Required RPE,Completed RPE,Log RPE?,Required Weight Value,Required Weight Unit,Completed Weight Value,Completed Weight Unit,Ask Weight?,Completed Reps Time
            2026-12-18T10:38:44.120Z,Beginner Linear Phase 2,Workout A,Squat,1,5,5,0,,,0,20,kg,20,kg,0,2026-12-18T10:40:16.518Z
            2026-12-18T10:38:44.120Z,Beginner Linear Phase 2,Workout A,Squat,0,5,5,0,,,0,65,kg,65,kg,0,2026-12-18T10:48:12.387Z
            2026-12-18T10:38:44.120Z,Beginner Linear Phase 2,Workout A,Squat,0,5,3,0,,,0,65,kg,65,kg,0,2026-12-18T10:48:13.143Z
        """.trimIndent()
        val csvResult = WorkoutImport.classify(csv, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals("Script CSV", csvResult.source)
        assertEquals(1, csvResult.sessions.size)
        val squat = csvResult.sessions[0].entries.single()
        assertEquals("squat", squat.exerciseId)
        assertEquals(65.0, squat.weightKg, 0.0)
        assertEquals(2, squat.targetSets)
        assertEquals(2, squat.completedSets)
        assertTrue(squat.failed)

        val json = """
            {
              "currentProgramId": "p1",
              "programs": [],
              "history": [
                {
                  "vtype": "history_record",
                  "startTime": 1797590324109,
                  "endTime": 1797592345662,
                  "dayName": "Workout B",
                  "entries": [
                    {
                      "exercise": { "name": "Deadlift" },
                      "sets": [
                        { "reps": 5, "isCompleted": true, "completedReps": 5, "timestamp": 1797591000000, "completedWeight": { "value": 80, "unit": "kg" } }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val jsonResult = WorkoutImport.classify(json, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals("Script JSON", jsonResult.source)
        assertEquals(1, jsonResult.sessions.size)
        assertEquals(1, jsonResult.sessions[0].dayIndex)
        val deadlift = jsonResult.sessions[0].entries.single()
        assertEquals("deadlift", deadlift.exerciseId)
        assertEquals(80.0, deadlift.weightKg, 0.0)
        assertFalse(deadlift.failed)
    }

    @Test
    fun `matches exercise names from every language`() {
        val csv = """
            date,workout_type,exercise,weight_kg,sets,reps,performed_sets_reps,state,notes
            2026-12-02,A,스쿼트,45.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,Đẩy ngực,50.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,Bent Over Row,40.0,5,5,5;5;5;5;5,COMPLETED,
        """.trimIndent()
        val result = WorkoutImport.classify(csv, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals(
            listOf("squat", "bench", "row"),
            result.sessions[0].entries.map { it.exerciseId },
        )
    }

    @Test
    fun `non latin custom exercise names get stable distinct ids`() {
        val csv = """
            date,workout_type,exercise,weight_kg,sets,reps,performed_sets_reps,state,notes
            2026-12-02,A,スクワット,45.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,ベンチプレス,50.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,ضغط الصدر,40.0,5,5,5;5;5;5;5,COMPLETED,
            2026-12-02,A,ضغط الكتف,35.0,5,5,5;5;5;5;5,COMPLETED,
        """.trimIndent()
        val first = WorkoutImport.classify(csv, TestExercises.catalog) as WorkoutImportResult.Sessions
        val ids = first.sessions[0].entries.map { it.exerciseId }
        assertEquals(4, ids.toSet().size)
        assertTrue(ids.contains("imported-スクワット"))
        assertTrue(ids.contains("imported-ベンチプレス"))
        assertTrue(ids.contains("imported-ضغط-الصدر"))
        assertTrue(ids.contains("imported-ضغط-الكتف"))

        val second = WorkoutImport.classify(csv, TestExercises.catalog) as WorkoutImportResult.Sessions
        assertEquals(ids, second.sessions[0].entries.map { it.exerciseId })
    }

    @Test
    fun `detects freelift backup and ignores unknown files`() {
        assertTrue(WorkoutImport.classify("""{"onboardingDone":true,"history":[]}""", TestExercises.catalog) is WorkoutImportResult.FreeLiftBackup)
        assertTrue(WorkoutImport.classify("hello,world\n1,2", TestExercises.catalog) is WorkoutImportResult.Invalid)
    }
}
