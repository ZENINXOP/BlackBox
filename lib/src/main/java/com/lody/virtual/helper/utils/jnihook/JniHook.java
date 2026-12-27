// Telegram - @ZENINXOP
package com.lody.virtual.helper.utils.jnihook;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public class JniHook {
    public static final int NATIVE_OFFSET = 0;
    public static final int NATIVE_OFFSET_2 = 0;

    public static native void nativeOffset();

    public static native void nativeOffset2();

    public static native void setAccessible(Class<?> clazz, Method method);

    public static native void setAccessible(Class<?> clazz, Field field);
}
