// Telegram - @ZENINXOP
package com.lody.virtual.helper.utils.jnihook;

import java.lang.reflect.Method;

public class MethodUtils {
    public static String getDesc(Method method) {
        StringBuilder sb = new StringBuilder("(");
        Class<?>[] paramTypes = method.getParameterTypes();
        for (Class<?> paramType : paramTypes) {
            sb.append(getJniType(paramType));
        }
        sb.append(")").append(getJniType(method.getReturnType()));
        return sb.toString();
    }

    private static String getJniType(Class<?> clazz) {
        if (clazz.isPrimitive()) {
            if (clazz == boolean.class) return "Z";
            if (clazz == byte.class) return "B";
            if (clazz == char.class) return "C";
            if (clazz == short.class) return "S";
            if (clazz == int.class) return "I";
            if (clazz == long.class) return "J";
            if (clazz == float.class) return "F";
            if (clazz == double.class) return "D";
            if (clazz == void.class) return "V";
        } else if (clazz.isArray()) {
            return "[" + getJniType(clazz.getComponentType());
        }
        return "L" + clazz.getName().replace('.', '/') + ";";
    }

    public static String getDeclaringClass(Method method) {
        return method.getDeclaringClass().getName().replace('.', '/');
    }

    public static String getMethodName(Method method) {
        return method.getName();
    }
}
