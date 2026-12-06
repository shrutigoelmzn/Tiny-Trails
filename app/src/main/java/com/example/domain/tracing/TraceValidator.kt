package com.example.domain.tracing

import com.example.core.util.MathUtils
import com.example.data.model.AgeTier
import com.example.data.model.DifficultyConfig
import kotlin.math.max
import kotlin.math.min

class TraceValidator(
    private var state: TracingState,
    private val difficultyConfig: DifficultyConfig = DifficultyConfig.forTier(AgeTier.PRESCHOOL_3_5)
) {

    fun getCurrentState(): TracingState = state

    fun reset(characterDef: TraceCharacterDef) {
        state = TracingState(characterDef = characterDef)
    }

    fun onTouchDown(point: NormalizedPoint): TracingState {
        if (state.isCharacterCompleted) return state
        val stroke = state.activeStroke ?: return state
        val checkpoints = stroke.checkpoints
        if (checkpoints.isEmpty()) return state

        val effectiveStartRadius = stroke.startRadius * difficultyConfig.startRadiusMultiplier
        val effectiveTolerance = stroke.tolerance * difficultyConfig.toleranceMultiplier

        // 1. Check start point validation scaled by active child's age tier
        val distToStart = MathUtils.distance(point, checkpoints.first())
        val isAtStart = distToStart <= effectiveStartRadius

        // 2. Allow seamless resume ONLY near the exact frontier where the child lifted their finger
        val resumePoint = state.smoothHeadPosition ?: if (state.highestReachedCheckpointIndex in checkpoints.indices) {
            checkpoints[state.highestReachedCheckpointIndex]
        } else null

        val isAtResumePoint = if (resumePoint != null && state.highestReachedCheckpointIndex > 0) {
            MathUtils.distance(point, resumePoint) <= effectiveTolerance * 1.05f
        } else false

        // Prefer resuming from current frontier if finger is near it; only restart from 0 if no progress or at start
        return if (isAtResumePoint || (isAtStart && state.highestReachedCheckpointIndex == 0)) {
            val startIdx = if (isAtResumePoint) state.highestReachedCheckpointIndex else 0
            val newVisited = if (isAtResumePoint) state.visitedCheckpointIndices else setOf(0)
            val initialProgress = (startIdx.toFloat() / (checkpoints.size - 1).coerceAtLeast(1)).coerceAtLeast(0.02f)
            val head = if (isAtResumePoint) resumePoint else checkpoints.first()

            state = state.copy(
                activeUserPoints = listOf(point),
                smoothHeadPosition = head,
                highestReachedCheckpointIndex = startIdx,
                visitedCheckpointIndices = newVisited,
                currentStrokeProgress = initialProgress,
                feedback = TracingFeedback.START_LOCKED
            )
            state
        } else if (isAtStart) {
            // Child explicitly went back to start badge after partial progress -> resume cleanly from start
            state = state.copy(
                activeUserPoints = listOf(point),
                smoothHeadPosition = checkpoints.first(),
                highestReachedCheckpointIndex = 0,
                visitedCheckpointIndices = setOf(0),
                currentStrokeProgress = 0.02f,
                feedback = TracingFeedback.START_LOCKED
            )
            state
        } else {
            // Touch began away from designated start point or resume frontier
            state = state.copy(
                activeUserPoints = emptyList(),
                feedback = TracingFeedback.WAITING_FOR_START,
                totalErrorTouches = state.totalErrorTouches + 1
            )
            state
        }
    }

    fun onTouchMove(point: NormalizedPoint): TracingState {
        if (state.isCharacterCompleted) return state
        val stroke = state.activeStroke ?: return state
        val checkpoints = stroke.checkpoints
        if (checkpoints.isEmpty()) return state

        if (state.activeUserPoints.isEmpty() && state.feedback != TracingFeedback.START_LOCKED) {
            return state
        }

        // Micro-jitter deduplication: skip redundant tiny moves (< 1-2px in normalized space)
        val lastPoint = state.activeUserPoints.lastOrNull()
        if (lastPoint != null && MathUtils.distance(point, lastPoint) < 0.0018f) {
            return state
        }

        val currentIdx = state.highestReachedCheckpointIndex
        val totalCheckpoints = checkpoints.size
        val effectiveTolerance = stroke.tolerance * difficultyConfig.toleranceMultiplier

        // Strict Off-Corridor Recovery Gate:
        // If the finger previously wandered outside the corridor, do NOT allow jumping directly
        // to the end or skipping ahead. The finger must return to the current frontier first!
        if (state.feedback == TracingFeedback.OFF_CORRIDOR) {
            val frontierPoint = state.smoothHeadPosition ?: checkpoints[currentIdx]
            val distToFrontier = MathUtils.distance(point, frontierPoint)
            if (distToFrontier <= effectiveTolerance * 0.90f) {
                state = state.copy(
                    activeUserPoints = listOf(point),
                    feedback = TracingFeedback.TRACING_CORRIDOR
                )
            } else {
                state = state.copy(
                    activeUserPoints = (state.activeUserPoints + point).takeLast(40),
                    feedback = TracingFeedback.OFF_CORRIDOR
                )
            }
            return state
        }

        // Strict sequential forward lookahead:
        // Small enough that touching the end or cutting across a curve can NEVER skip checkpoints,
        // yet large enough for natural 60Hz swipes to feel silky-smooth.
        val maxSingleAdvance = min(5, max(2, totalCheckpoints / 4))
        val windowLookback = max(0, currentIdx - 2)
        val windowLookahead = min(totalCheckpoints - 1, currentIdx + maxSingleAdvance)

        var closestIdx = currentIdx
        var minDistance = Float.MAX_VALUE
        var bestProjectedPoint = checkpoints[currentIdx]

        for (i in windowLookback until windowLookahead) {
            val p1 = checkpoints[i]
            val p2 = checkpoints[i + 1]

            val (projPt, dist, t) = projectOntoSegment(point, p1, p2)
            if (dist < minDistance) {
                minDistance = dist
                closestIdx = if (t > 0.5f) i + 1 else i
                bestProjectedPoint = projPt
            }
        }

        // Handle edge case where stroke has a single checkpoint or currentIdx is at the very last point
        if (windowLookback >= windowLookahead) {
            val dist = MathUtils.distance(point, checkpoints[currentIdx])
            minDistance = dist
            closestIdx = currentIdx
            bestProjectedPoint = checkpoints[currentIdx]
        }

        // Also check the midpoint between lastPoint and point if the finger moved rapidly,
        // preventing straight-line shortcuts that cut outside curved corridors.
        val midpointOffCorridor = if (lastPoint != null && MathUtils.distance(lastPoint, point) > effectiveTolerance * 0.95f) {
            val mid = NormalizedPoint((lastPoint.x + point.x) / 2f, (lastPoint.y + point.y) / 2f)
            val midDist = minDistanceToWindow(mid, checkpoints, windowLookback, windowLookahead)
            midDist > effectiveTolerance * 1.05f
        } else false

        if (minDistance > effectiveTolerance || midpointOffCorridor) {
            // Left the corridor: lock advancement until the finger returns to the frontier
            val incrementedErrors = if (state.feedback != TracingFeedback.OFF_CORRIDOR) {
                state.totalErrorTouches + 1
            } else {
                state.totalErrorTouches
            }
            state = state.copy(
                activeUserPoints = (state.activeUserPoints + point).takeLast(40),
                feedback = TracingFeedback.OFF_CORRIDOR,
                totalErrorTouches = incrementedErrors
            )
            return state
        }

        // Sequential advancement forward (strictly bounded by maxSingleAdvance)
        val boundedClosest = min(closestIdx, currentIdx + maxSingleAdvance)
        val newHighest = max(currentIdx, boundedClosest)
        val newVisited = state.visitedCheckpointIndices.toMutableSet()
        for (idx in currentIdx..newHighest) {
            newVisited.add(idx)
        }

        val progressFraction = (newHighest.toFloat() / (totalCheckpoints - 1).coerceAtLeast(1)).coerceIn(0f, 1f)

        // Completion criteria: genuinely reached end zone AND covered required sequential checkpoints
        val endMargin = min(2, (totalCheckpoints / 6).coerceAtLeast(1))
        val reachedEndZone = newHighest >= totalCheckpoints - 1 - endMargin
        val coverageRatio = newVisited.size.toFloat() / totalCheckpoints
        val hasRequiredCoverage = coverageRatio >= stroke.requiredProgressThreshold * difficultyConfig.coverageFactor

        if (reachedEndZone && hasRequiredCoverage) {
            val updatedCompletedStrokes = state.completedStrokes + stroke.id
            val nextStrokeIdx = state.currentStrokeIndex + 1
            val isAllDone = updatedCompletedStrokes.size >= state.characterDef.strokes.size

            state = state.copy(
                currentStrokeIndex = nextStrokeIdx,
                currentStrokeProgress = 0f,
                highestReachedCheckpointIndex = 0,
                visitedCheckpointIndices = emptySet(),
                completedStrokes = updatedCompletedStrokes,
                activeUserPoints = emptyList(),
                smoothHeadPosition = null,
                isCharacterCompleted = isAllDone,
                feedback = if (isAllDone) TracingFeedback.CHARACTER_COMPLETED else TracingFeedback.STROKE_COMPLETED,
                stars = calculateStars(state.totalErrorTouches)
            )
            return state
        }

        state = state.copy(
            currentStrokeProgress = progressFraction,
            highestReachedCheckpointIndex = newHighest,
            visitedCheckpointIndices = newVisited,
            activeUserPoints = state.activeUserPoints + point,
            smoothHeadPosition = bestProjectedPoint,
            feedback = TracingFeedback.TRACING_CORRIDOR
        )
        return state
    }

    fun onTouchUp(): TracingState {
        if (state.isCharacterCompleted) return state
        val stroke = state.activeStroke ?: return state
        val checkpoints = stroke.checkpoints
        if (checkpoints.isEmpty()) return state

        val totalCheckpoints = checkpoints.size
        val endMargin = min(2, (totalCheckpoints / 6).coerceAtLeast(1))
        val reachedEndZone = state.highestReachedCheckpointIndex >= totalCheckpoints - 1 - endMargin
        val coverageRatio = state.visitedCheckpointIndices.size.toFloat() / totalCheckpoints
        val hasRequiredCoverage = coverageRatio >= stroke.requiredProgressThreshold * difficultyConfig.coverageFactor

        // Never complete on touch-up if the finger ended outside the corridor
        if (state.feedback != TracingFeedback.OFF_CORRIDOR && reachedEndZone && hasRequiredCoverage) {
            val updatedCompletedStrokes = state.completedStrokes + stroke.id
            val nextStrokeIdx = state.currentStrokeIndex + 1
            val isAllDone = updatedCompletedStrokes.size >= state.characterDef.strokes.size

            state = state.copy(
                currentStrokeIndex = nextStrokeIdx,
                currentStrokeProgress = 0f,
                highestReachedCheckpointIndex = 0,
                visitedCheckpointIndices = emptySet(),
                completedStrokes = updatedCompletedStrokes,
                activeUserPoints = emptyList(),
                smoothHeadPosition = null,
                isCharacterCompleted = isAllDone,
                feedback = if (isAllDone) TracingFeedback.CHARACTER_COMPLETED else TracingFeedback.STROKE_COMPLETED,
                stars = calculateStars(state.totalErrorTouches)
            )
        } else {
            // Keep current progress and smoothHeadPosition in place so the child can seamlessly resume at the frontier
            state = state.copy(
                activeUserPoints = emptyList(),
                feedback = TracingFeedback.IDLE
            )
        }
        return state
    }

    private fun minDistanceToWindow(
        point: NormalizedPoint,
        checkpoints: List<NormalizedPoint>,
        startIdx: Int,
        endIdx: Int
    ): Float {
        var minDist = Float.MAX_VALUE
        for (i in startIdx until endIdx) {
            val (_, dist, _) = projectOntoSegment(point, checkpoints[i], checkpoints[i + 1])
            if (dist < minDist) minDist = dist
        }
        return if (minDist == Float.MAX_VALUE) MathUtils.distance(point, checkpoints[startIdx]) else minDist
    }

    private fun projectOntoSegment(
        point: NormalizedPoint,
        p1: NormalizedPoint,
        p2: NormalizedPoint
    ): Triple<NormalizedPoint, Float, Float> {
        val segLenSq = (p2.x - p1.x) * (p2.x - p1.x) + (p2.y - p1.y) * (p2.y - p1.y)
        val t = if (segLenSq == 0f) 0f else {
            max(0f, min(1f, ((point.x - p1.x) * (p2.x - p1.x) + (point.y - p1.y) * (p2.y - p1.y)) / segLenSq))
        }
        val proj = NormalizedPoint(p1.x + t * (p2.x - p1.x), p1.y + t * (p2.y - p1.y))
        val dist = MathUtils.distance(point, proj)
        return Triple(proj, dist, t)
    }

    private fun calculateStars(errorCount: Int): Int {
        return when {
            errorCount <= 2 -> 3
            errorCount <= 5 -> 2
            else -> 1
        }
    }
}
