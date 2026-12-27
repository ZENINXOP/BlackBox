// Telegram - @ZENINXOP
//
// VirtualApp Native Project
//
#include <unistd.h>
#include <string.h>
#include <Jni/VAJni.h>
#include <Substrate/CydiaSubstrate.h>
#include "VMPatch.h"
#include "JniHook.h"
#include "fake_dlfcn.h"


JNIEnv* getEnv() {
    JNIEnv* env = nullptr;
    if (g_vm == nullptr) {
        return nullptr;
    }
    jint result = g_vm->GetEnv((void**)&env, JNI_VERSION_1_6);
    if (result == JNI_EDETACHED) {
#ifdef __ANDROID__
        g_vm->AttachCurrentThread(&env, nullptr);
#else
        g_vm->AttachCurrentThread((void**)&env, nullptr);
#endif
    }
    return env;
}

namespace FunctionDef {
    typedef void (*Function_DalvikBridgeFunc)(const void **, void *, const void *, void *);

    typedef jobject (*Function_openDexNativeFunc)(JNIEnv *, jclass, jstring, jstring, jint);

    typedef jobject (*Native_openDexNativeFunc_N)(JNIEnv *, jclass, jstring, jstring, jint, jobject,
                                                  jobject);


    typedef jint (*Function_cameraNativeSetupFunc_T1)(JNIEnv *, jobject, jobject, jint, jstring);

    typedef jint (*Function_cameraNativeSetupFunc_T2)(JNIEnv *, jobject, jobject, jint, jint,
                                                      jstring);

    typedef jint (*Function_cameraNativeSetupFunc_T3)(JNIEnv *, jobject, jobject, jint, jint,
                                                      jstring,
                                                      jboolean);

    typedef jint (*Function_cameraNativeSetupFunc_T4)(JNIEnv *, jobject, jobject, jint, jstring,
                                                      jboolean);

    typedef jint (*Function_getCallingUid)(JNIEnv *, jclass);

    typedef jint (*Function_audioRecordNativeCheckPermission)(JNIEnv *, jobject, jstring);
}

using namespace FunctionDef;


static struct {

    bool is_art;
    int native_offset;
    bool translation_layer;  // true when running on binary translation (e.g. Berberis on x86_64 emulator)
    char *host_packageName;
    jint api_level;
    jmethodID method_onGetCallingUid;
    jmethodID method_onOpenDexFileNative;

    void *art_work_around_app_jni_bugs;

    char *(*GetCstrFromString)(void *);

    void *(*GetStringFromCstr)(const char *);

    int (*native_getCallingUid)(int);

    int (*IPCThreadState_self)(void);

    Function_getCallingUid jni_orig_getCallingUid;
    Function_DalvikBridgeFunc orig_cameraNativeSetup_dvm;

    int cameraMethodType;
    union {
        Function_cameraNativeSetupFunc_T1 t1;
        Function_cameraNativeSetupFunc_T2 t2;
        Function_cameraNativeSetupFunc_T3 t3;
        Function_cameraNativeSetupFunc_T4 t4;
    } orig_native_cameraNativeSetupFunc;

    Function_DalvikBridgeFunc orig_openDexFile_dvm;
    union {
        Function_openDexNativeFunc beforeN;
        Native_openDexNativeFunc_N afterN;
    } orig_openDexNativeFunc_art;

    Function_audioRecordNativeCheckPermission orig_audioRecordNativeCheckPermission;

} patchEnv;


/**
 * Hook for Binder.getCallingUid().
 * On Android 14+, this method is @CriticalNative: ART does NOT pass JNIEnv* or jclass.
 * The env/clazz parameters may be garbage — never dereference them.
 * Always use getEnv() for a real JNIEnv*.
 * When forwarding to the original, passing garbage env/clazz is safe because
 * the original also just calls IPCThreadState::self()->getCallingUid().
 */
static jclass g_BinderInvocationStub_class = nullptr;
static jmethodID g_getBaseBinder_method = nullptr;
static void* (*orig_ibinderForJavaObject)(JNIEnv* env, jobject obj) = nullptr;

