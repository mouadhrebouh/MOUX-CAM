package com.mouxcam.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var status: TextView
    private lateinit var videoButton: Button

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    private var lensFacing = CameraSelector.LENS_FACING_BACK
    private var flashEnabled = false
    private var zoomRatio = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createInterface()

        if (hasPermissions()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                100
            )
        }
    }

    private fun createInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF080A0F.toInt())
        }

        val header = TextView(this).apply {
            text = "MOUX CAM AI PRO"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 18, 8, 14)
        }
        root.addView(header)

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        root.addView(
            previewView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )

        status = TextView(this).apply {
            text = "جاري تجهيز الكاميرا..."
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(8, 12, 8, 12)
        }
        root.addView(status)

        val zoomRow = makeRow()
        zoomRow.addView(makeButton("1x") { setZoom(1f) })
        zoomRow.addView(makeButton("2x") { setZoom(2f) })
        zoomRow.addView(makeButton("3x") { setZoom(3f) })
        root.addView(zoomRow)

        val mainRow = makeRow()
        mainRow.addView(makeButton("صورة") { takePhoto() })

        videoButton = makeButton("بدء الفيديو") {
            toggleVideo()
        }
        mainRow.addView(videoButton)

        mainRow.addView(makeButton("تبديل") {
            lensFacing =
                if (lensFacing == CameraSelector.LENS_FACING_BACK)
                    CameraSelector.LENS_FACING_FRONT
                else
                    CameraSelector.LENS_FACING_BACK
            startCamera()
        })
        root.addView(mainRow)

        val extraRow = makeRow()
        extraRow.addView(makeButton("الفلاش") {
            flashEnabled = !flashEnabled
            imageCapture?.flashMode =
                if (flashEnabled) ImageCapture.FLASH_MODE_ON
                else ImageCapture.FLASH_MODE_OFF
            Toast.makeText(
                this,
                if (flashEnabled) "الفلاش مفعّل" else "الفلاش متوقف",
                Toast.LENGTH_SHORT
            ).show()
        })

        extraRow.addView(makeButton("الثبات") {
            Toast.makeText(
                this,
                "سنفعّل تثبيت الفيديو بعد فحص دعم الهاتف",
                Toast.LENGTH_LONG
            ).show()
        })
        root.addView(extraRow)

        setContentView(root)
    }

    private fun makeRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(4, 5, 4, 10)
        }
    }

    private fun makeButton(
        label: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            textSize = 12f
            setOnClickListener { action() }
        }
    }

    private fun hasPermissions(): Boolean {
        return ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)

        future.addListener({
            try {
                val provider = future.get()

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(
                        if (flashEnabled) ImageCapture.FLASH_MODE_ON
                        else ImageCapture.FLASH_MODE_OFF
                    )
                    .build()

                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(Quality.HD)
                    )
                    .build()

                videoCapture = VideoCapture.withOutput(recorder)

                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                provider.unbindAll()

                camera = provider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture,
                    videoCapture
                )

                status.text = "MOUX CAM AI PRO • جاهزة للتصوير"
                setZoom(zoomRatio)

            } catch (e: Exception) {
                status.text = "تعذر تشغيل الكاميرا"
                Toast.makeText(
                    this,
                    e.localizedMessage ?: "Camera error",
                    Toast.LENGTH_LONG
                ).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun setZoom(value: Float) {
        val info = camera?.cameraInfo ?: return
        val min = info.zoomState.value?.minZoomRatio ?: 1f
        val max = info.zoomState.value?.maxZoomRatio ?: 1f
        zoomRatio = value.coerceIn(min, max)
        camera?.cameraControl?.setZoomRatio(zoomRatio)
    }

    private fun createFile(prefix: String, extension: String): File {
        val folder = File(getExternalFilesDir(null), "MouxCam")
        if (!folder.exists()) folder.mkdirs()

        val time = SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.US
        ).format(Date())

        return File(folder, "${prefix}_$time.$extension")
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return

        val file = createFile("IMG", "jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()

        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {

                override fun onImageSaved(
                    result: ImageCapture.OutputFileResults
                ) {
                    status.text = "تم حفظ الصورة"
                    Toast.makeText(
                        this@MainActivity,
                        file.absolutePath,
                        Toast.LENGTH_LONG
                    ).show()
                }

                override fun onError(exception: ImageCaptureException) {
                    status.text = "فشل التصوير"
                    Toast.makeText(
                        this@MainActivity,
                        exception.message ?: "Photo error",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    private fun toggleVideo() {
        if (recording != null) {
            recording?.stop()
            return
        }

        val capture = videoCapture ?: return
        val file = createFile("VID", "mp4")
        val options = FileOutputOptions.Builder(file).build()

        var pending = capture.output.prepareRecording(this, options)

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            pending = pending.withAudioEnabled()
        }

        recording = pending.start(
            ContextCompat.getMainExecutor(this)
        ) { event ->

            when (event) {
                is VideoRecordEvent.Start -> {
                    videoButton.text = "إيقاف الفيديو"
                    status.text = "جاري التسجيل..."
                }

                is VideoRecordEvent.Finalize -> {
                    recording = null
                    videoButton.text = "بدء الفيديو"

                    if (event.hasError()) {
                        status.text = "حدث خطأ أثناء التسجيل"
                    } else {
                        status.text = "تم حفظ الفيديو"
                        Toast.makeText(
                            this,
                            file.absolutePath,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == 100 && hasPermissions()) {
            startCamera()
        } else {
            Toast.makeText(
                this,
                "يجب السماح باستخدام الكاميرا",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onDestroy() {
        recording?.stop()
        super.onDestroy()
    }
}
