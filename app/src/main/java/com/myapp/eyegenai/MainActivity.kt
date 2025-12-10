package com.myapp.eyegenai

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

private const val TAG = "MainActivity"

class MainActivity : ComponentActivity() {

    // gallery picker (GetContent -> single image)
    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) {
            Log.i(TAG, "No image selected")
            return@registerForActivityResult
        }
        // handle the selected image on background thread
        lifecycleScope.launch(Dispatchers.IO) {
            handlePickedImageUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Compose UI entrypoint (keep your app navigation as before)
        setContent {
            AppNavRoot()
        }

        // Request permissions if needed (simple approach; adjust for Android 13+ if required)
        requestStoragePermissionIfNeeded()

        // Example: debug-check native dataset & first image (non-blocking)
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val size = NativeOdir.nativeGetDatasetSize()
                Log.i(TAG, "Native dataset size: $size")

                if (size > 0) {
                    val path = NativeOdir.nativeGetImagePath(0)
                    Log.i(TAG, "Native image path[0]: $path")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Native debug check failed", t)
            }
        }
    }

    // Call this to open the gallery
    fun openGalleryToPickImage() {
        // MIME type image/*
        pickImageLauncher.launch("image/*")
    }

    private fun requestStoragePermissionIfNeeded() {
        val needed = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> Manifest.permission.READ_MEDIA_IMAGES
            else -> Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, needed) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(needed), 1234)
        }
    }

    /**
     * Save picked Uri to a temp file and call native methods to test existence + inference.
     */
    private suspend fun handlePickedImageUri(uri: Uri) {
        try {
            val temp = produceTempFileFromUri(uri) ?: run {
                Log.e(TAG, "Failed to produce temp file from Uri")
                return
            }

            Log.i(TAG, "Saved temp file: ${temp.absolutePath} exists=${temp.exists()} len=${temp.length()}")

            // Call native functions (via NativeOdir wrapper)
            val existsNative = NativeOdir.nativeFileExists(temp.absolutePath)
            Log.i(TAG, "nativeFileExists -> $existsNative")

            val rc = NativeOdir.nativeInferOnImagePath(temp.absolutePath, 0)
            Log.i(TAG, "nativeInferOnImagePath -> rc=$rc")

            if (rc == 0) {
                val result = NativeOdir.nativeGetResult(0)
                val conf = NativeOdir.nativeGetConfidence(0)
                Log.i(TAG, "Native inference result='$result' conf=$conf")
            } else {
                Log.w(TAG, "Native inference returned code $rc")
            }
        } catch (e: Exception) {
            Log.e(TAG, "handlePickedImageUri error: ${e.message}", e)
        }
    }

    /**
     * Create a temporary file in cache from the provided Uri.
     * Returns the File or null on failure.
     */
    private fun produceTempFileFromUri(uri: Uri): File? {
        try {
            contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return null
                val temp = File(cacheDir, "temp_in.jpg")
                FileOutputStream(temp).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                return temp
            } ?: run {
                Log.e(TAG, "openInputStream returned null for uri=$uri")
                return null
            }
        } catch (e: Exception) {
            Log.e(TAG, "produceTempFileFromUri failed: ${e.message}", e)
            return null
        }
    }
}
