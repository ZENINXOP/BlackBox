// Telegram - @ZENINXOP
#include <jni.h>
#include <string>
#include <string.h>
#include "JniHook.h"
#include "Jni/ALog.h"
#include "ArtMethod.h"

static struct {
    int api_level;
    unsigned int art_field_size;
    int art_field_flags_offset;

    unsigned int art_method_size;
    int art_method_flags_offset;
    int art_method_native_offset;

    int class_flags_offset;

    jclass method_utils_class;
    jmethodID get_method_desc_id;
    jmethodID get_method_declaring_class_id;
    jmethodID get_method_name_id;

} HookEnv;

static const char *GetMethodDesc(JNIEnv *env, jobject javaMethod) {
    if (!HookEnv.method_utils_class || !HookEnv.get_method_desc_id) return nullptr;
    auto desc = reinterpret_cast<jstring>(env->CallStaticObjectMethod(HookEnv.method_utils_class,
                                                                       HookEnv.get_method_desc_id,
                                                                       javaMethod));
    if (!desc) return nullptr;
    const char* chars = env->GetStringUTFChars(desc, JNI_FALSE);
    if (!chars) { env->DeleteLocalRef(desc); return nullptr; }

    std::string ret(chars);
    env->ReleaseStringUTFChars(desc, chars);
    env->DeleteLocalRef(desc);
    return strdup(ret.c_str());
}

static const char *GetMethodDeclaringClass(JNIEnv *env, jobject javaMethod) {
    if (!HookEnv.method_utils_class || !HookEnv.get_method_declaring_class_id) return nullptr;
    auto desc = reinterpret_cast<jstring>(env->CallStaticObjectMethod(HookEnv.method_utils_class,
                                                                       HookEnv.get_method_declaring_class_id,
                                                                       javaMethod));
    if (!desc) return nullptr;
    const char* chars = env->GetStringUTFChars(desc, JNI_FALSE);
    if (!chars) { env->DeleteLocalRef(desc); return nullptr; }

    std::string ret(chars);
    env->ReleaseStringUTFChars(desc, chars);
    env->DeleteLocalRef(desc);
    return strdup(ret.c_str());
}

static const char *GetMethodName(JNIEnv *env, jobject javaMethod) {
    if (!HookEnv.method_utils_class || !HookEnv.get_method_name_id) return nullptr;
    auto desc = reinterpret_cast<jstring>(env->CallStaticObjectMethod(HookEnv.method_utils_class,
                                                                       HookEnv.get_method_name_id,
                                                                       javaMethod));
    if (!desc) return nullptr;
    const char* chars = env->GetStringUTFChars(desc, JNI_FALSE);
    if (!chars) { env->DeleteLocalRef(desc); return nullptr; }

    std::string ret(chars);
    env->ReleaseStringUTFChars(desc, chars);
    env->DeleteLocalRef(desc);
    return strdup(ret.c_str());
}

inline static uint32_t GetAccessFlags(const char *art_method) {
    return *reinterpret_cast<const uint32_t *>(art_method + HookEnv.art_method_flags_offset);
}

inline static bool SetAccessFlags(char *art_method, uint32_t flags) {
    *reinterpret_cast<uint32_t *>(art_method + HookEnv.art_method_flags_offset) = flags;
    return true;
}

inline static bool AddAccessFlag(char *art_method, uint32_t flag) {
    uint32_t old_flag = GetAccessFlags(art_method);
    uint32_t new_flag = old_flag | flag;
    return new_flag != old_flag && SetAccessFlags(art_method, new_flag);
}

inline static bool ClearAccessFlag(char *art_method, uint32_t flag) {
    uint32_t old_flag = GetAccessFlags(art_method);
    uint32_t new_flag = old_flag & ~flag;
    return new_flag != old_flag && SetAccessFlags(art_method, new_flag);
}

inline static bool HasAccessFlag(char *art_method, uint32_t flag) {
    uint32_t flags = GetAccessFlags(art_method);
    return (flags & flag) == flag;
}

