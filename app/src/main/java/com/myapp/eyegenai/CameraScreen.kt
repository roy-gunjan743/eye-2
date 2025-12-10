package com.myapp.eyegenai

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
fun CameraScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* re-check below */ }
    )

    var hasCamPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }

    // Request permission at first start if not granted
    LaunchedEffect(Unit) {
        if (!hasCamPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // CameraX UI refs (explicit typed state)
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }

    // UI state
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var topLabel by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    // camera executor
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }

    // Bind CameraX when preview view becomes available and permission granted
    LaunchedEffect(previewViewRef, hasCamPermission) {
        hasCamPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        val pv = previewViewRef
        if (hasCamPermission && pv != null) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            try {
                val cameraProvider = withContext(Dispatchers.IO) { cameraProviderFuture.get() }
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }

                val rotation = pv.display?.rotation ?: Surface.ROTATION_0

                val imageCapture = ImageCapture.Builder()
                    .setTargetRotation(rotation)
                    .build()
                imageCaptureRef = imageCapture

                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // saved file path triggers post processing (camera capture)
    var savedFilePath by remember { mutableStateOf<String?>(null) }

    // -- Gallery picker state (GetContent) --
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedUri = uri
    }

    // Local function to capture photo (avoids labeled-return issues)
    fun capturePhoto() {
        val imageCapture = imageCaptureRef
        if (imageCapture == null) return

        val photoFile = File(context.cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
        loading = true

        imageCapture.takePicture(
            outputOptions,
            cameraExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    savedFilePath = photoFile.absolutePath
                }

                override fun onError(exception: ImageCaptureException) {
                    exception.printStackTrace()
                    loading = false
                }
            }
        )
    }

    // UI
    Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (!hasCamPermission) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Camera permission required.")
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("Grant Permission")
                    }
                }
            } else {
                AndroidView(factory = { ctx ->
                    PreviewView(ctx).also { pv ->
                        pv.scaleType = PreviewView.ScaleType.FILL_CENTER
                        previewViewRef = pv
                    }
                }, modifier = Modifier.fillMaxSize())
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Row: Capture + Choose from Gallery buttons
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { capturePhoto() }, modifier = Modifier.size(72.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(imageVector = Icons.Default.Camera, contentDescription = "Capture", modifier = Modifier.padding(12.dp))
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Button(onClick = { pickImageLauncher.launch("image/*") }) {
                    Text("Choose from gallery")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (loading) CircularProgressIndicator() else topLabel?.let { Text("Prediction: $it") }

            Spacer(modifier = Modifier.height(8.dp))

            capturedBitmap?.let { bmp ->
                Image(bitmap = bmp.asImageBitmap(), contentDescription = "Captured", modifier = Modifier
                    .height(160.dp)
                    .fillMaxWidth())
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(onClick = { onBack() }) { Text("Back") }
        }
    }

    // React to savedFilePath -> decode file & run model (camera capture)
    LaunchedEffect(savedFilePath) {
        val path = savedFilePath
        if (path != null) {
            try {
                val bmp: Bitmap? = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(path) }
                capturedBitmap = bmp
                if (bmp != null) {
                    val labels = EyeDiseaseModel.loadLabels(context)
                    val probs = withContext(Dispatchers.Default) {
                        EyeDiseaseModel.runModel(context, bmp, "vgg16_rgb_float16.tflite")
                    }
                    topLabel = EyeDiseaseModel.getTopPrediction(probs, labels)
                } else {
                    topLabel = "Failed to decode image"
                }
            } catch (e: Exception) {
                e.printStackTrace()
                topLabel = "Error processing image"
            } finally {
                loading = false
                try { File(path).delete() } catch (_: Exception) {}
                savedFilePath = null
            }
        }
    }

    // React to selectedUri -> load bitmap & run model (gallery pick)
    LaunchedEffect(selectedUri) {
        val uri = selectedUri
        if (uri != null) {
            loading = true
            try {
                val bmp: Bitmap? = withContext(Dispatchers.IO) { loadBitmapFromUri(context, uri) }
                capturedBitmap = bmp
                if (bmp != null) {
                    val labels = EyeDiseaseModel.loadLabels(context)
                    val probs = withContext(Dispatchers.Default) {
                        EyeDiseaseModel.runModel(context, bmp, "vgg16_rgb_float16.tflite")
                    }
                    topLabel = EyeDiseaseModel.getTopPrediction(probs, labels)
                } else {
                    topLabel = "Failed to load image"
                }
            } catch (e: Exception) {
                e.printStackTrace()
                topLabel = "Error processing image"
            } finally {
                loading = false
                selectedUri = null
            }
        }
    }

    // cleanup camera executor
    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }
}

/**
 * Helper to load a Bitmap from a Uri (works on all API levels).
 * Safe to call from IO dispatcher.
 */
suspend fun loadBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src)
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
