package com.myapp.eyegenai

object NativeCheck {
    init {
        try {
            System.loadLibrary("native-lib")
            android.util.Log.i("NativeCheck", "System.loadLibrary(native-lib) succeeded")
        } catch (e: Throwable) {
            android.util.Log.e("NativeCheck", "System.loadLibrary failed: ${e.message}")
        }
    }
    // declare a small native method that must exist in native_api.cpp (or comment if not)
    external fun nativeDummy(): Int
}
