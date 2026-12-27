// Telegram - @ZENINXOP
package com.lody.virtual.client;

import android.os.Binder;
import android.os.Build;
import android.os.Process;

import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.env.VirtualRuntime;
import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.client.natives.NativeMethods;
import com.lody.virtual.helper.compat.BuildCompat;
import com.lody.virtual.helper.utils.DeviceUtil;
import com.lody.virtual.helper.utils.VLog;
import com.lody.virtual.os.VUserHandle;
import com.lody.virtual.remote.InstalledAppInfo;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * VirtualApp Native Project
 */
public class NativeEngine {
    private static final String TAG = NativeEngine.class.getSimpleName();

    private static final String VESCAPE = "/6decacfa7aad11e8a718985aebe4663a";

    private static Map<String, InstalledAppInfo> sDexOverrideMap;

    private static final Map<String, String> sRedirectMap = new LinkedHashMap<>();
    private static final Set<String> sWhitelist = ConcurrentHashMap.newKeySet();

    private static boolean sFlag = false;

    private static final String LIB_NAME = "va++";

    static {
        try {
            System.loadLibrary(LIB_NAME);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
    }

    static {
        NativeMethods.init();
    }


    public static void startDexOverride() {
        List<InstalledAppInfo> installedAppInfos = VirtualCore.get().getInstalledApps(0);
        sDexOverrideMap = new HashMap<>(installedAppInfos.size());
        for (InstalledAppInfo info : installedAppInfos) {
            try {
                sDexOverrideMap.put(new File(info.apkPath).getCanonicalPath(), info);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public static String getRedirectedPath(String redirectPath) {
        try {
            return nativeGetRedirectedPath(redirectPath);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
        return redirectPath;
    }

    public static String resverseRedirectedPath(String origPath) {
        try {
            return nativeReverseRedirectedPath(origPath);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
        return origPath;
    }

    public static void redirectDirectory(String origPath, String newPath) {
        if (origPath == null || newPath == null) return;

        boolean origHadSlash = origPath.endsWith("/");
        boolean newHadSlash = newPath.endsWith("/");

        if (!origHadSlash) {
            origPath = origPath + "/";
        }
        if (!newHadSlash) {
            newPath = newPath + "/";
        }

        // Primary (with trailing slash)
        sRedirectMap.put(origPath, newPath);

        // Also register the non-trailing-slash variants because many callers
        // pass prefixes without ending "/".
        // Example:
        //  rule: /storage/.../Android/obb/  -> /storage/.../SdCard/Android/obb/
        //  should also match:
        //   /storage/.../Android/obb
        //   /storage/.../Android/obb/com.pkg...
        String origNoSlash = origPath.substring(0, origPath.length() - 1);
        String newNoSlash = newPath.substring(0, newPath.length() - 1);
        sRedirectMap.put(origNoSlash, newNoSlash);

        // VLog.i(TAG, "Redirect added: %s -> %s (and %s -> %s) (total rules: %d)",
        //         origPath, newPath, origNoSlash, newNoSlash, sRedirectMap.size());

        try {
            nativeIORedirect(origPath, newPath);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
    }

    public static String getEscapePath(String path) {
        if (path == null) {
            return null;
        }
        File file = new File(path);
        if (file.exists()) {
            return file.getAbsolutePath();
        }
        return new File(VESCAPE, path).getAbsolutePath();
    }

    public static void redirectFile(String origPath, String newPath) {
        if (origPath.endsWith("/")) {
            origPath = origPath.substring(0, origPath.length() - 1);
        }
        if (newPath.endsWith("/")) {
            newPath = newPath.substring(0, newPath.length() - 1);
        }
        sRedirectMap.put(origPath + "/", newPath + "/");
        try {
            nativeIORedirect(origPath, newPath);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
    }

    public static void whitelist(String path, boolean directory) {
        if (directory && !path.endsWith("/")) {
            path = path + "/";
        } else if (!directory && path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        sWhitelist.add(path);
        try {
            nativeIOWhitelist(path);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
    }

    public static void forbid(String path) {
        if (!path.endsWith("/")) {
            path = path + "/";
        }
        try {
            nativeIOForbid(path);
        } catch (Throwable e) {
            VLog.e(TAG, VLog.getStackTraceString(e));
        }
    }

    public static String forwardRedirectPath(String path) {
        if (path == null) return path;

        // Try direct match first, then try with normalized trailing slash.
        String[] candidates;
        if (path.endsWith("/")) {
            candidates = new String[] { path, path.substring(0, path.length() - 1) };
        } else {
            candidates = new String[] { path, path + "/" };
        }

        for (String candidate : candidates) {
            if (candidate == null || candidate.isEmpty()) continue;

            for (String keepPath : sWhitelist) {
                if (isPathInDirectory(candidate, keepPath)) {
                    // VLog.v(TAG, "PathWhitelistHit: %s startsWith %s", candidate, keepPath);
                    return path; // return original arg to avoid changing caller expectation
                }
            }

            for (Map.Entry<String, String> entry : sRedirectMap.entrySet()) {
                if (candidate.startsWith(entry.getKey())) {
                    String result = entry.getValue() + candidate.substring(entry.getKey().length());
                    // VLog.d(TAG, "PathRedirect: %s -> %s (rule %s -> %s)", path, result, entry.getKey(), entry.getValue());
                    return result;
                }
            }
        }

        return path;
    }

    private static boolean isPathInDirectory(String path, String directory) {
        if (path == null || directory == null) {
            return false;
        }
        String dir = directory.endsWith("/") && directory.length() > 1
                ? directory.substring(0, directory.length() - 1)
                : directory;
        return path.equals(dir) || path.startsWith(dir + "/");
    }

    public static void enableIORedirect() {
        VLog.i(TAG, "enableIORedirect: libc hooks disabled, using Java-level redirect via LibCoreStub");
    }

    static void launchEngine() {
        if (sFlag) {
            return;
        }
        Method[] methods = {NativeMethods.gOpenDexFileNative, NativeMethods.gCameraNativeSetup, NativeMethods.gAudioRecordNativeCheckPermission};
        try {
            nativeLaunchEngine(methods, VirtualCore.get().getHostPkg(), VirtualRuntime.isArt(), Build.VERSION.SDK_INT, NativeMethods.gCameraMethodType);
            VLog.i(TAG, "Native engine launched successfully on API " + Build.VERSION.SDK_INT);
        } catch (Throwable e) {
            VLog.e(TAG, "launchEngine failed (non-fatal): " + VLog.getStackTraceString(e));
        }
        sFlag = true;
    }

    public static void onKillProcess(int pid, int signal) {
        VLog.e(TAG, "killProcess: pid = %d, signal = %d.", pid, signal);
        if (pid == android.os.Process.myPid()) {
            VLog.e(TAG, VLog.getStackTraceString(new Throwable()));
        }
    }

    public static int onGetCallingUid(int originUid) {
        // Only processes running under the host UID can have a virtual UID.
        if (originUid != Process.myUid()) {
            return originUid;
        }
        int callingPid = Binder.getCallingPid();
        // One-way transactions do not provide a reliable caller PID.
        if (callingPid <= 0) {
            return originUid;
        }
        if (callingPid == Process.myPid()) {
            return VClientImpl.get().getBaseVUid();
        }
        int vuid = VActivityManager.get().getUidByPid(callingPid);
        if (vuid != -1) {
            return VUserHandle.getAppId(vuid);
        }
        return originUid;
    }

    public static void onOpenDexFileNative(String[] params) {
        String dexOrJarPath = params[0];
        String outputPath = params[1];
        VLog.d(TAG, "DexOrJarPath = %s, OutputPath = %s.", dexOrJarPath, outputPath);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return;
        }
        try {
            String canonical = new File(dexOrJarPath).getCanonicalPath();
            InstalledAppInfo info = sDexOverrideMap.get(canonical);
            if (info != null && !info.dependSystem || info != null && DeviceUtil.isMeizuBelowN() && params[1] == null) {
                outputPath = info.getOdexFile().getPath();
                params[1] = outputPath;
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    private static native void nativeLaunchEngine(Object[] method, String hostPackageName, boolean isArt, int apiLevel, int cameraMethodType);

    private static native void nativeMark();

    private static native String nativeReverseRedirectedPath(String redirectedPath);

    private static native String nativeGetRedirectedPath(String orgPath);

    private static native void nativeIORedirect(String origPath, String newPath);

    private static native void nativeIOWhitelist(String path);

    private static native void nativeIOForbid(String path);

    private static native void nativeEnableIORedirect(String selfSoPath, int apiLevel, int previewApiLevel);

    public static native void disableJit(int apiLevel);

    public static int onGetUid(int uid) {
        return VClientImpl.get().getBaseVUid();
    }
}
