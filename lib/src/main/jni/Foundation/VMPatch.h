// Telegram - @ZENINXOP
//
// VirtualApp Native Project
//

#ifndef FOUNDATION_PATH
#define FOUNDATION_PATH


#include <jni.h>
#include <dlfcn.h>
#include <stddef.h>
#include <fcntl.h>
#include <sys/system_properties.h>
#include "Jni/ALog.h"
#include "Jni/Helper.h"

enum METHODS {
    OPEN_DEX = 0, CAMERA_SETUP, AUDIO_NATIVE_CHECK_PERMISSION
};

void hookAndroidVM(JNIEnv *env, jobjectArray javaMethods,
                   jstring packageName, jboolean isArt, jint apiLevel, jint cameraMethodType);

void *getDvmOrArtSOHandle();

void disableJit(int apiLevel);

extern JavaVM *g_vm;

JNIEnv* getEnv();

#endif //NDK_HOOK_NATIVE_H