inline static bool ClearFastNativeFlag(char *art_method) {
    return HookEnv.api_level < __ANDROID_API_P__ && ClearAccessFlag(art_method, kAccFastNative);
}

static void *GetArtMethod(JNIEnv *env, jclass clazz, jmethodID methodId) {
    if (HookEnv.api_level >= __ANDROID_API_Q__) {
        jclass executable = env->FindClass("java/lang/reflect/Executable");
        if (!executable) {
            env->ExceptionClear();
            return nullptr;
        }
        jfieldID artId = env->GetFieldID(executable, "artMethod", "J");
        if (!artId) {
            env->ExceptionClear();
            env->DeleteLocalRef(executable);
            return nullptr;
        }
        jobject method = env->ToReflectedMethod(clazz, methodId, true);
        if (!method) {
            env->ExceptionClear();
            env->DeleteLocalRef(executable);
            return nullptr;
        }
        jlong res = env->GetLongField(method, artId);
        env->DeleteLocalRef(method);
        env->DeleteLocalRef(executable);
        return reinterpret_cast<void *>(res);
    } else {
        return methodId;
    }
}

static void *GetFieldMethod(JNIEnv *env, jobject field) {
    if (HookEnv.api_level >= __ANDROID_API_Q__) {
        jclass fieldClass = env->FindClass("java/lang/reflect/Field");
        jmethodID getArtField = env->GetMethodID(fieldClass, "getArtField", "()J");
        return reinterpret_cast<void *>(env->CallLongMethod(field, getArtField));
    } else {
        return env->FromReflectedField(field);
    }
}

bool CheckFlags(void *artMethod) {
    char *method = static_cast<char *>(artMethod);
    if (!HasAccessFlag(method, kAccNative)) {
        return false;
    }
    ClearFastNativeFlag(method);
    return true;
}

void JniHook::HookJniFun(JNIEnv *env, jobject java_method, void *new_fun,
                         void **orig_fun, bool is_static) {
    const char *class_name = GetMethodDeclaringClass(env, java_method);
    const char *method_name = GetMethodName(env, java_method);
    const char *sign = GetMethodDesc(env, java_method);

    if (class_name && method_name && sign) {
        HookJniFun(env, class_name, method_name, sign, new_fun, orig_fun, is_static);
    }

    if (class_name) free((void*)class_name);
    if (method_name) free((void*)method_name);
    if (sign) free((void*)sign);
}

void
JniHook::HookJniFun(JNIEnv *env, const char *class_name, const char *method_name, const char *sign,
                    void *new_fun, void **orig_fun, bool is_static) {
    if (HookEnv.art_method_native_offset == -1) {
        return;
    }
    jclass clazz = env->FindClass(class_name);
    if (!clazz) {
        env->ExceptionClear();
        return;
    }
    jmethodID method = nullptr;
    if (is_static) {
        method = env->GetStaticMethodID(clazz, method_name, sign);
    } else {
        method = env->GetMethodID(clazz, method_name, sign);
    }
    if (!method) {
        env->ExceptionClear();
        return;
    }
    JNINativeMethod gMethods[] = {
            {(char *)method_name, (char *)sign, (void *) new_fun},
    };

    auto artMethod = reinterpret_cast<uintptr_t *>(GetArtMethod(env, clazz, method));
    if (!CheckFlags(artMethod)) {
        return;
    }
    *orig_fun = reinterpret_cast<void *>(artMethod[HookEnv.art_method_native_offset]);

    if (env->RegisterNatives(clazz, gMethods, 1) < 0) {
        return;
    }
    if (HookEnv.api_level == 26 || HookEnv.api_level == 27) { // Android O/O_MR1
        AddAccessFlag((char *) artMethod, kAccFastNative);
    }
}

JNICALL void native_offset(JNIEnv *env, jclass obj) {
}

JNICALL void native_offset2(JNIEnv *env, jclass obj) {
}

