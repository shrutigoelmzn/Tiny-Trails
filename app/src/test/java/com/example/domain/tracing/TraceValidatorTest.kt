package com.example.domain.tracing

import com.example.data.content.AlphabetUpperContent
import com.example.data.content.NumbersContent
import com.example.data.content.ShapesAndStrokesContent
import com.example.data.model.AgeTier
import com.example.data.model.DifficultyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceValidatorTest {

    @Test
    fun goingOutsideCorridorAndTouchingEnd_doesNotCompleteStroke() {
        val def = ShapesAndStrokesContent.STROKE_H_LINE.traceDefinition
        val validator = TraceValidator(
            TracingState(characterDef = def),
            DifficultyConfig.forTier(AgeTier.PRESCHOOL_3_5)
        )
        val stroke = def.strokes.first()

        // 1. Touch start point cleanly
        val startState = validator.onTouchDown(stroke.startPoint)
        assertEquals(TracingFeedback.START_LOCKED, startState.feedback)

        // 2. Drag far outside the horizontal corridor (y = 0.50 -> drag up to y = 0.10)
        val outsideState = validator.onTouchMove(NormalizedPoint(0.25f, 0.10f))
        assertEquals(TracingFeedback.OFF_CORRIDOR, outsideState.feedback)

        // 3. Sweep around outside and directly touch the end point
        validator.onTouchMove(NormalizedPoint(0.85f, 0.10f))
        val endTouchState = validator.onTouchMove(stroke.endPoint)
        assertFalse("Going outside and touching end must NOT complete stroke", endTouchState.isCharacterCompleted)
        assertEquals(TracingFeedback.OFF_CORRIDOR, endTouchState.feedback)

        // 4. Lifting finger at end must STILL not complete stroke
        val upState = validator.onTouchUp()
        assertFalse("Lifting finger after off-corridor jump must NOT complete stroke", upState.isCharacterCompleted)
    }

    @Test
    fun startingThenLiftingAndDirectlyTappingEnd_doesNotCompleteStroke() {
        val def = AlphabetUpperContent.LETTER_A.traceDefinition
        val validator = TraceValidator(
            TracingState(characterDef = def),
            DifficultyConfig.forTier(AgeTier.PRESCHOOL_3_5)
        )
        val stroke = def.strokes.first()

        // Touch start, move slightly, lift
        validator.onTouchDown(stroke.startPoint)
        validator.onTouchMove(stroke.checkpoints[2])
        validator.onTouchUp()

        // Tap directly at the end point
        val tapEndState = validator.onTouchDown(stroke.endPoint)
        assertEquals(TracingFeedback.WAITING_FOR_START, tapEndState.feedback)
        assertFalse(tapEndState.isCharacterCompleted)
        assertTrue(tapEndState.completedStrokes.isEmpty())
    }

    @Test
    fun closedLoopZero_touchingStartEndCannotSkipAroundCircle() {
        val def = NumbersContent.NUMBER_0.traceDefinition
        val validator = TraceValidator(
            TracingState(characterDef = def),
            DifficultyConfig.forTier(AgeTier.PRESCHOOL_3_5)
        )
        val stroke = def.strokes.first()

        // On '0', startPoint == endPoint (0.50, 0.20)
        validator.onTouchDown(stroke.startPoint)
        val wiggle = validator.onTouchMove(NormalizedPoint(0.51f, 0.21f))
        val up = validator.onTouchUp()
        assertFalse("Wiggling at start/end of '0' must NOT complete the loop", wiggle.isCharacterCompleted)
        assertFalse(up.isCharacterCompleted)
    }

    @Test
    fun smoothContinuousTraceFromStartToEnd_completesSuccessfully() {
        val def = ShapesAndStrokesContent.STROKE_H_LINE.traceDefinition
        for (tier in AgeTier.entries) {
            val validator = TraceValidator(
                TracingState(characterDef = def),
                DifficultyConfig.forTier(tier)
            )
            val checkpoints = def.strokes.first().checkpoints

            validator.onTouchDown(checkpoints.first())
            var finalState = validator.getCurrentState()
            for (i in 1 until checkpoints.size step 2) {
                finalState = validator.onTouchMove(checkpoints[i])
                if (finalState.isCharacterCompleted) break
            }
            if (!finalState.isCharacterCompleted) {
                finalState = validator.onTouchMove(checkpoints.last())
            }
            assertTrue("Smooth continuous trace should complete for $tier", finalState.isCharacterCompleted)
        }
    }

    @Test
    fun returningToFrontierAfterOffCorridor_allowsCompletionWhenTracedProperly() {
        val def = ShapesAndStrokesContent.STROKE_H_LINE.traceDefinition
        val validator = TraceValidator(
            TracingState(characterDef = def),
            DifficultyConfig.forTier(AgeTier.PRESCHOOL_3_5)
        )
        val checkpoints = def.strokes.first().checkpoints

        // Trace first few checkpoints legitimately
        validator.onTouchDown(checkpoints[0])
        validator.onTouchMove(checkpoints[2])
        validator.onTouchMove(checkpoints[4])

        // Wander off corridor
        val off = validator.onTouchMove(NormalizedPoint(0.35f, 0.05f))
        assertEquals(TracingFeedback.OFF_CORRIDOR, off.feedback)

        // Touching end while off corridor fails
        val cheatEnd = validator.onTouchMove(checkpoints.last())
        assertFalse(cheatEnd.isCharacterCompleted)

        // Return to frontier (checkpoints[4]) to unlock, then trace remaining checkpoints smoothly
        val relocked = validator.onTouchMove(checkpoints[4])
        assertEquals(TracingFeedback.TRACING_CORRIDOR, relocked.feedback)

        var state = relocked
        for (i in 5 until checkpoints.size step 2) {
            state = validator.onTouchMove(checkpoints[i])
            if (state.isCharacterCompleted) break
        }
        if (!state.isCharacterCompleted) {
            state = validator.onTouchMove(checkpoints.last())
        }
        assertTrue("Returning to frontier and tracing rest of stroke should complete", state.isCharacterCompleted)
    }
}
