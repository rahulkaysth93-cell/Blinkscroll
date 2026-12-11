package com.example.blinkscroll

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var faceLandmarker: FaceLandmarker
    private lateinit var blinkDetector: BlinkDetector
    private var scrollService: ReelScrollService? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // चेक करें कि Accessibility Service चालू है या नहीं
        if (!isAccessibilityServiceEnabled()) {
            Toast.makeText(this, "कृपया Accessibility Service चालू करें", Toast.LENGTH_LONG).show()
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            startActivity(intent)
        }

        // ब्लिंक डिटेक्टर सेटअप
        blinkDetector = BlinkDetector {
            scrollService?.scrollNextReel()
        }

        // MediaPipe Face Landmarker सेटअप
        setupFaceLandmarker()

        // CameraX परमिशन चेक
        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.CAMERA), 10
            )
        }
    }

    private fun setupFaceLandmarker() {
        // नोट: वास्तविक उपयोग के लिए face_landmarker.task मॉडल एसेट फ़ोल्डर में होना चाहिए
        try {
            val baseOptions = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build()
            val options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumFaces(1)
                .build()
            faceLandmarker = FaceLandmarker.createFromOptions(this, options)
        } catch (e: Exception) {
            // मॉडल फ़ाइल न होने पर लॉज़ या टोस्ट
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()

            val analysisUseCase = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysisUseCase.setAnalyzer(Executors.newSingleThreadExecutor()) { imageProxy ->
                val bitmap = imageProxy.toBitmap()
                val mpImage: MPImage = BitmapImageBuilder(bitmap).build()
                
                // फेस लैंडमार्क प्रोसेस करें
                val result = faceLandmarker.detectForVideo(mpImage, imageProxy.imageInfo.timestamp)
                result.faceLandmarks().firstOrNull()?.let { landmarks ->
                    val xs = FloatArray(landmarks.size)
                    val ys = FloatArray(landmarks.size)
                    landmarks.forEachIndexed { idx, landmark ->
                        xs[idx] = landmark.x()
                        ys[idx] = landmark.y()
                    }
                    blinkDetector.processLandmarks(xs, ys)
                }

                imageProxy.close()
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this, CameraSelector.DEFAULT_FRONT_CAMERA, analysisUseCase
                )
            } catch(exc: Exception) {
                exc.printStackTrace()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val am = getSystemService(ACCESSIBILITY_SERVICE) as android.view.accessibility.AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any { it.id.contains(packageName) }
    }

    private fun allPermissionsGranted() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
}