JNICALL void set_method_accessible
        (JNIEnv *env, jclass obj, jclass clazz, jobject method) {
    jmethodID methodId = env->FromReflectedMethod(method);
    char *art_method = static_cast<char *>(GetArtMethod(env, clazz, methodId));
    AddAccessFlag(art_method, kAccPublic);
    if (HookEnv.api_level >= __ANDROID_API_Q__) {
        AddAccessFlag(art_method, kAccPublicApi);
    }
}

JNICALL void set_field_accessible
        (JNIEnv *env, jclass obj, jclass clazz, jobject field) {
    char *artField = static_cast<char *>(GetFieldMethod(env, field));
    AddAccessFlag(artField, kAccPublic);
    if (HookEnv.api_level >= __ANDROID_API_Q__) {
        AddAccessFlag(artField, kAccPublicApi);
    }
    ClearAccessFlag(artField, kAccFinal);
}

void registerNative(JNIEnv *env) {
    jclass clazz = env->FindClass("com/lody/virtual/helper/utils/jnihook/JniHook");
    if (!clazz) {
        env->ExceptionClear();
        return;
    }
    JNINativeMethod gMethods[] = {
            {(char *)"nativeOffset",  (char *)"()V",                                            (void *) native_offset},
            {(char *)"nativeOffset2", (char *)"()V",                                            (void *) native_offset2},
            {(char *)"setAccessible", (char *)"(Ljava/lang/Class;Ljava/lang/reflect/Method;)V", (void *) set_method_accessible},
            {(char *)"setAccessible", (char *)"(Ljava/lang/Class;Ljava/lang/reflect/Field;)V",  (void *) set_field_accessible},
    };
    if (env->RegisterNatives(clazz, gMethods, sizeof(gMethods) / sizeof(gMethods[0])) < 0) {
    }
}