static void* new_ibinderForJavaObject(JNIEnv* env, jobject obj) {
    if (obj != nullptr && g_BinderInvocationStub_class != nullptr && g_getBaseBinder_method != nullptr) {
        if (env->IsInstanceOf(obj, g_BinderInvocationStub_class)) {
            jobject baseBinder = env->CallObjectMethod(obj, g_getBaseBinder_method);
            if (baseBinder != nullptr) {
                void* res = orig_ibinderForJavaObject(env, baseBinder);
                env->DeleteLocalRef(baseBinder);
                return res;
            }
        }
    }
    return orig_ibinderForJavaObject(env, obj);
}


static jint getCallingUid_hook_critical() {
    jint uid;
    if (patchEnv.jni_orig_getCallingUid != NULL) {
        // Under @CriticalNative, calling the original requires no params
        uid = ((jint (*)())patchEnv.jni_orig_getCallingUid)();
    } else if (patchEnv.IPCThreadState_self != NULL && patchEnv.native_getCallingUid != NULL) {
        uid = patchEnv.native_getCallingUid(patchEnv.IPCThreadState_self());
    } else {
        uid = getuid();
    }
    if (nativeEngineClass != NULL && patchEnv.method_onGetCallingUid != NULL) {
        JNIEnv *real_env = getEnv();
        uid = real_env->CallStaticIntMethod(
                nativeEngineClass, patchEnv.method_onGetCallingUid, uid);
    }
    return uid;
}

static jint getCallingUid_hook_normal(JNIEnv *env, jclass clazz) {
    jint uid;
    if (patchEnv.is_art) {
        if (patchEnv.jni_orig_getCallingUid != NULL) {
            uid = patchEnv.jni_orig_getCallingUid(env, clazz);
        } else if (patchEnv.IPCThreadState_self != NULL && patchEnv.native_getCallingUid != NULL) {
            uid = patchEnv.native_getCallingUid(patchEnv.IPCThreadState_self());
        } else {
            uid = getuid();
        }
    } else {
        uid = patchEnv.native_getCallingUid(patchEnv.IPCThreadState_self());
    }
    if (nativeEngineClass != NULL && patchEnv.method_onGetCallingUid != NULL) {
        JNIEnv *real_env = getEnv();
        uid = real_env->CallStaticIntMethod(
                nativeEngineClass, patchEnv.method_onGetCallingUid, uid);
    }
    return uid;
}


static jobject new_native_openDexNativeFunc(JNIEnv *env, jclass jclazz, jstring javaSourceName,
                                            jstring javaOutputName, jint options) {
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray array = env->NewObjectArray(2, stringClass, NULL);

    if (javaSourceName) {
        env->SetObjectArrayElement(array, 0, javaSourceName);
    }
    if (javaOutputName) {
        env->SetObjectArrayElement(array, 1, javaOutputName);
    }
    env->CallStaticVoidMethod(nativeEngineClass, patchEnv.method_onOpenDexFileNative, array);

    jstring newSource = (jstring) env->GetObjectArrayElement(array, 0);
    jstring newOutput = (jstring) env->GetObjectArrayElement(array, 1);

    return patchEnv.orig_openDexNativeFunc_art.beforeN(env, jclazz, newSource, newOutput,
                                                       options);
}

static jobject new_native_openDexNativeFunc_N(JNIEnv *env, jclass jclazz, jstring javaSourceName,
                                              jstring javaOutputName, jint options, jobject loader,
                                              jobject elements) {
    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray array = env->NewObjectArray(2, stringClass, NULL);

    if (javaSourceName) {
        env->SetObjectArrayElement(array, 0, javaSourceName);
    }
    if (javaOutputName) {
        env->SetObjectArrayElement(array, 1, javaOutputName);
    }
    env->CallStaticVoidMethod(nativeEngineClass, patchEnv.method_onOpenDexFileNative, array);

    jstring newSource = (jstring) env->GetObjectArrayElement(array, 0);
    jstring newOutput = (jstring) env->GetObjectArrayElement(array, 1);

    return patchEnv.orig_openDexNativeFunc_art.afterN(env, jclazz, newSource, newOutput, options,
                                                      loader, elements);
}


