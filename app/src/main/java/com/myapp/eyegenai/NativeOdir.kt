package com.myapp.eyegenai

/**
 * Lightweight Kotlin wrapper for native functions.
 *
 * IMPORTANT:
 *  - The native library name below must match your built .so (without "lib" prefix / ".so" suffix).
 *    Example: libnative-lib.so  -> System.loadLibrary("native-lib")
 *  - The native side must register functions with the same signatures (JNINativeMethod entries or properly-named JNI_... functions).
 */
object NativeOdir {
    init {
        try {
            System.loadLibrary("native-lib") // <-- change if your .so has a different name (e.g. "odir_native")
        } catch (t: Throwable) {
            // Loading failure will be visible in logcat; keep it non-fatal in dev builds
            android.util.Log.e("NativeOdir", "System.loadLibrary failed: ${t.message}", t)
        }
    }

    // Lifecycle
    @JvmStatic external fun nativeInit(datasetDir: String?): Int
    @JvmStatic external fun nativeLoadManifest(manifestPath: String?): Int
    @JvmStatic external fun nativeRelease()
    @JvmStatic external fun nativeGetDatasetSize(): Int
    @JvmStatic external fun nativeGetImagePath(idx: Int): String?
    @JvmStatic external fun nativeGetLabel(idx: Int): String?
    @JvmStatic external fun nativeGetFullImagePath(idx: Int): String?
    @JvmStatic external fun nativeFileExists(path: String?): Boolean
    @JvmStatic external fun nativeInferOnImagePath(path: String?, resultIndex: Int): Int
    @JvmStatic external fun nativeInferIndex(index: Int): Int
    @JvmStatic external fun nativeInferBatch(start: Int, count: Int): Int
    @JvmStatic external fun nativeGetResult(index: Int): String?
    @JvmStatic external fun nativeGetConfidence(index: Int): Float

}
