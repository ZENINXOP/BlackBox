// Telegram - @ZENINXOP
package com.lody.virtual.helper.compat;

import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.List;

import mirror.android.app.IApplicationThread;
import mirror.android.app.IApplicationThreadICSMR1;
import mirror.android.app.IApplicationThreadKitkat;
import mirror.android.app.IApplicationThreadOreo;
import mirror.android.app.IApplicationThreadS;
import mirror.android.app.ServiceStartArgs;
import mirror.android.content.res.CompatibilityInfo;

/**
 * @author Lody
 */

public class IApplicationThreadCompat {

    private static Object getDefaultForType(Class<?> type) {
        if (type == boolean.class) {
            return false;
        } else if (type == int.class) {
            return 0;
        } else if (type == long.class) {
            return 0L;
        } else if (type == double.class) {
            return 0.0;
        } else if (type == float.class) {
            return 0.0f;
        } else if (type == char.class) {
            return '\0';
        } else if (type == byte.class) {
            return (byte) 0;
        } else if (type == short.class) {
            return (short) 0;
        }
        return null;
    }

    private static java.lang.reflect.Method getMethod(IInterface appThread, String methodName) {
        if (appThread == null) {
            return null;
        }
        try {
            for (Class<?> iface : appThread.getClass().getInterfaces()) {
                if (iface.getName().equals("android.app.IApplicationThread") || iface.getName().endsWith("IApplicationThread")) {
                    try {
                        for (java.lang.reflect.Method m : iface.getDeclaredMethods()) {
                            if (m.getName().equals(methodName)) {
                                m.setAccessible(true);
                                return m;
                            }
                        }
                    } catch (Throwable t) {
                        // ignore interface reflection checks
                    }
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        try {
            for (java.lang.reflect.Method m : appThread.getClass().getMethods()) {
                if (m.getName().equals(methodName)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        try {
            for (java.lang.reflect.Method m : appThread.getClass().getDeclaredMethods()) {
                if (m.getName().equals(methodName)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        try {
            Class<?> clazz = Class.forName("android.app.IApplicationThread");
            for (java.lang.reflect.Method m : clazz.getDeclaredMethods()) {
                if (m.getName().equals(methodName)) {
                    m.setAccessible(true);
                    return m;
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        return null;
    }

    private static java.lang.reflect.Method getMethodWithParamTypes(IInterface appThread, String methodName, Class<?>... expectedParamTypes) {
        if (appThread == null) {
            return null;
        }
        java.lang.reflect.Method fallback = null;
        try {
            for (Class<?> iface : appThread.getClass().getInterfaces()) {
                if (iface.getName().equals("android.app.IApplicationThread") || iface.getName().endsWith("IApplicationThread")) {
                    for (java.lang.reflect.Method m : iface.getDeclaredMethods()) {
                        if (m.getName().equals(methodName)) {
                            m.setAccessible(true);
                            Class<?>[] pts = m.getParameterTypes();
                            if (pts.length == expectedParamTypes.length) {
                                boolean match = true;
                                for (int i = 0; i < expectedParamTypes.length; i++) {
                                    if (expectedParamTypes[i] != pts[i]) {
                                        match = false;
                                        break;
                                    }
                                }
                                if (match) return m;
                            }
                            if (fallback == null) fallback = m;
                        }
                    }
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        try {
            for (java.lang.reflect.Method m : appThread.getClass().getMethods()) {
                if (m.getName().equals(methodName)) {
                    m.setAccessible(true);
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == expectedParamTypes.length) {
                        boolean match = true;
                        for (int i = 0; i < expectedParamTypes.length; i++) {
                            if (expectedParamTypes[i] != pts[i]) {
                                match = false;
                                break;
                            }
                        }
                        if (match) return m;
                    }
                    if (fallback == null) fallback = m;
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        try {
            Class<?> clazz = Class.forName("android.app.IApplicationThread");
            for (java.lang.reflect.Method m : clazz.getDeclaredMethods()) {
                if (m.getName().equals(methodName)) {
                    m.setAccessible(true);
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts.length == expectedParamTypes.length) {
                        boolean match = true;
                        for (int i = 0; i < expectedParamTypes.length; i++) {
                            if (expectedParamTypes[i] != pts[i]) {
                                match = false;
                                break;
                            }
                        }
                        if (match) return m;
                    }
                    if (fallback == null) fallback = m;
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        return fallback;
    }

    public static void scheduleCreateService(IInterface appThread, IBinder token, ServiceInfo info,
                                             int processState) throws RemoteException {
        try {
            java.lang.reflect.Method method = getMethod(appThread, "scheduleCreateService");
            if (method != null) {
                Class<?>[] paramTypes = method.getParameterTypes();
                Object[] args = new Object[paramTypes.length];
                if (paramTypes.length >= 1) args[0] = token;
                if (paramTypes.length >= 2) args[1] = info;
                if (paramTypes.length >= 3) {
                    if (paramTypes[2] == CompatibilityInfo.class || paramTypes[2].getName().endsWith("CompatibilityInfo")) {
                        args[2] = CompatibilityInfo.DEFAULT_COMPATIBILITY_INFO.get();
                    } else {
                        args[2] = getDefaultForType(paramTypes[2]);
                    }
                }
                if (paramTypes.length >= 4) {
                    if (paramTypes[3] == int.class) {
                        args[3] = processState;
                    } else {
                        args[3] = getDefaultForType(paramTypes[3]);
                    }
                }
                for (int i = 4; i < paramTypes.length; i++) {
                    args[i] = getDefaultForType(paramTypes[i]);
                }
                method.invoke(appThread, args);
                return;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && IApplicationThreadKitkat.scheduleCreateService != null) {
            IApplicationThreadKitkat.scheduleCreateService.call(appThread, token, info, CompatibilityInfo.DEFAULT_COMPATIBILITY_INFO.get(),
                    processState);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1 && IApplicationThreadICSMR1.scheduleCreateService != null) {
            IApplicationThreadICSMR1.scheduleCreateService.call(appThread, token, info, CompatibilityInfo.DEFAULT_COMPATIBILITY_INFO.get());
        } else if (IApplicationThread.scheduleCreateService != null) {
            IApplicationThread.scheduleCreateService.call(appThread, token, info);
        } else {
            throw new RemoteException("scheduleCreateService method not found");
        }
    }

    public static void scheduleBindService(IInterface appThread, IBinder token, Intent intent, boolean rebind,
                                           int processState) throws RemoteException {
        try {
            java.lang.reflect.Method method = getMethodWithParamTypes(appThread, "scheduleBindService",
                    IBinder.class, Intent.class, boolean.class, int.class);
            if (method != null) {
                Class<?>[] paramTypes = method.getParameterTypes();
                Object[] args = new Object[paramTypes.length];
                int argIdx = 0;
                for (int i = 0; i < paramTypes.length; i++) {
                    Class<?> pt = paramTypes[i];
                    if (pt == IBinder.class && argIdx == 0) {
                        args[i] = token;
                        argIdx++;
                    } else if (pt == Intent.class) {
                        args[i] = intent;
                    } else if (pt == boolean.class) {
                        args[i] = rebind;
                    } else if (pt == int.class) {
                        args[i] = processState;
                    } else if (pt == long.class) {
                        args[i] = 0L;
                    } else {
                        args[i] = getDefaultForType(pt);
                    }
                }
                method.invoke(appThread, args);
                return;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }

        if (Build.VERSION.SDK_INT >= 31 /* Android 12 (S) */
                && IApplicationThreadS.scheduleBindService != null) {
            IApplicationThreadS.scheduleBindService.call(appThread, token, intent, rebind, processState, 0L);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && IApplicationThreadKitkat.scheduleBindService != null) {
            IApplicationThreadKitkat.scheduleBindService.call(appThread, token, intent, rebind, processState);
        } else if (IApplicationThread.scheduleBindService != null) {
            IApplicationThread.scheduleBindService.call(appThread, token, intent, rebind);
        } else {
            throw new RemoteException("scheduleBindService method not found");
        }
    }

    public static void scheduleUnbindService(IInterface appThread, IBinder token, Intent intent) throws RemoteException {
        try {
            java.lang.reflect.Method method = getMethod(appThread, "scheduleUnbindService");
            if (method != null) {
                Class<?>[] paramTypes = method.getParameterTypes();
                Object[] args = new Object[paramTypes.length];
                if (paramTypes.length >= 1) args[0] = token;
                if (paramTypes.length >= 2) args[1] = intent;
                for (int i = 2; i < paramTypes.length; i++) {
                    args[i] = getDefaultForType(paramTypes[i]);
                }
                method.invoke(appThread, args);
                return;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }

        if (IApplicationThread.scheduleUnbindService != null) {
            IApplicationThread.scheduleUnbindService.call(appThread, token, intent);
        } else {
            throw new RemoteException("scheduleUnbindService method not found");
        }
    }

    public static void scheduleServiceArgs(IInterface appThread, IBinder token, boolean taskRemoved,
                                           int startId, int flags, Intent args) throws RemoteException {
        try {
            java.lang.reflect.Method method = getMethod(appThread, "scheduleServiceArgs");
            if (method != null) {
                Class<?>[] paramTypes = method.getParameterTypes();
                Object[] invokeArgs = new Object[paramTypes.length];
                if (paramTypes.length == 2) {
                    List<Object> list = new ArrayList<>(1);
                    Object serviceStartArg = ServiceStartArgs.ctor.newInstance(taskRemoved, startId, flags, args);
                    list.add(serviceStartArg);
                    invokeArgs[0] = token;
                    invokeArgs[1] = ParceledListSliceCompat.create(list);
                } else {
                    if (paramTypes.length >= 1) invokeArgs[0] = token;
                    if (paramTypes.length >= 2) {
                        if (paramTypes[1] == boolean.class) {
                            invokeArgs[1] = taskRemoved;
                        } else if (paramTypes[1] == int.class) {
                            invokeArgs[1] = startId;
                        } else {
                            invokeArgs[1] = getDefaultForType(paramTypes[1]);
                        }
                    }
                    if (paramTypes.length >= 3) {
                        if (paramTypes[2] == int.class) {
                            invokeArgs[2] = startId;
                        } else {
                            invokeArgs[2] = getDefaultForType(paramTypes[2]);
                        }
                    }
                    if (paramTypes.length >= 4) {
                        if (paramTypes[3] == int.class) {
                            invokeArgs[3] = flags;
                        } else if (paramTypes[3] == Intent.class) {
                            invokeArgs[3] = args;
                        } else {
                            invokeArgs[3] = getDefaultForType(paramTypes[3]);
                        }
                    }
                    if (paramTypes.length >= 5) {
                        if (paramTypes[4] == Intent.class) {
                            invokeArgs[4] = args;
                        } else {
                            invokeArgs[4] = getDefaultForType(paramTypes[4]);
                        }
                    }
                    for (int i = 5; i < paramTypes.length; i++) {
                        invokeArgs[i] = getDefaultForType(paramTypes[i]);
                    }
                }
                method.invoke(appThread, invokeArgs);
                return;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }

        if (Build.VERSION.SDK_INT >= 26 && IApplicationThreadOreo.scheduleServiceArgs != null) {
            List<Object> list = new ArrayList<>(1);
            Object serviceStartArg = ServiceStartArgs.ctor.newInstance(taskRemoved, startId, flags, args);
            list.add(serviceStartArg);
            IApplicationThreadOreo.scheduleServiceArgs.call(appThread, token, ParceledListSliceCompat.create(list));
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.ICE_CREAM_SANDWICH_MR1 && IApplicationThreadICSMR1.scheduleServiceArgs != null) {
            IApplicationThreadICSMR1.scheduleServiceArgs.call(appThread, token, taskRemoved, startId, flags, args);
        } else if (IApplicationThread.scheduleServiceArgs != null) {
            IApplicationThread.scheduleServiceArgs.call(appThread, token, startId, flags, args);
        } else {
            throw new RemoteException("scheduleServiceArgs method not found");
        }
    }

    public static void scheduleStopService(IInterface appThread, IBinder token) throws RemoteException {
        try {
            java.lang.reflect.Method method = getMethod(appThread, "scheduleStopService");
            if (method != null) {
                Class<?>[] paramTypes = method.getParameterTypes();
                Object[] args = new Object[paramTypes.length];
                if (paramTypes.length >= 1) args[0] = token;
                for (int i = 1; i < paramTypes.length; i++) {
                    args[i] = getDefaultForType(paramTypes[i]);
                }
                method.invoke(appThread, args);
                return;
            }
        } catch (Throwable t) {
            t.printStackTrace();
        }

        if (IApplicationThread.scheduleStopService != null) {
            IApplicationThread.scheduleStopService.call(appThread, token);
        } else {
            throw new RemoteException("scheduleStopService method not found");
        }
    }

}