static void
new_bridge_openDexNativeFunc(const void **args, void *pResult, const void *method, void *self) {

    JNIEnv *env = getEnv();

    const char *source = args[0] == NULL ? NULL : patchEnv.GetCstrFromString((void *) args[0]);
    const char *output = args[1] == NULL ? NULL : patchEnv.GetCstrFromString((void *) args[1]);

    jstring orgSource = source == NULL ? NULL : env->NewStringUTF(source);
    jstring orgOutput = output == NULL ? NULL : env->NewStringUTF(output);

    jclass stringClass = env->FindClass("java/lang/String");
    jobjectArray array = env->NewObjectArray(2, stringClass, NULL);
    if (orgSource) {
        env->SetObjectArrayElement(array, 0, orgSource);
    }
    if (orgOutput) {
        env->SetObjectArrayElement(array, 1, orgOutput);
    }
    env->CallStaticVoidMethod(nativeEngineClass, patchEnv.method_onOpenDexFileNative, array);

    jstring newSource = (jstring) env->GetObjectArrayElement(array, 0);
    jstring newOutput = (jstring) env->GetObjectArrayElement(array, 1);

    const char *_newSource = newSource == NULL ? NULL : env->GetStringUTFChars(newSource, NULL);
    const char *_newOutput = newOutput == NULL ? NULL : env->GetStringUTFChars(newOutput, NULL);

    args[0] = _newSource == NULL ? NULL : patchEnv.GetStringFromCstr(_newSource);
    args[1] = _newOutput == NULL ? NULL : patchEnv.GetStringFromCstr(_newOutput);

    if (source && orgSource) {
        env->ReleaseStringUTFChars(orgSource, source);
    }
    if (output && orgOutput) {
        env->ReleaseStringUTFChars(orgOutput, output);
    }

    patchEnv.orig_openDexFile_dvm(args, pResult, method, self);
}

static jint new_native_cameraNativeSetupFunc_T1(JNIEnv *env, jobject thiz, jobject camera_this,
                                                jint cameraId, jstring packageName) {

    jstring host = env->NewStringUTF(patchEnv.host_packageName);

    return patchEnv.orig_native_cameraNativeSetupFunc.t1(env, thiz, camera_this,
                                                         cameraId,
                                                         host);
}

static jint new_native_cameraNativeSetupFunc_T2(JNIEnv *env, jobject thiz, jobject camera_this,
                                                jint cameraId, jint halVersion,
                                                jstring packageName) {

    jstring host = env->NewStringUTF(patchEnv.host_packageName);

    return patchEnv.orig_native_cameraNativeSetupFunc.t2(env, thiz, camera_this, cameraId,
                                                         halVersion, host);
}

static jint new_native_cameraNativeSetupFunc_T3(JNIEnv *env, jobject thiz, jobject camera_this,
                                                jint cameraId, jint halVersion,
                                                jstring packageName, jboolean option) {

    jstring host = env->NewStringUTF(patchEnv.host_packageName);

    return patchEnv.orig_native_cameraNativeSetupFunc.t3(env, thiz, camera_this, cameraId,
                                                         halVersion, host, option);
}

static jint new_native_cameraNativeSetupFunc_T4(JNIEnv *env, jobject thiz, jobject camera_this,
                                                jint cameraId,
                                                jstring packageName, jboolean option) {

    jstring host = env->NewStringUTF(patchEnv.host_packageName);

    return patchEnv.orig_native_cameraNativeSetupFunc.t4(env, thiz, camera_this, cameraId, host,
                                                         option);
}


static jint
new_native_audioRecordNativeCheckPermission(JNIEnv *env, jobject thiz, jstring _packagename) {
    jstring host = env->NewStringUTF(patchEnv.host_packageName);
    return patchEnv.orig_audioRecordNativeCheckPermission(env, thiz, host);
}