bool JniHook::InitJniHook(JNIEnv *env, int api_level) {
    registerNative(env);
    HookEnv.api_level = api_level;

    HookEnv.art_method_native_offset = -1;
    HookEnv.art_method_flags_offset = -1;
    HookEnv.art_field_flags_offset = -1;

    jclass clazz = env->FindClass("com/lody/virtual/helper/utils/jnihook/JniHook");
    if (!clazz) {
        env->ExceptionClear();
        return false;
    }
    jmethodID nativeOffsetId = env->GetStaticMethodID(clazz, "nativeOffset", "()V");
    jmethodID nativeOffset2Id = env->GetStaticMethodID(clazz, "nativeOffset2", "()V");

    jfieldID nativeOffsetFieldId = env->GetStaticFieldID(clazz, "NATIVE_OFFSET", "I");
    jfieldID nativeOffsetField2Id = env->GetStaticFieldID(clazz, "NATIVE_OFFSET_2", "I");

    void *nativeOffsetField = GetFieldMethod(env, env->ToReflectedField(clazz, nativeOffsetFieldId,
                                                                         true));
    void *nativeOffsetField2 = GetFieldMethod(env, env->ToReflectedField(clazz, nativeOffsetField2Id,
                                                                          true));
    long long field_diff = (long long) nativeOffsetField2 - (long long) nativeOffsetField;
    HookEnv.art_field_size = (size_t) (field_diff < 0 ? -field_diff : field_diff);
    if (HookEnv.art_field_size == 0 || HookEnv.art_field_size > 128) {
        HookEnv.art_field_size = 32;
    }

    void *nativeOffset = GetArtMethod(env, clazz, nativeOffsetId);
    void *nativeOffset2 = GetArtMethod(env, clazz, nativeOffset2Id);
    long long method_diff = (long long) nativeOffset2 - (long long) nativeOffset;
    HookEnv.art_method_size = (size_t) (method_diff < 0 ? -method_diff : method_diff);
    if (HookEnv.art_method_size == 0 || HookEnv.art_method_size > 128) {
        HookEnv.art_method_size = 40;
    }

    int i = 0;
    auto artMethod = reinterpret_cast<uintptr_t *>(nativeOffset);
    size_t max_elements = HookEnv.art_method_size / sizeof(uintptr_t);
    if (max_elements == 0 || max_elements > 16) {
        max_elements = 16;
    }
    for (i = 0; i < max_elements; ++i) {
        if (reinterpret_cast<void *>(artMethod[i]) == native_offset) {
            HookEnv.art_method_native_offset = i;
            break;
        }
    }
    if (HookEnv.art_method_native_offset == -1) {
        return false;
    }

    uint32_t flags = 0x0;
    flags = flags | kAccPublic;
    flags = flags | kAccStatic;
    flags = flags | kAccNative;
    if (api_level >= __ANDROID_API_Q__) {
        flags = flags | kAccPublicApi;
    }
    if (api_level >= __ANDROID_API_U__) { // API 34+
        flags = flags | kAccNterpInvokeFastPathFlag;
    }

    char *start = reinterpret_cast<char *>(artMethod);
    size_t max_uint32_elements = HookEnv.art_method_size / sizeof(uint32_t);
    if (max_uint32_elements == 0 || max_uint32_elements > 32) {
        max_uint32_elements = 32;
    }
    for (i = 1; i < max_uint32_elements; ++i) {
        auto value = *(uint32_t *) (start + i * sizeof(uint32_t));
        if (value == flags) {
            HookEnv.art_method_flags_offset = i * sizeof(uint32_t);
            break;
        }
    }

    if (HookEnv.art_method_flags_offset == -1) {
        uint32_t essential_flags = kAccPublic | kAccStatic | kAccNative;
        for (i = 1; i < max_uint32_elements; ++i) {
            auto value = *(uint32_t *) (start + i * sizeof(uint32_t));
            if ((value & essential_flags) == essential_flags) {
                if (i * sizeof(uint32_t) < 32) {
                    HookEnv.art_method_flags_offset = i * sizeof(uint32_t);
                    break;
                }
            }
        }
    }

    if (HookEnv.art_method_flags_offset == -1) {
        return false;
    }

    flags = 0x0;
    flags = flags | kAccPublic;
    flags = flags | kAccStatic;
    flags = flags | kAccFinal;
    if (api_level >= __ANDROID_API_Q__) {
        flags = flags | kAccPublicApi;
    }
    char *fieldStart = reinterpret_cast<char *>(nativeOffsetField);
    size_t max_field_elements = HookEnv.art_field_size / sizeof(int32_t);
    if (max_field_elements == 0 || max_field_elements > 32) {
        max_field_elements = 32;
    }
    for (i = 1; i < max_field_elements; ++i) {
        auto value = *(int32_t *) (fieldStart + i * sizeof(int32_t));
        if (value == flags) {
            HookEnv.art_field_flags_offset = i * sizeof(int32_t);
            break;
        }
    }
    if (HookEnv.art_field_flags_offset == -1) {
        return false;
    }

    jclass methodUtils = env->FindClass("com/lody/virtual/helper/utils/jnihook/MethodUtils");
    if (!methodUtils) {
        env->ExceptionClear();
        return false;
    }
    if (!HookEnv.method_utils_class) {
        HookEnv.method_utils_class = (jclass)env->NewGlobalRef(methodUtils);
    }
    env->DeleteLocalRef(methodUtils);

    HookEnv.get_method_desc_id = env->GetStaticMethodID(HookEnv.method_utils_class, "getDesc",
                                                        "(Ljava/lang/reflect/Method;)Ljava/lang/String;");
    HookEnv.get_method_declaring_class_id = env->GetStaticMethodID(HookEnv.method_utils_class,
                                                                   "getDeclaringClass",
                                                                   "(Ljava/lang/reflect/Method;)Ljava/lang/String;");
    HookEnv.get_method_name_id = env->GetStaticMethodID(HookEnv.method_utils_class, "getMethodName",
                                                        "(Ljava/lang/reflect/Method;)Ljava/lang/String;");

    return true;
}
