// Telegram - @ZENINXOP
package com.lody.virtual.client.fixer;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Build;
import android.os.DropBoxManager;

import java.io.File;

import com.lody.virtual.client.VClientImpl;
import com.lody.virtual.client.core.InvocationStubManager;
import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.hook.base.BinderInvocationStub;
import com.lody.virtual.client.hook.proxies.dropbox.DropBoxManagerStub;
import com.lody.virtual.client.hook.proxies.graphics.GraphicsStatsStub;
import com.lody.virtual.helper.utils.Reflect;
import com.lody.virtual.helper.utils.ReflectException;

import mirror.android.app.ContextImpl;
import mirror.android.app.ContextImplKitkat;
import mirror.android.content.ContentResolverJBMR2;

/**
 * @author Lody
 */
public class ContextFixer {

    private static final String TAG = ContextFixer.class.getSimpleName();

    /**
     * Fuck AppOps
     *
     * @param context Context
     */
    public static void fixContext(Context context) {
        try {
            context.getPackageName();
        } catch (Throwable e) {
            return;
        }
        InvocationStubManager.getInstance().checkEnv(GraphicsStatsStub.class);
        int deep = 0;
        while (context instanceof ContextWrapper) {
            context = ((ContextWrapper) context).getBaseContext();
            deep++;
            if (deep >= 10) {
                return;
            }
        }
        ContextImpl.mPackageManager.set(context, null);
        try {
            context.getPackageManager();
        } catch (Throwable e) {
            e.printStackTrace();
        }
        if (!VirtualCore.get().isVAppProcess()) {
            return;
        }
        DropBoxManager dm = (DropBoxManager) context.getSystemService(Context.DROPBOX_SERVICE);
        BinderInvocationStub boxBinder = InvocationStubManager.getInstance().getInvocationStub(DropBoxManagerStub.class);
        if (boxBinder != null) {
            try {
                Reflect.on(dm).set("mService", boxBinder.getProxyInterface());
            } catch (ReflectException e) {
                e.printStackTrace();
            }
        }
        String packageName = null;
        try {
            packageName = context.getPackageName();
        } catch (Throwable ignored) {
        }

        String hostPkg = VirtualCore.get().getHostPkg();
        ContextImpl.mBasePackageName.set(context, hostPkg);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            ContextImplKitkat.mOpPackageName.set(context, hostPkg);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR2) {
            ContentResolverJBMR2.mPackageName.set(context.getContentResolver(), hostPkg);
        }

        if (ContextImpl.getAttributionSource != null) {
            fixAttributionSource(ContextImpl.getAttributionSource.call(context), hostPkg, VClientImpl.get().getVUid());
        }

        // Pre-populate ContextImpl cached storage directories to ensure Context.getExternalFilesDir(),
        // getExternalCacheDir(), and getObbDir() return the isolated client paths instead of host paths.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && packageName != null && !packageName.equals(hostPkg)) {
            try {
                int userId = com.lody.virtual.os.VUserHandle.myUserId();
                File externalFilesDir = new File(com.lody.virtual.os.VEnvironment.getVirtualPrivateStorageDir(userId, packageName), "files");
                File externalCacheDir = new File(com.lody.virtual.os.VEnvironment.getVirtualPrivateStorageDir(userId, packageName), "cache");
                File obbDir = com.lody.virtual.os.VEnvironment.getVirtualPrivateObbDir(userId, packageName);
                File externalMediaDir = new File(com.lody.virtual.os.VEnvironment.getVirtualStorageBaseDir(), "Android/media/" + packageName);

                // Ensure directories exist
                if (!externalFilesDir.exists()) externalFilesDir.mkdirs();
                if (!externalCacheDir.exists()) externalCacheDir.mkdirs();
                if (!obbDir.exists()) obbDir.mkdirs();
                if (!externalMediaDir.exists()) externalMediaDir.mkdirs();

                if (ContextImplKitkat.mExternalFilesDirs != null) {
                    ContextImplKitkat.mExternalFilesDirs.set(context, new File[]{externalFilesDir});
                }
                if (ContextImplKitkat.mExternalCacheDirs != null) {
                    ContextImplKitkat.mExternalCacheDirs.set(context, new File[]{externalCacheDir});
                }
                if (ContextImplKitkat.mObbDirs != null) {
                    ContextImplKitkat.mObbDirs.set(context, new File[]{obbDir});
                }
                if (ContextImplKitkat.mExternalMediaDirs != null) {
                    ContextImplKitkat.mExternalMediaDirs.set(context, new File[]{externalMediaDir});
                }

                android.content.pm.ApplicationInfo appInfo = VClientImpl.get().getCurrentApplicationInfo();
                if (appInfo != null && appInfo.dataDir != null) {
                    File dataDir = new File(appInfo.dataDir);
                    File cacheDir = new File(dataDir, "cache");
                    File filesDir = new File(dataDir, "files");
                    File codeCacheDir = new File(dataDir, "code_cache");
                    File noBackupDir = new File(dataDir, "no_backup");
                    File libCompressedDir = new File(dataDir, "lib-compressed");
                    File libMainDir = new File(dataDir, "lib-main");

                    if (!cacheDir.exists()) cacheDir.mkdirs();
                    if (!filesDir.exists()) filesDir.mkdirs();
                    if (!codeCacheDir.exists()) codeCacheDir.mkdirs();
                    if (!noBackupDir.exists()) noBackupDir.mkdirs();
                    if (!libCompressedDir.exists()) libCompressedDir.mkdirs();
                    if (!libMainDir.exists()) libMainDir.mkdirs();

                    if (ContextImpl.mDataDir != null) {
                        ContextImpl.mDataDir.set(context, dataDir);
                    }
                    if (ContextImpl.mCacheDir != null) {
                        ContextImpl.mCacheDir.set(context, cacheDir);
                    }
                    if (ContextImpl.mFilesDir != null) {
                        ContextImpl.mFilesDir.set(context, filesDir);
                    }
                    if (ContextImpl.mCodeCacheDir != null) {
                        ContextImpl.mCodeCacheDir.set(context, codeCacheDir);
                    }
                    if (ContextImpl.mNoBackupFilesDir != null) {
                        ContextImpl.mNoBackupFilesDir.set(context, noBackupDir);
                    }
                }
            } catch (Throwable t) {
                com.lody.virtual.helper.utils.VLog.w(TAG, "Failed to fix context storage directories", t);
            }
        }
    }

    public static void fixAttributionSource(Object attr, String pkg, int uid) {
        if (attr == null) {
            return;
        }
        try {
            Object mAttributionSourceState = Reflect.on(attr).get("mAttributionSourceState");
            Reflect.on(mAttributionSourceState).set("uid", uid);
            Reflect.on(mAttributionSourceState).set("packageName", pkg);

            Object next = Reflect.on(attr).call("getNext").get();
            fixAttributionSource(next, pkg, uid);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

}