static void
new_bridge_cameraNativeSetupFunc(const void **args, void *pResult, const void *method, void *self) {
    // args[0] = this
    switch (patchEnv.cameraMethodType) {
        case 1:
            args[4] = patchEnv.GetStringFromCstr(patchEnv.host_packageName);
            break;
        case 2:
            args[5] = patchEnv.GetStringFromCstr(patchEnv.host_packageName);
            break;
        case 3:
            args[5] = patchEnv.GetStringFromCstr(patchEnv.host_packageName);
            break;
        case 4:
            args[4] = patchEnv.GetStringFromCstr(patchEnv.host_packageName);
            break;
    }
    patchEnv.orig_cameraNativeSetup_dvm(args, pResult, method, self);
}

void mark() {
    // Do nothing
};

// Second probe function for snapshot-based offset measurement.
// Must have a different address from mark() so that re-registering
// nativeMark changes the JNI function pointer in the ArtMethod struct.
static void mark2() {
    volatile int dummy = 1;
    (void) dummy;
}

static size_t getArtMethodAddress(jobject javaMethod, jmethodID methodId) {
    if (patchEnv.api_level < 30) {
        return (size_t) methodId;
    } else {
        JNIEnv *env = getEnv();
        jclass executableClass = env->FindClass("java/lang/reflect/Executable");
        jfieldID artMethod = env->GetFieldID(executableClass, "artMethod", "J");
        jlong addr = env->GetLongField(javaMethod, artMethod);
        return addr;
    }
}

void measureNativeOffset(bool isArt) {

    JNIEnv *env = getEnv();
    jmethodID markMethod = env->GetStaticMethodID(nativeEngineClass, "nativeMark", "()V");

    jobject method = env->ToReflectedMethod(nativeEngineClass, markMethod, JNI_TRUE);
    size_t startAddress = (size_t) getArtMethodAddress(method, markMethod);
    size_t targetAddress = (size_t) mark;
    if (isArt && patchEnv.art_work_around_app_jni_bugs) {
        targetAddress = (size_t) patchEnv.art_work_around_app_jni_bugs;
    }

    int offset = 0;
    bool found = false;
    bool found_via_direct = false;

    // Strategy 1: Direct scan for target address (original approach)
    while (offset < 200) {
        if (*((size_t *) (startAddress + offset)) == targetAddress) {
            found = true;
            found_via_direct = true;
            ALOGI("measureNativeOffset: found via direct scan at offset %d (target=%p)",
                  offset, (void *) targetAddress);
            break;
        }
        offset += 4;
    }

    // Strategy 2: If art_work_around_app_jni_bugs was used, retry with raw mark address
    if (!found && isArt && patchEnv.art_work_around_app_jni_bugs) {
        targetAddress = (size_t) mark;
        offset = 0;
        while (offset < 200) {
            if (*((size_t *) (startAddress + offset)) == targetAddress) {
                found = true;
                found_via_direct = true;
                ALOGI("measureNativeOffset: found via raw mark address at offset %d", offset);
                break;
            }
            offset += 4;
        }
    }

    // Strategy 3: Snapshot comparison — handles binary translation layers
    // (e.g. Berberis on x86_64 emulators running ARM64 native code).
    // We re-register nativeMark with a different native function and find
    // which pointer-sized slot in the ArtMethod struct changed.
    if (!found && isArt) {
        ALOGI("measureNativeOffset: direct scans failed, trying snapshot comparison...");
        const int SCAN_SIZE = 384;
        uint8_t snapshot1[384];
        uint8_t snapshot2[384];

        // Snapshot current state (nativeMark -> mark)
        memcpy(snapshot1, (void *) startAddress, SCAN_SIZE);

        // Re-register nativeMark with a different native function
        JNINativeMethod nm2 = {(char *) "nativeMark", (char *) "()V", (void *) mark2};
        env->RegisterNatives(nativeEngineClass, &nm2, 1);

        // Snapshot new state (nativeMark -> mark2)
        memcpy(snapshot2, (void *) startAddress, SCAN_SIZE);

        // Find the changed pointer-sized slot.
        // Use pointer-aligned stepping to avoid false positives from
        // smaller metadata fields (method_index, hotness_count, etc.)
        // that may also change during RegisterNatives.
        int step = (int) sizeof(size_t);  // 8 on 64-bit, 4 on 32-bit
        for (int i = 0; i <= SCAN_SIZE - (int) sizeof(size_t); i += step) {
            size_t val1 = *(size_t *) (snapshot1 + i);
            size_t val2 = *(size_t *) (snapshot2 + i);
            if (val1 != val2 && val1 != 0 && val2 != 0) {
                offset = i;
                found = true;
                ALOGI("measureNativeOffset: found via snapshot diff at offset %d "
                      "(before=%p, after=%p)", offset, (void *) val1, (void *) val2);
                break;
            }
        }

        // Restore original registration
        JNINativeMethod nm_restore = {(char *) "nativeMark", (char *) "()V", (void *) mark};
        env->RegisterNatives(nativeEngineClass, &nm_restore, 1);
    }

    if (found) {
        patchEnv.native_offset = offset;
        patchEnv.translation_layer = !found_via_direct;
        ALOGI("measureNativeOffset: final offset = %d (startAddr=%p, translation_layer=%d)",
              offset, (void *) startAddress, patchEnv.translation_layer);
        if (patchEnv.translation_layer) {
            ALOGI("measureNativeOffset: detected binary translation layer, "
                  "will use RegisterNatives for hooks");
        }
        if (!isArt) {
            patchEnv.native_offset += (sizeof(int) + sizeof(void *));
        }
    } else {
        ALOGE("measureNativeOffset: FAILED to determine offset after all strategies "
              "(searched from %p for %p)", (void *) startAddress, (void *) targetAddress);
    }
}


