// native_api.cpp
#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <android/log.h>
#include <sys/stat.h>
#include <cerrno>        // prefer c++ header
#include <cstring>

#include "odir_dataset_filenames.h" // keep if you have it; else remove

#define TAG "NativeODIR"
#define NLOGI(...) ((void)__android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__))
#define NLOGE(...) ((void)__android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__))

// Global storage
static std::mutex g_mutex;
static std::vector<std::string> g_results;
static std::vector<float> g_confidences;
static int g_datasetSize = 0;

// Helper
static std::string toStdString(JNIEnv* env, jstring s) {
    if (!s) return std::string();
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string out = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

// -----------------------------
// Prototypes (MUST be before methods[])
// Note: functions use jclass because these are static native methods.
// If your Java/Kotlin declares instance methods (non-static), change jclass -> jobject
// -----------------------------
static jint JNICALL nativeInit(JNIEnv* env, jclass clazz, jstring datasetDir);
static jint JNICALL nativeLoadManifest(JNIEnv* env, jclass clazz, jstring manifest);
static void JNICALL nativeRelease(JNIEnv* env, jclass clazz);
static jint JNICALL nativeGetDatasetSize(JNIEnv* env, jclass clazz);
static jstring JNICALL nativeGetImagePath(JNIEnv* env, jclass clazz, jint idx);
static jstring JNICALL nativeGetLabel(JNIEnv* env, jclass clazz, jint idx);
static jstring JNICALL nativeGetFullImagePath(JNIEnv* env, jclass clazz, jint idx);
static jboolean JNICALL nativeFileExists(JNIEnv* env, jclass clazz, jstring path);
static jint JNICALL nativeInferOnImagePath(JNIEnv* env, jclass clazz, jstring path, jint resultIndex);
static jint JNICALL nativeInferIndex(JNIEnv* env, jclass clazz, jint index);
static jint JNICALL nativeInferBatch(JNIEnv* env, jclass clazz, jint start, jint count);
static jstring JNICALL nativeGetResult(JNIEnv* env, jclass clazz, jint index);
static jfloat JNICALL nativeGetConfidence(JNIEnv* env, jclass clazz, jint index);

// -----------------------------
// Implementations (simple stubs)
// -----------------------------
static jint JNICALL nativeInit(JNIEnv* /*env*/, jclass /*clazz*/, jstring /*datasetDir*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
#ifdef ODIR_DATASET_SIZE
    g_datasetSize = ODIR_DATASET_SIZE;
#else
    g_datasetSize = 100;
#endif
    g_results.assign(g_datasetSize, "");
    g_confidences.assign(g_datasetSize, 0.0f);
    NLOGI("nativeInit: datasetSize=%d", g_datasetSize);
    return 0;
}

static jint JNICALL nativeLoadManifest(JNIEnv* env, jclass /*clazz*/, jstring manifest) {
    std::string m = toStdString(env, manifest);
    NLOGI("nativeLoadManifest: manifest='%s'", m.c_str());
    // stub
    return 0;
}

static void JNICALL nativeRelease(JNIEnv* /*env*/, jclass /*clazz*/) {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_results.clear();
    g_confidences.clear();
    g_datasetSize = 0;
    NLOGI("nativeRelease called");
}

static jint JNICALL nativeGetDatasetSize(JNIEnv* /*env*/, jclass /*clazz*/) {
    return g_datasetSize;
}

static jstring JNICALL nativeGetImagePath(JNIEnv* env, jclass /*clazz*/, jint idx) {
#ifdef ODIR_IMAGE_PATHS
    if (idx < 0 || idx >= ODIR_DATASET_SIZE) return nullptr;
    return env->NewStringUTF(ODIR_IMAGE_PATHS[idx]);
#else
    if (idx < 0) return nullptr;
    std::string s = "image_" + std::to_string(idx) + ".jpg";
    return env->NewStringUTF(s.c_str());
#endif
}

static jstring JNICALL nativeGetLabel(JNIEnv* env, jclass /*clazz*/, jint idx) {
#ifdef ODIR_LABELS
    if (idx < 0 || idx >= ODIR_DATASET_SIZE) return nullptr;
    return env->NewStringUTF(ODIR_LABELS[idx]);
#else
    std::string s = "label_" + std::to_string(idx);
    return env->NewStringUTF(s.c_str());
#endif
}

static jstring JNICALL nativeGetFullImagePath(JNIEnv* env, jclass /*clazz*/, jint idx) {
    std::string base = "/sdcard/ODIR5K/images/";
    std::string s = base + "image_" + std::to_string(idx) + ".jpg";
    return env->NewStringUTF(s.c_str());
}

static jboolean JNICALL nativeFileExists(JNIEnv* env, jclass /*clazz*/, jstring pathj) {
    std::string path = toStdString(env, pathj);
    struct stat st{};                // initialize to silence warnings
    int r = stat(path.c_str(), &st);
    if (r == 0) {
        NLOGI("nativeFileExists: %s exists (size=%lld)", path.c_str(), (long long)st.st_size);
        return JNI_TRUE;
    } else {
        NLOGE("nativeFileExists: stat failed for %s errno=%d", path.c_str(), errno);
        return JNI_FALSE;
    }
}

static jint JNICALL nativeInferOnImagePath(JNIEnv* env, jclass /*clazz*/, jstring pathj, jint resultIndex) {
    std::lock_guard<std::mutex> lock(g_mutex);
    std::string path = toStdString(env, pathj);
    if (resultIndex < 0) return -1;
    if ((int)g_results.size() <= resultIndex) {
        g_results.resize(resultIndex + 1);
        g_confidences.resize(resultIndex + 1);
    }
    // stub: store basename as prediction
    size_t p = path.find_last_of("/\\");
    std::string name = (p == std::string::npos) ? path : path.substr(p + 1);
    g_results[resultIndex] = std::string("pred:") + name;
    g_confidences[resultIndex] = 0.75f;
    NLOGI("nativeInferOnImagePath: %s -> %s", path.c_str(), g_results[resultIndex].c_str());
    return 0;
}

static jint JNICALL nativeInferIndex(JNIEnv* /*env*/, jclass /*clazz*/, jint /*index*/) {
    // stub
    return 0;
}

static jint JNICALL nativeInferBatch(JNIEnv* /*env*/, jclass /*clazz*/, jint /*start*/, jint /*count*/) {
    // stub
    return 0;
}

static jstring JNICALL nativeGetResult(JNIEnv* env, jclass /*clazz*/, jint index) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (index < 0 || index >= (int)g_results.size()) return nullptr;
    return env->NewStringUTF(g_results[index].c_str());
}

