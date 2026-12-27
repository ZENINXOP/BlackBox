// Telegram - @ZENINXOP
//
// VirtualApp Native Project
//

#ifndef NDK_LOG_H
#define NDK_LOG_H

#include <jni.h>

#define NATIVE_METHOD(func_ptr, func_name, signature) { func_name, signature, reinterpret_cast<void*>(func_ptr) }

class ScopeUtfString {
public:
    ScopeUtfString(JNIEnv *env, jstring j_str) : _env(env), _j_str(j_str), _c_str(nullptr) {
        if (j_str) {
            _c_str = env->GetStringUTFChars(j_str, NULL);
        }
    }

    const char *c_str() {
        return _c_str;
    }

    ~ScopeUtfString() {
        if (_j_str && _c_str) {
            _env->ReleaseStringUTFChars(_j_str, _c_str);
        }
    }

private:
    JNIEnv *_env;
    jstring _j_str;
    const char *_c_str;
};

#endif //NDK_LOG_H