inline void replaceGetCallingUid(jboolean isArt) {
    void* hook_fn = (void*) getCallingUid_hook_normal;
    if (patchEnv.api_level >= 34) {
        hook_fn = (void*) getCallingUid_hook_critical;
    }
    if (isArt) {
        JNIEnv *env = getEnv();
        JniHook::HookJniFun(env, "android/os/Binder", "getCallingUid", "()I",
                            hook_fn,
                            (void **) (&patchEnv.jni_orig_getCallingUid), true);
        ALOGI("replaceGetCallingUid: hooked binder via JniHook, orig=%p",
              (void *) patchEnv.jni_orig_getCallingUid);
    } else {
        JNIEnv *env = getEnv();
        jclass binderClass = env->FindClass("android/os/Binder");
        JNINativeMethod nm = {(char *) "getCallingUid", (char *) "()I", hook_fn};
        env->RegisterNatives(binderClass, &nm, 1);
        env->DeleteLocalRef(binderClass);
    }
}

inline void
replaceOpenDexFileMethod(jobject javaMethod, jboolean isArt, int apiLevel) {
    if (!javaMethod) {
        ALOGW("replaceOpenDexFileMethod: javaMethod is null, skipping");
        return;
    }

    JNIEnv *env = getEnv();

    if (!isArt) {
        // Dalvik path (legacy)
        jmethodID openDexNative = env->FromReflectedMethod(javaMethod);
        size_t mtd_openDexNative = (size_t) openDexNative;
        int nativeFuncOffset = patchEnv.native_offset;
        void **jniFuncPtr = (void **) (mtd_openDexNative + nativeFuncOffset);
        patchEnv.orig_openDexFile_dvm = (Function_DalvikBridgeFunc) (*jniFuncPtr);
        *jniFuncPtr = (void *) new_bridge_openDexNativeFunc;
        ALOGI("replaceOpenDexFileMethod: Dalvik hook installed");
        return;
    }

    // ART path
    if (apiLevel < 24) {
        JniHook::HookJniFun(env, javaMethod, (void *) new_native_openDexNativeFunc,
                            (void **) (&patchEnv.orig_openDexNativeFunc_art.beforeN), true);
        ALOGI("replaceOpenDexFileMethod: hooked openDexFileNative < N, orig=%p",
              (void *) patchEnv.orig_openDexNativeFunc_art.beforeN);
    } else {
        JniHook::HookJniFun(env, javaMethod, (void *) new_native_openDexNativeFunc_N,
                            (void **) (&patchEnv.orig_openDexNativeFunc_art.afterN), true);
        ALOGI("replaceOpenDexFileMethod: hooked openDexFileNative >= N, orig=%p",
              (void *) patchEnv.orig_openDexNativeFunc_art.afterN);
    }
}


