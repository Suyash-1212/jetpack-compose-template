package com.ferhatozcelik.jetpackcomposetemplate.ui.activitys
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                FilmCameraApp()
            }
        }
    }
}

@Composable
fun FilmCameraApp() {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var capturedPhoto by remember { mutableStateOf<Bitmap?>(null) }

    if (!hasPermission) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Please allow camera access to use the app.")
        }
    } else if (capturedPhoto == null) {
        CameraScreen(onPhotoTaken = { bitmap -> capturedPhoto = bitmap })
    } else {
        EditorScreen(
            photo = capturedPhoto!!,
            onRetake = { capturedPhoto = null }
        )
    }
}

@Composable
fun CameraScreen(onPhotoTaken: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val imageCapture = remember { ImageCapture.Builder().build() }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // 1. Live Camera Feed
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture
                    )
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        // 2. Rule of Thirds Framing Grid
        Canvas(modifier = Modifier.fillMaxSize()) {
            val lineColor = Color.White.copy(alpha = 0.45f)
            val stroke = 2f
            // Vertical lines
            drawLine(lineColor, Offset(size.width / 3, 0f), Offset(size.width / 3, size.height), stroke)
            drawLine(lineColor, Offset(size.width * 2 / 3, 0f), Offset(size.width * 2 / 3, size.height), stroke)
            // Horizontal lines
            drawLine(lineColor, Offset(0f, size.height / 3), Offset(size.width, size.height / 3), stroke)
            drawLine(lineColor, Offset(0f, size.height * 2 / 3), Offset(size.width, size.height * 2 / 3), stroke)
        }

        // 3. Shutter Button
        Button(
            onClick = {
                imageCapture.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            val rotatedBitmap = image.toBitmap().rotate(image.imageInfo.rotationDegrees)
                            image.close()
                            onPhotoTaken(rotatedBitmap)
                        }
                        override fun onError(exception: ImageCaptureException) {
                            exception.printStackTrace()
                        }
                    }
                )
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp)
                .size(76.dp)
        ) {}
    }
}

@Composable
fun EditorScreen(photo: Bitmap, onRetake: () -> Unit) {
    var selectedFilter by remember { mutableStateOf("Normal") }

    // Film look color matrices
    val colorMatrix = when (selectedFilter) {
        "Warm Film" -> ColorMatrix(
            floatArrayOf(
                1.15f, 0f, 0f, 0f, 10f,   // Boost Reds
                0f, 1.05f, 0f, 0f, 5f,    // Slight Green
                0f, 0f, 0.85f, 0f, -10f,  // Pull Blues back for warmth
                0f, 0f, 0f, 1f, 0f
            )
        )
        "B&W" -> ColorMatrix().apply { setToSaturation(0f) }
        else -> ColorMatrix() // Normal
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Photo Preview with Film Look applied
        Image(
            bitmap = photo.asImageBitmap(),
            contentDescription = "Captured Photo",
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.colorMatrix(colorMatrix),
            modifier = Modifier.weight(1f).fillMaxWidth()
        )

        // Filter Buttons
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf("Normal", "Warm Film", "B&W").forEach { filterName ->
                Button(
                    onClick = { selectedFilter = filterName },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedFilter == filterName) Color.White else Color.DarkGray,
                        contentColor = if (selectedFilter == filterName) Color.Black else Color.White
                    )
                ) {
                    Text(filterName)
                }
            }
        }

        // Retake Button
        TextButton(
            onClick = onRetake,
            modifier = Modifier.padding(bottom = 24.dp)
        ) {
            Text("Retake Photo", color = Color.White)
        }
    }
}

// Helper to keep the photo upright
fun Bitmap.rotate(degrees: Int): Bitmap {
    val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
}