static jfloat JNICALL nativeGetConfidence(JNIEnv* /*env*/, jclass /*clazz*/, jint index) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (index < 0 || index >= (int)g_confidences.size()) return 0.0f;
    return g_confidences[index];
}

// -----------------------------
// JNINativeMethod registration table
// -----------------------------
static JNINativeMethod methods[] = {
        {"nativeInit", "(Ljava/lang/String;)I", (void*)nativeInit},
        {"nativeLoadManifest", "(Ljava/lang/String;)I", (void*)nativeLoadManifest},
        {"nativeRelease", "()V", (void*)nativeRelease},
        {"nativeGetDatasetSize", "()I", (void*)nativeGetDatasetSize},
        {"nativeGetImagePath", "(I)Ljava/lang/String;", (void*)nativeGetImagePath},
        {"nativeGetLabel", "(I)Ljava/lang/String;", (void*)nativeGetLabel},
        {"nativeGetFullImagePath", "(I)Ljava/lang/String;", (void*)nativeGetFullImagePath},
        {"nativeFileExists", "(Ljava/lang/String;)Z", (void*)nativeFileExists},
        {"nativeInferOnImagePath", "(Ljava/lang/String;I)I", (void*)nativeInferOnImagePath},
        {"nativeInferIndex", "(I)I", (void*)nativeInferIndex},
        {"nativeInferBatch", "(II)I", (void*)nativeInferBatch},
        {"nativeGetResult", "(I)Ljava/lang/String;", (void*)nativeGetResult},
        {"nativeGetConfidence", "(I)F", (void*)nativeGetConfidence},
};

// -----------------------------
// JNI_OnLoad
// -----------------------------
extern "C"
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    JNIEnv* env = nullptr;
    if (vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;

    const char* kClassPath = "com/myapp/eyegenai/NativeOdir";
    jclass clazz = env->FindClass(kClassPath);
    if (!clazz) {
        NLOGE("JNI_OnLoad: could not find class %s", kClassPath);
        return JNI_ERR;
    }

    int methodsCount = static_cast<int>(sizeof(methods) / sizeof(methods[0]));
    if (env->RegisterNatives(clazz, methods, methodsCount) != 0) {
        NLOGE("JNI_OnLoad: RegisterNatives FAILED");
        return JNI_ERR;
    }

    NLOGI("JNI_OnLoad: registered %d native methods", methodsCount);
    return JNI_VERSION_1_6;
}