inline void
replaceCameraNativeSetupMethod(jobject javaMethod, jboolean isArt, int apiLevel) {
    if (!javaMethod) {
        return;
    }

    JNIEnv *env = getEnv();

    if (!isArt) {
        jmethodID cameraNativeSetup = env->FromReflectedMethod(javaMethod);
        size_t mtd_cameraNativeSetup = (size_t) cameraNativeSetup;
        int nativeFuncOffset = patchEnv.native_offset;
        void **jniFuncPtr = (void **) (mtd_cameraNativeSetup + nativeFuncOffset);
        patchEnv.orig_cameraNativeSetup_dvm = (Function_DalvikBridgeFunc) (*jniFuncPtr);
        *jniFuncPtr = (void *) new_bridge_cameraNativeSetupFunc;
        return;
    }

    void *new_fun = nullptr;
    void **orig_fun = nullptr;

    switch (patchEnv.cameraMethodType) {
        case 1:
            new_fun = (void *) new_native_cameraNativeSetupFunc_T1;
            orig_fun = (void **) (&patchEnv.orig_native_cameraNativeSetupFunc.t1);
            break;
        case 2:
            new_fun = (void *) new_native_cameraNativeSetupFunc_T2;
            orig_fun = (void **) (&patchEnv.orig_native_cameraNativeSetupFunc.t2);
            break;
        case 3:
            new_fun = (void *) new_native_cameraNativeSetupFunc_T3;
            orig_fun = (void **) (&patchEnv.orig_native_cameraNativeSetupFunc.t3);
            break;
        case 4:
            new_fun = (void *) new_native_cameraNativeSetupFunc_T4;
            orig_fun = (void **) (&patchEnv.orig_native_cameraNativeSetupFunc.t4);
            break;
    }

    if (new_fun && orig_fun) {
        JniHook::HookJniFun(env, javaMethod, new_fun, orig_fun, false);
        ALOGI("replaceCameraNativeSetupMethod: hooked cameraNativeSetup via JniHook, orig=%p", *orig_fun);
    }
}


void
replaceAudioRecordNativeCheckPermission(jobject javaMethod, jboolean isArt, int api) {
    if (!javaMethod || !isArt) {
        return;
    }

    JNIEnv *env = getEnv();
    JniHook::HookJniFun(env, javaMethod, (void *) new_native_audioRecordNativeCheckPermission,
                        (void **) (&patchEnv.orig_audioRecordNativeCheckPermission), false);
    ALOGI("replaceAudioRecordNativeCheckPermission: hooked via JniHook, orig=%p",
          (void *) patchEnv.orig_audioRecordNativeCheckPermission);
}


/**
 * Only called once.
 * @param javaMethod Method from Java
 * @param isArt Dalvik or Art
 * @param apiLevel Api level from Java
 */
