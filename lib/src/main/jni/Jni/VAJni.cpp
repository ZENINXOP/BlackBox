// Telegram - @ZENINXOP
#include <elf.h>
//
// VirtualApp Native Project
//
#include <Foundation/IOUniformer.h>
#include "ALog.h"
#include <ctime>
#include "VAJni.h"

jclass nativeEngineClass = nullptr;
JavaVM *g_vm = nullptr;

static void jni_nativeLaunchEngine(JNIEnv *env, jclass clazz, jobjectArray javaMethods,
                                   jstring packageName,
                                   jboolean isArt, jint apiLevel, jint cameraMethodType) {
    hookAndroidVM(env, javaMethods, packageName, isArt, apiLevel, cameraMethodType);
}

static void jni_disableJit(JNIEnv *env, jclass clazz, jint apiLevel) {
    disableJit(apiLevel);
}

static void jni_nativeEnableIORedirect(JNIEnv *env, jclass, jstring selfSoPath, jint apiLevel,
                                       jint preview_api_level) {
    ScopeUtfString so_path(env, selfSoPath);
    IOUniformer::startUniformer(so_path.c_str(), apiLevel, preview_api_level);
}

static void jni_nativeIOWhitelist(JNIEnv *env, jclass jclazz, jstring _path) {
    ScopeUtfString path(env, _path);
    IOUniformer::whitelist(path.c_str());
}

static void jni_nativeIOForbid(JNIEnv *env, jclass jclazz, jstring _path) {
    ScopeUtfString path(env, _path);
    IOUniformer::forbid(path.c_str());
}


static void jni_nativeIORedirect(JNIEnv *env, jclass jclazz, jstring origPath, jstring newPath) {
    ScopeUtfString orig_path(env, origPath);
    ScopeUtfString new_path(env, newPath);
    IOUniformer::redirect(orig_path.c_str(), new_path.c_str());
}

static jstring jni_nativeGetRedirectedPath(JNIEnv *env, jclass jclazz, jstring origPath) {
    ScopeUtfString orig_path(env, origPath);
    const char *redirected_path = IOUniformer::query(orig_path.c_str());
    if (redirected_path != NULL) {
        return env->NewStringUTF(redirected_path);
    }
    return NULL;
}

static jstring jni_nativeReverseRedirectedPath(JNIEnv *env, jclass jclazz, jstring redirectedPath) {
    ScopeUtfString redirected_path(env, redirectedPath);
    const char *orig_path = IOUniformer::reverse(redirected_path.c_str());
    return env->NewStringUTF(orig_path);
}

const char hexcode[] = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E',
                        'F'};

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *) {
    g_vm = vm;
    JNIEnv* env;
    if (vm->GetEnv((void **) &env, JNI_VERSION_1_6) != JNI_OK) {
        return -1;
    }

    jclass localClass = env->FindClass("com/lody/virtual/client/NativeEngine");
    if (!localClass) {
        return -1;
    }
    nativeEngineClass = (jclass) env->NewGlobalRef(localClass);
    env->DeleteLocalRef(localClass);

    JNINativeMethod methods[] = {
        {"nativeEnableIORedirect", "(Ljava/lang/String;II)V", (void*)jni_nativeEnableIORedirect},
        {"nativeIOWhitelist", "(Ljava/lang/String;)V", (void*)jni_nativeIOWhitelist},
        {"nativeIOForbid", "(Ljava/lang/String;)V", (void*)jni_nativeIOForbid},
        {"nativeIORedirect", "(Ljava/lang/String;Ljava/lang/String;)V", (void*)jni_nativeIORedirect},
        {"nativeGetRedirectedPath", "(Ljava/lang/String;)Ljava/lang/String;", (void*)jni_nativeGetRedirectedPath},
        {"nativeReverseRedirectedPath", "(Ljava/lang/String;)Ljava/lang/String;", (void*)jni_nativeReverseRedirectedPath},
        {"nativeLaunchEngine", "([Ljava/lang/Object;Ljava/lang/String;ZII)V", (void*)jni_nativeLaunchEngine},
        {"disableJit", "(I)V", (void*)jni_disableJit}
    };

    if (env->RegisterNatives(nativeEngineClass, methods, sizeof(methods)/sizeof(methods[0])) < 0) {
        return -1;
    }

    return JNI_VERSION_1_6;
}

JNIEXPORT void JNICALL JNI_OnUnload(JavaVM* vm, void* reserved) {
    JNIEnv* env;
    if (vm->GetEnv((void **) &env, JNI_VERSION_1_6) == JNI_OK) {
        if (nativeEngineClass) {
            env->DeleteGlobalRef(nativeEngineClass);
            nativeEngineClass = nullptr;
        }
    }
}

extern "C" __attribute__((constructor)) void _init(void) {
    IOUniformer::init_env_before_all();
}
