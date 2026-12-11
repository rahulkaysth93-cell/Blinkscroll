package com.example.blinkscroll

import kotlin.math.hypot

class BlinkDetector(
    private val earThreshold: Float = 0.20f,
    private val doubleBlinkWindowMs: Long = 1000L,
    private val onDoubleBlink: () -> Unit
) {
    private var isEyeClosed = false
    private var blinkCount = 0
    private var firstBlinkTime = 0L

    // MediaPipe Face Landmarker eye indices (6 points per eye)
    private val leftEyeIdx = intArrayOf(362, 385, 387, 263, 373, 380)
    private val rightEyeIdx = intArrayOf(33, 160, 158, 133, 153, 144)

    private fun dist(x1: Float, y1: Float, x2: Float, y2:
                     