void hookAndroidVM(JNIEnv *env, jobjectArray javaMethods,
                   jstring packageName, jboolean isArt, jint apiLevel,
                   jint cameraMethodType) {

    JNINativeMethod methods[] = {
            NATIVE_METHOD((void *) mark, "nativeMark", "()V"),
    };
    if (env->RegisterNatives(nativeEngineClass, methods, 1) < 0) {
        return;
    }
    patchEnv.is_art = isArt;
    patchEnv.cameraMethodType = cameraMethodType;
    patchEnv.host_packageName = (char *) env->GetStringUTFChars(packageName,
                                                                NULL);
    patchEnv.api_level = apiLevel;

    // Load BinderInvocationStub class and method
    jclass local_class = env->FindClass("com/lody/virtual/client/hook/base/BinderInvocationStub");
    if (local_class != nullptr) {
        g_BinderInvocationStub_class = (jclass) env->NewGlobalRef(local_class);
        g_getBaseBinder_method = env->GetMethodID(g_BinderInvocationStub_class, "getBaseBinder", "()Landroid/os/IBinder;");
        env->DeleteLocalRef(local_class);
    }

    // Hook ibinderForJavaObject
    void* ibinderForJavaObject_addr = nullptr;
    void* handle = fake_dlopen("libandroid_runtime.so", RTLD_LAZY);
    if (handle) {
        // Try namespace-mangled name first
        ibinderForJavaObject_addr = fake_dlsym(handle, "_ZN7android20ibinderForJavaObjectEP7_JNIEnvP8_jobject");
        if (!ibinderForJavaObject_addr) {
            // Fall back to legacy global symbol
            ibinderForJavaObject_addr = fake_dlsym(handle, "_Z21ibinderForJavaObjectP7_JNIEnvP8_jobject");
        }
        fake_dlclose(handle);
    }
    if (!ibinderForJavaObject_addr) {
        // Fallback 1: standard dlopen
        void* std_handle = dlopen("libandroid_runtime.so", RTLD_LAZY);
        if (std_handle) {
            ibinderForJavaObject_addr = dlsym(std_handle, "_ZN7android20ibinderForJavaObjectEP7_JNIEnvP8_jobject");
            if (!ibinderForJavaObject_addr) {
                ibinderForJavaObject_addr = dlsym(std_handle, "_Z21ibinderForJavaObjectP7_JNIEnvP8_jobject");
            }
            dlclose(std_handle);
        }
    }
    if (!ibinderForJavaObject_addr) {
        // Fallback 2: RTLD_DEFAULT
        ibinderForJavaObject_addr = dlsym(RTLD_DEFAULT, "_ZN7android20ibinderForJavaObjectEP7_JNIEnvP8_jobject");
        if (!ibinderForJavaObject_addr) {
            ibinderForJavaObject_addr = dlsym(RTLD_DEFAULT, "_Z21ibinderForJavaObjectP7_JNIEnvP8_jobject");
        }
    }

    if (ibinderForJavaObject_addr) {
        MSHookFunction(ibinderForJavaObject_addr, (void*) new_ibinderForJavaObject, (void**) &orig_ibinderForJavaObject);
        ALOGI("hookAndroidVM: hooked ibinderForJavaObject successfully!");
    } else {
        ALOGE("hookAndroidVM: FAILED to find ibinderForJavaObject symbol! Binder hooks disabled.");
    }
    void *soInfo = getDvmOrArtSOHandle();
    patchEnv.method_onGetCallingUid = env->GetStaticMethodID(nativeEngineClass,
            "onGetCallingUid", "(I)I");
    patchEnv.method_onOpenDexFileNative = env->GetStaticMethodID(nativeEngineClass,
                                                                 "onOpenDexFileNative",
                                                                 "([Ljava/lang/String;)V");

    // Always resolve IPCThreadState functions (primary for Dalvik, fallback for ART on API 34+)
    patchEnv.IPCThreadState_self = (int (*)(void)) dlsym(RTLD_DEFAULT,
                                                         "_ZN7android14IPCThreadState4selfEv");
    patchEnv.native_getCallingUid = (int (*)(int)) dlsym(RTLD_DEFAULT,
                                                         "_ZNK7android14IPCThreadState13getCallingUidEv");
    if (patchEnv.IPCThreadState_self == NULL) {
        patchEnv.IPCThreadState_self = (int (*)(void)) dlsym(RTLD_DEFAULT,
                                                             "_ZN7android14IPCThreadState13getCallingUidEv");
    }
    ALOGI("hookAndroidVM: IPCThreadState_self=%p, native_getCallingUid=%p",
          patchEnv.IPCThreadState_self, patchEnv.native_getCallingUid);

    if (isArt) {
        patchEnv.art_work_around_app_jni_bugs = dlsym(soInfo, "art_work_around_app_jni_bugs");
        JniHook::InitJniHook(env, apiLevel);
    } else {
        // workaround for dlsym returns null when system has libhoudini
        void *h = dlopen("/system/lib/libandroid_runtime.so", RTLD_LAZY);
        if (h != NULL) {
            dlclose(h);
        }

        patchEnv.GetCstrFromString = (char *(*)(void *)) dlsym(soInfo,
                                                               "_Z23dvmCreateCstrFromStringPK12StringObject");
        if (!patchEnv.GetCstrFromString) {
            patchEnv.GetCstrFromString = (char *(*)(void *)) dlsym(soInfo,
                                                                   "dvmCreateCstrFromString");
        }
        patchEnv.GetStringFromCstr = (void *(*)(const char *)) dlsym(soInfo,
                                                                     "_Z23dvmCreateStringFromCstrPKc");
        if (!patchEnv.GetStringFromCstr) {
            patchEnv.GetStringFromCstr = (void *(*)(const char *)) dlsym(soInfo,
                                                                         "dvmCreateStringFromCstr");
        }
    }

    if (env->ExceptionCheck()) {
        env->ExceptionClear();
    }

    measureNativeOffset(isArt);
    if (ibinderForJavaObject_addr != nullptr) {
        replaceGetCallingUid(isArt);
    }

    jobject openDexMethod = env->GetObjectArrayElement(javaMethods, OPEN_DEX);
    replaceOpenDexFileMethod(openDexMethod, isArt, apiLevel);
    if (openDexMethod) env->DeleteLocalRef(openDexMethod);

    jobject cameraMethod = env->GetObjectArrayElement(javaMethods, CAMERA_SETUP);
    replaceCameraNativeSetupMethod(cameraMethod, isArt, apiLevel);
    if (cameraMethod) env->DeleteLocalRef(cameraMethod);

    jobject audioMethod = env->GetObjectArrayElement(javaMethods, AUDIO_NATIVE_CHECK_PERMISSION);
    replaceAudioRecordNativeCheckPermission(audioMethod, isArt, apiLevel);
    if (audioMethod) env->DeleteLocalRef(audioMethod);
}

bool processNothing(void* thiz, void* new_methods){ return true; }
bool (*orig_ProcessProfilingInfo)(void*, void*);

bool compileNothing(void* thiz, void* thread, void* method, bool osr) { return false; }
bool (*orig_CompileNothing)(void* thiz, void* thread, void* method, bool osr);

void (*org_notifyJitActivity)(void *);
void notifyNothing(void *thiz) {
    return;
}

void disableJit(int apiLevel) {
#ifdef __arm__
    void *libart = fake_dlopen("/system/lib/libart.so", RTLD_NOW);
    if (libart) {
        // disable profile.
        void *processProfilingInfo = NULL;
        const char *processProfileInfoFunc =
                apiLevel < 26 ? "_ZN3art12ProfileSaver20ProcessProfilingInfoEPt" :
                "_ZN3art12ProfileSaver20ProcessProfilingInfoEbPt";
        processProfilingInfo = fake_dlsym(libart, processProfileInfoFunc);
        ALOGE("processProfileingInfo: %p", processProfilingInfo);
        if (processProfilingInfo) {
            MSHookFunction(processProfilingInfo, (void*)processNothing, (void**)&orig_ProcessProfilingInfo);
        }

        // disable jit
        void *compileMethod = NULL;
        compileMethod = fake_dlsym(libart,
                                   "_ZN3art3jit3Jit13CompileMethodEPNS_9ArtMethodEPNS_6ThreadEb");
        ALOGE("compileMethod: %p", compileMethod);
        if (compileMethod) {
            MSHookFunction(compileMethod, (void*) compileNothing, (void**) &orig_CompileNothing);
        }

        void *notifyJitActivity = fake_dlsym(libart, "_ZN3art12ProfileSaver17NotifyJitActivityEv");
        if (notifyJitActivity) {
            MSHookFunction(notifyJitActivity, (void *) notifyNothing,
                          (void **) &org_notifyJitActivity);
        }
    }
#endif
}

void *getDvmOrArtSOHandle() {
    char so_name[25] = {0};
    __system_property_get("persist.sys.dalvik.vm.lib.2", so_name);
    if (strlen(so_name) == 0) {
        __system_property_get("persist.sys.dalvik.vm.lib", so_name);
    }
    void *soInfo = dlopen(so_name, 0);
    if (!soInfo) {
        soInfo = RTLD_DEFAULT;
    }
    return soInfo;
}
