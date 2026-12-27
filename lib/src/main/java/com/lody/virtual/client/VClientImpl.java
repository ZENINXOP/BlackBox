// Telegram - @ZENINXOP
package com.lody.virtual.client;

import android.annotation.SuppressLint;
import android.app.Application;
import android.app.Instrumentation;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.ContentProviderClient;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.os.Binder;
import android.os.Build;
import android.os.ConditionVariable;
import android.os.DeadObjectException;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Looper;
import android.os.Message;
import android.os.Process;
import android.os.RemoteException;
import android.os.StrictMode;
import android.system.ErrnoException;

import java.security.Permission;
import android.system.Os;

import com.lody.virtual.client.hook.base.MethodInvocationStub;
import com.lody.virtual.client.core.CrashHandler;
import com.lody.virtual.client.core.InvocationStubManager;
import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.env.SpecialComponentList;
import com.lody.virtual.client.env.VirtualRuntime;
import com.lody.virtual.client.fixer.ContextFixer;
import com.lody.virtual.client.hook.delegate.AppInstrumentation;
import com.lody.virtual.client.hook.providers.ProviderHook;
import com.lody.virtual.client.hook.proxies.am.HCallbackStub;
import com.lody.virtual.client.hook.proxies.pm.PackageManagerStub;
import com.lody.virtual.client.hook.secondary.ProxyServiceFactory;
import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.client.ipc.VDeviceManager;
import com.lody.virtual.client.ipc.VPackageManager;
import com.lody.virtual.client.ipc.VirtualStorageManager;
import com.lody.virtual.client.stub.VASettings;
import com.lody.virtual.helper.compat.BuildCompat;
import com.lody.virtual.helper.compat.StorageManagerCompat;
import com.lody.virtual.helper.utils.FileUtils;
import com.lody.virtual.helper.utils.Reflect;
import com.lody.virtual.helper.utils.ComponentUtils;
import com.lody.virtual.helper.utils.VLog;
import com.lody.virtual.os.VEnvironment;
import com.lody.virtual.os.VUserHandle;
import com.lody.virtual.remote.InstalledAppInfo;
import com.lody.virtual.remote.PendingResultData;
import com.lody.virtual.remote.VDeviceInfo;
import com.lody.virtual.server.interfaces.IUiCallback;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import dalvik.system.DelegateLastClassLoader;
import mirror.android.app.ActivityThread;
import mirror.android.app.ActivityThreadNMR1;
import mirror.android.app.ContextImpl;
import mirror.android.app.IActivityManager;
import mirror.android.app.LoadedApk;
import mirror.android.content.ContentProviderHolderOreo;
import mirror.android.providers.Settings;
import mirror.android.renderscript.RenderScriptCacheDir;
import mirror.android.security.net.config.ApplicationConfig;
import mirror.android.view.HardwareRenderer;
import mirror.android.view.RenderScript;
import mirror.android.view.ThreadedRenderer;
import mirror.com.android.internal.content.ReferrerIntent;
import mirror.dalvik.system.VMRuntime;
import mirror.java.lang.ThreadGroupN;

import static com.lody.virtual.os.VUserHandle.getUserId;

/**
 * @author Lody
 */

public final class VClientImpl extends IVClient.Stub {

    private static final int NEW_INTENT = 11;
    private static final int RECEIVER = 12;

    private static final String PRIMARY_EXTERNAL_ROOT = "/storage/emulated/0";

    private static final String TAG = VClientImpl.class.getSimpleName();
    @SuppressLint("StaticFieldLeak")
    private static final VClientImpl gClient = new VClientImpl();
    private final H mH = new H();
    private ConditionVariable mTempLock;
    private Instrumentation mInstrumentation = AppInstrumentation.getDefault();
    private IBinder token;
    private int vuid;
    private VDeviceInfo deviceInfo;
    private AppBindData mBoundApplication;
    private Application mInitialApplication;
    private CrashHandler crashHandler;
    private IUiCallback mUiCallback;

    public static VClientImpl get() {
        return gClient;
    }

    public boolean isBound() {
        return mBoundApplication != null;
    }

    public VDeviceInfo getDeviceInfo() {
        if (deviceInfo == null) {
            synchronized (this) {
                if (deviceInfo == null) {
                    deviceInfo = VDeviceManager.get().getDeviceInfo(getUserId(vuid));
                }
            }
        }
        return deviceInfo;
    }

    public Application getCurrentApplication() {
        return mInitialApplication;
    }

    public String getCurrentPackage() {
        return mBoundApplication != null ?
                mBoundApplication.appInfo.packageName : VPackageManager.get().getNameForUid(getVUid());
    }

    public ApplicationInfo getCurrentApplicationInfo() {
        return mBoundApplication != null ? mBoundApplication.appInfo : null;
    }

    public CrashHandler getCrashHandler() {
        return crashHandler;
    }

    public void setCrashHandler(CrashHandler crashHandler) {
        this.crashHandler = crashHandler;
    }

    public int getVUid() {
        return vuid;
    }

    public int getBaseVUid() {
        return VUserHandle.getAppId(vuid);
    }

    /**
     * Returns the LoadedApk from the bound application's context.
     * Used by TransactionHandlerProxy to set the correct LoadedApk on ActivityClientRecords
     * instead of null, ensuring the activity uses the same Resources/AssetManager
     * that was set up during bindApplication.
     */
    public Object getLoadedApk() {
        return mBoundApplication != null ? mBoundApplication.info : null;
    }

    public ClassLoader getClassLoader(ApplicationInfo appInfo) {
        Context context = createPackageContext(appInfo.packageName);
        return context.getClassLoader();
    }

    public ClassLoader getClassLoader(String packageName) {
        Context context = createPackageContext(packageName);
        return context.getClassLoader();
    }

    private void sendMessage(int what, Object obj) {
        Message msg = Message.obtain();
        msg.what = what;
        msg.obj = obj;
        mH.sendMessage(msg);
    }

    @Override
    public IBinder getAppThread() {
        return ActivityThread.getApplicationThread.call(VirtualCore.mainThread());
    }

    @Override
    public IBinder getToken() {
        return token;
    }

    public void initProcess(IBinder token, int vuid) {
        this.token = token;
        this.vuid = vuid;
    }

    private void handleNewIntent(NewIntentData data) {
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            intent = ReferrerIntent.ctor.newInstance(data.intent, data.creator);
        } else {
            intent = data.intent;
        }
        ComponentUtils.mergeIntentExtras(data.intent, getClassLoader(data.creator));
        if (ActivityThread.performNewIntents != null) {
            ActivityThread.performNewIntents.call(
                    VirtualCore.mainThread(),
                    data.token,
                    Collections.singletonList(intent)
            );
        } else {
            if (BuildCompat.isQ()) {
                // On Android 12+ (S), handleNewIntent takes ActivityClientRecord instead of IBinder.
                // Look up the ActivityClientRecord from the token.
                if (Build.VERSION.SDK_INT >= 31) { // Android 12 (S)
                    try {
                        Object mainThread = VirtualCore.mainThread();
                        // Get the mActivities map from ActivityThread
                        Map<IBinder, ?> activities = (Map<IBinder, ?>) mirror.android.app.ActivityThread.TYPE
                                .getDeclaredField("mActivities").get(mainThread);
                        if (activities != null) {
                            Object activityClientRecord = activities.get(data.token);
                            if (activityClientRecord != null) {
                                ActivityThread.handleNewIntent.call(mainThread, activityClientRecord, Collections.singletonList(intent));
                                return;
                            }
                        }
                    } catch (Throwable e) {
                        VLog.w(TAG, "Failed to get ActivityClientRecord for handleNewIntent", e);
                    }
                }
                // Fallback for older Android versions
                ActivityThread.handleNewIntent.call(VirtualCore.mainThread(), data.token, Collections.singletonList(intent));
            } else {
                ActivityThreadNMR1.performNewIntents.call(
                        VirtualCore.mainThread(),
                        data.token,
                        Collections.singletonList(intent),
                        true);
            }
        }
    }

    public void bindApplicationForActivity(final String packageName, final String processName, final Intent intent) {
        mUiCallback = VirtualCore.getUiCallback(intent);
        bindApplication(packageName, processName);
    }

    public void bindApplication(final String packageName, final String processName) {
        if (Looper.getMainLooper() == Looper.myLooper()) {
            bindApplicationNoCheck(packageName, processName, new ConditionVariable());
        } else {
            final ConditionVariable lock = new ConditionVariable();
            VirtualRuntime.getUIHandler().post(new Runnable() {
                @Override
                public void run() {
                    bindApplicationNoCheck(packageName, processName, lock);
                    lock.open();
                }
            });
            lock.block();
        }
    }

    private void bindApplicationNoCheck(String packageName, String processName, ConditionVariable lock) {
        if (isBound()) {
            if (lock != null) {
                lock.open();
            }
            return;
        }
        VDeviceInfo deviceInfo = getDeviceInfo();
        if (processName == null) {
            processName = packageName;
        }
        mTempLock = lock;
        try {
            setupUncaughtHandler();
        } catch (Throwable e) {
            e.printStackTrace();
        }
        try {
            fixInstalledProviders();
        } catch (Throwable e) {
            e.printStackTrace();
        }
        mirror.android.os.Build.SERIAL.set(deviceInfo.serial);
        mirror.android.os.Build.DEVICE.set(Build.DEVICE.replace(" ", "_"));
        ActivityThread.mInitialApplication.set(
                VirtualCore.mainThread(),
                null
        );
        AppBindData data = new AppBindData();
        InstalledAppInfo info = VirtualCore.get().getInstalledAppInfo(packageName, 0);
        if (info == null) {
            VLog.e(TAG, "App not installed or not found in package cache: " + packageName);
            if (lock != null) {
                lock.open();
            }
            return;
        }
        data.appInfo = VPackageManager.get().getApplicationInfo(packageName, 0, getUserId(vuid));
        data.processName = processName;
        data.appInfo.processName = processName;
        fixMissingSplitSourceDirs(data.appInfo);
        ensureAppDataLayout(data.appInfo);
        data.providers = VPackageManager.get().queryContentProviders(processName, getVUid(), PackageManager.GET_META_DATA);
        VLog.i(TAG, String.format("Binding application %s, (%s)", data.appInfo.packageName, data.processName));
        mBoundApplication = data;
        VirtualRuntime.setupRuntime(data.processName, data.appInfo);
        int targetSdkVersion = data.appInfo.targetSdkVersion;
        if (targetSdkVersion < Build.VERSION_CODES.GINGERBREAD) {
            StrictMode.ThreadPolicy newPolicy = new StrictMode.ThreadPolicy.Builder(StrictMode.getThreadPolicy()).permitNetwork().build();
            StrictMode.setThreadPolicy(newPolicy);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && targetSdkVersion < Build.VERSION_CODES.LOLLIPOP) {
            mirror.android.os.Message.updateCheckRecycle.call(targetSdkVersion);
        }
        if (VASettings.ENABLE_IO_REDIRECT) {
            startIOUniformer();
        }
        NativeEngine.launchEngine();
        Object mainThread = VirtualCore.mainThread();
        NativeEngine.startDexOverride();
        Context context = createPackageContext(data.appInfo.packageName);
        try {
            // anti-virus, fuck ESET-NOD32: a variant of Android/AdDisplay.AdLock.AL potentially unwanted
            // we can make direct call... use reflect to bypass.
            // System.setProperty("java.io.tmpdir", context.getCacheDir().getAbsolutePath());
            System.class.getDeclaredMethod("setProperty", String.class, String.class)
                    .invoke(null, "java.io.tmpdir", context.getCacheDir().getAbsolutePath());
        } catch (Throwable ignored) {
            VLog.e(TAG, "set tmp dir error:", ignored);
        }

        File codeCacheDir;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            codeCacheDir = context.getCodeCacheDir();
        } else {
            codeCacheDir = context.getCacheDir();
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            if (HardwareRenderer.setupDiskCache != null) {
                HardwareRenderer.setupDiskCache.call(codeCacheDir);
            }
        } else {
            if (ThreadedRenderer.setupDiskCache != null) {
                ThreadedRenderer.setupDiskCache.call(codeCacheDir);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (RenderScriptCacheDir.setupDiskCache != null) {
                RenderScriptCacheDir.setupDiskCache.call(codeCacheDir);
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            if (RenderScript.setupDiskCache != null) {
                RenderScript.setupDiskCache.call(codeCacheDir);
            }
        }
        Object boundApp = fixBoundApp(mBoundApplication);
        mBoundApplication.info = ContextImpl.mPackageInfo.get(context);
        if (LoadedApk.mApplicationInfo != null) {
            LoadedApk.mApplicationInfo.set(data.info, data.appInfo);
        }
        syncLoadedApkPaths(data.info, data.appInfo);
        if (mirror.android.app.ContextImpl.mResources != null) {
            try {
                mirror.android.app.ContextImpl.mResources.set(context, null);
            } catch (Throwable e) {
                // Ignore
            }
        }
        mirror.android.app.ActivityThread.AppBindData.info.set(boundApp, data.info);
        // Block System.exit() BEFORE setTargetSdkVersion — SecurityManager is allowed
        // while the runtime target is still the host's SDK 33 (< 34), but once
        // setTargetSdkVersion bumps it to 36, setSecurityManager throws on SDK >= 34.
        final String exitBlockerPackage = data.appInfo.packageName;
        try {
            System.setSecurityManager(new SecurityManager() {
                @Override
                public void checkExit(int status) {
                    VLog.w(TAG, "Blocked System.exit(%d) from %s", status, exitBlockerPackage);
                    throw new SecurityException("System.exit blocked in virtual app");
                }
                @Override
                public void checkPermission(Permission perm) {}
                @Override
                public void checkPermission(Permission perm, Object context) {}
            });
        } catch (Throwable e) {
            VLog.w(TAG, "Failed to install exit blocker: %s", e.getMessage());
        }
        VMRuntime.setTargetSdkVersion.call(VMRuntime.getRuntime.call(), data.appInfo.targetSdkVersion);

        boolean conflict = SpecialComponentList.ConflictInstrumentation.isConflictingInstrumentation(packageName);
        if (!conflict) {
            InvocationStubManager.getInstance().checkEnv(AppInstrumentation.class);
        }

        ApplicationInfo applicationInfo = LoadedApk.mApplicationInfo.get(data.info);
        if (Build.VERSION.SDK_INT >= 26) {
            ensureSplitNames(applicationInfo);
        }


        ClassLoader cl = LoadedApk.getClassLoader.call(data.info);
        if (BuildCompat.isS()) {
            ClassLoader parent = cl.getParent();
            // Inject android.test.base into parent chain
            parent = new DelegateLastClassLoader("/system/framework/android.test.base.jar", parent);
            // Inject org.apache.http.legacy for apps that need it (targetSdk < 28 or uses-library declared)
            if (data.appInfo.sharedLibraryFiles != null) {
                for (String lib : data.appInfo.sharedLibraryFiles) {
                    if (lib != null && lib.contains("org.apache.http.legacy")) {
                        parent = new DelegateLastClassLoader(lib, parent);
                        VLog.i(TAG, "Injected Apache HTTP legacy jar into ClassLoader: " + lib);
                        break;
                    }
                }
            }
            Reflect.on(cl).set("parent", parent);
        }

        // Android P+ (API 28): Set the guest app's AppComponentFactory on the LoadedApk.
        // This is critical for apps using Hilt/Dagger DI, which require AppComponentFactory
        // to instantiate activities, services, etc. with injected dependencies.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && data.appInfo.appComponentFactory != null) {
            try {
                Object factory = cl.loadClass(data.appInfo.appComponentFactory).newInstance();
                LoadedApk.mAppComponentFactory.set(data.info, factory);
                VLog.i(TAG, "Set AppComponentFactory: " + data.appInfo.appComponentFactory);
            } catch (Throwable e) {
                VLog.w(TAG, "Failed to set AppComponentFactory: " + data.appInfo.appComponentFactory, e);
            }
        }

        if (Build.VERSION.SDK_INT >= 30)
            ApplicationConfig.setDefaultInstance.call(new Object[] { null });
        mInitialApplication = makeApplication(data, context, cl);

        mirror.android.app.ActivityThread.mInitialApplication.set(mainThread, mInitialApplication);

        // Ensure the Application's context has valid ApplicationInfo.
        // On Android 15 + virtual environments, context.getApplicationInfo() can return null
        // causing WebView/Chromium BuildInfo crash.
        try {
            ApplicationInfo appAI = mInitialApplication.getApplicationInfo();
            if (appAI == null) {
                VLog.w(TAG, "Application has null ApplicationInfo, fixing...");
                Context appBase = mInitialApplication.getBaseContext();
                if (appBase != null) {
                    Object pkgInfo = ContextImpl.mPackageInfo.get(appBase);
                    if (pkgInfo != null) {
                        LoadedApk.mApplicationInfo.set(pkgInfo, data.appInfo);
                    }
                }
            }
        } catch (Throwable e) {
            VLog.e(TAG, "Failed to check/fix ApplicationInfo", e);
        }

        ContextFixer.fixContext(mInitialApplication);

        if (Build.VERSION.SDK_INT >= 24 && "com.tencent.mm:recovery".equals(processName)) {
            fixWeChatRecovery(mInitialApplication);
        }
        if (data.providers != null) {
            Context baseContext = mInitialApplication.getBaseContext();
            String hostPkg = VirtualCore.get().getHostPkg();
            if (baseContext != null) {
                mirror.android.app.ContextImpl.mBasePackageName.set(baseContext, data.appInfo.packageName);
            }
            try {
                installContentProviders(mInitialApplication, data.providers);
            } finally {
                if (baseContext != null) {
                    mirror.android.app.ContextImpl.mBasePackageName.set(baseContext, hostPkg);
                }
            }
        }
        try {
            Class<?> firebaseAppClazz = mInitialApplication.getClassLoader().loadClass("com.google.firebase.FirebaseApp");
            try {
                Context appContext = mInitialApplication;
                java.lang.reflect.Method getAppsMethod = firebaseAppClazz.getMethod("getApps", Context.class);
                java.util.List<?> apps = (java.util.List<?>) getAppsMethod.invoke(null, appContext);
                if (apps == null || apps.isEmpty()) {
                    android.content.res.Resources res = appContext.getResources();
                    String pkg = data.appInfo.packageName;
                    int appIdId = res.getIdentifier("google_app_id", "string", pkg);
                    if (appIdId != 0) {
                        String appId = res.getString(appIdId);
                        int apiKeyId = res.getIdentifier("google_api_key", "string", pkg);
                        String apiKey = apiKeyId != 0 ? res.getString(apiKeyId) : null;
                        int databaseUrlId = res.getIdentifier("firebase_database_url", "string", pkg);
                        String databaseUrl = databaseUrlId != 0 ? res.getString(databaseUrlId) : null;
                        int gcmSenderIdId = res.getIdentifier("gcm_defaultSenderId", "string", pkg);
                        String gcmSenderId = gcmSenderIdId != 0 ? res.getString(gcmSenderIdId) : null;
                        int projectIdId = res.getIdentifier("project_id", "string", pkg);
                        String projectId = projectIdId != 0 ? res.getString(projectIdId) : null;
                        int storageBucketId = res.getIdentifier("google_storage_bucket", "string", pkg);
                        String storageBucket = storageBucketId != 0 ? res.getString(storageBucketId) : null;
                        int gaTrackingIdId = res.getIdentifier("ga_trackingId", "string", pkg);
                        String gaTrackingId = gaTrackingIdId != 0 ? res.getString(gaTrackingIdId) : null;

                        ClassLoader appClassLoader = appContext.getClassLoader();
                        Class<?> optionsBuilderClazz = appClassLoader.loadClass("com.google.firebase.FirebaseOptions$Builder");
                        Object builder = optionsBuilderClazz.getDeclaredConstructor().newInstance();

                        optionsBuilderClazz.getMethod("setApplicationId", String.class).invoke(builder, appId);
                        if (apiKey != null) optionsBuilderClazz.getMethod("setApiKey", String.class).invoke(builder, apiKey);
                        if (databaseUrl != null) optionsBuilderClazz.getMethod("setDatabaseUrl", String.class).invoke(builder, databaseUrl);
                        if (gcmSenderId != null) optionsBuilderClazz.getMethod("setGcmSenderId", String.class).invoke(builder, gcmSenderId);
                        if (projectId != null) optionsBuilderClazz.getMethod("setProjectId", String.class).invoke(builder, projectId);
                        if (storageBucket != null) optionsBuilderClazz.getMethod("setStorageBucket", String.class).invoke(builder, storageBucket);
                        if (gaTrackingId != null) optionsBuilderClazz.getMethod("setGaTrackingId", String.class).invoke(builder, gaTrackingId);

                        Object options = optionsBuilderClazz.getMethod("build").invoke(builder);
                        java.lang.reflect.Method initializeAppMethod = firebaseAppClazz.getMethod("initializeApp", Context.class, appClassLoader.loadClass("com.google.firebase.FirebaseOptions"));
                        initializeAppMethod.invoke(null, appContext, options);
                    } else {
                        java.lang.reflect.Method initializeAppMethod = firebaseAppClazz.getMethod("initializeApp", Context.class);
                        initializeAppMethod.invoke(null, mInitialApplication);
                    }
                }
            } catch (Throwable t) {
                try {
                    java.lang.reflect.Method getAppsMethod = firebaseAppClazz.getMethod("getApps", Context.class);
                    java.util.List<?> apps = (java.util.List<?>) getAppsMethod.invoke(null, mInitialApplication);
                    if (apps == null || apps.isEmpty()) {
                        java.lang.reflect.Method initializeAppMethod = firebaseAppClazz.getMethod("initializeApp", Context.class);
                        initializeAppMethod.invoke(null, mInitialApplication);
                    }
                } catch (Throwable t2) {
                    // ignore
                }
            }
        } catch (Throwable t) {
            // ignore
        }
        if (lock != null) {
            lock.open();
            mTempLock = null;
        }
        VirtualCore.get().getComponentDelegate().beforeApplicationCreate(mInitialApplication);
        try {
            mInstrumentation.callApplicationOnCreate(mInitialApplication);
            InvocationStubManager.getInstance().checkEnv(HCallbackStub.class);
            if (conflict) {
                InvocationStubManager.getInstance().checkEnv(AppInstrumentation.class);
            }
            Application createdApp = ActivityThread.mInitialApplication.get(mainThread);
            if (createdApp != null) {
                mInitialApplication = createdApp;
            }
        } catch (Exception e) {
            if (!mInstrumentation.onException(mInitialApplication, e)) {
                // 1. tell ui that do not need wait use now.
                if (mUiCallback != null) {
                    try {
                        mUiCallback.onOpenFailed(packageName, VUserHandle.myUserId());
                    } catch (DeadObjectException ignored) {
                        // Android 15+ frozen-process: callback target is dead/frozen
                    } catch (RemoteException ignored) {
                    }
                }
                // 2. tell vams that launch finish.
                VActivityManager.get().appDoneExecuting();

                // 3. rethrow
                throw new RuntimeException(
                        "Unable to create application " + (mInitialApplication == null ? " [null application] " : mInitialApplication.getClass().getName())
                                + ": " + e.toString(), e);
            }
        }
        VActivityManager.get().appDoneExecuting();
        VirtualCore.get().getComponentDelegate().afterApplicationCreate(mInitialApplication);
    }

    private void fixWeChatRecovery(Application app) {
        try {
            Field field = app.getClassLoader().loadClass("com.tencent.recovery.Recovery").getField("context");
            field.setAccessible(true);
            if (field.get(null) != null) {
                return;
            }
            field.set(null, app.getBaseContext());
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    public void fixMissingSplitSourceDirs(ApplicationInfo appInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP || appInfo == null) {
            return;
        }
        if (hasSplitPaths(appInfo.splitSourceDirs)) {
            ensureSplitNames(appInfo);
            ensureSplitDependencies(appInfo);
        }

        ApplicationInfo rawHostInfo = getRawHostApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
        if (applyHostSplitInfo(appInfo, rawHostInfo, "raw host ApplicationInfo")) {
            return;
        }

        PackageInfo rawHostPackage = getRawHostPackageInfo(appInfo.packageName, PackageManager.GET_META_DATA);
        if (rawHostPackage != null && applyHostSplitInfo(appInfo, rawHostPackage.applicationInfo, "raw host PackageInfo")) {
            return;
        }

        PackageManager hostPM = VirtualCore.get().getUnHookPackageManager();
        try {
            ApplicationInfo hostInfo = hostPM.getApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
            if (applyHostSplitInfo(appInfo, hostInfo, "host ApplicationInfo")) {
                return;
            }
        } catch (PackageManager.NameNotFoundException e) {
            VLog.w(TAG, "Host package not found while recovering splits for " + appInfo.packageName);
        } catch (Throwable e) {
            VLog.w(TAG, "Host ApplicationInfo split recovery failed for " + appInfo.packageName + ": " + e.getMessage());
        }

        try {
            PackageInfo hostPackage = hostPM.getPackageInfo(appInfo.packageName, PackageManager.GET_META_DATA);
            if (hostPackage != null && applyHostSplitInfo(appInfo, hostPackage.applicationInfo, "host PackageInfo")) {
                return;
            }
        } catch (PackageManager.NameNotFoundException e) {
            VLog.w(TAG, "Host package info not found while recovering splits for " + appInfo.packageName);
        } catch (Throwable e) {
            VLog.w(TAG, "Host PackageInfo split recovery failed for " + appInfo.packageName + ": " + e.getMessage());
        }

        String[] virtualSplits = findVirtualSplitApks(appInfo.packageName);
        if (applySplitPaths(appInfo, virtualSplits, null, "virtual directory")) {
            return;
        }
        InstalledAppInfo installedInfo = VirtualCore.get().getInstalledAppInfo(appInfo.packageName, 0);
        if (installedInfo != null && applySplitPaths(appInfo, installedInfo.splitCodePaths, null, "installed settings")) {
            return;
        }

        if (hasSplitPaths(appInfo.splitSourceDirs)) {
            ensureSplitNames(appInfo);
            ensureSplitDependencies(appInfo);
            return;
        }

        VLog.w(TAG, "No split APK paths found for " + appInfo.packageName
                + ", sourceDir=" + appInfo.sourceDir);
    }

    private void ensureAppDataLayout(ApplicationInfo appInfo) {
        if (appInfo == null || appInfo.dataDir == null || appInfo.dataDir.length() == 0) {
            return;
        }
        File dataDir = new File(appInfo.dataDir);
        ensureDirectory(dataDir);
        ensureDirectory(new File(dataDir, "cache"));
        ensureDirectory(new File(dataDir, "files"));
        ensureDirectory(new File(dataDir, "code_cache"));
        ensureDirectory(new File(dataDir, "no_backup"));
        ensureDirectory(new File(dataDir, "lib-compressed"));
        ensureDirectory(new File(dataDir, "lib-main"));
        ensureFacebookDexloadFallback(appInfo);
    }

    private void ensureDirectory(File dir) {
        if (dir == null) {
            return;
        }
        if (!dir.exists() && !dir.mkdirs()) {
            VLog.w(TAG, "Unable to create app data directory: " + dir.getPath());
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                Os.chmod(dir.getPath(), 0755);
            } catch (Throwable ignored) {
            }
        }
    }

    private void ensureFacebookDexloadFallback(ApplicationInfo appInfo) {
        if (appInfo == null || !"com.facebook.katana".equals(appInfo.packageName)) {
            return;
        }
        File dataDir = appInfo.dataDir != null && appInfo.dataDir.length() > 0
                ? new File(appInfo.dataDir) : null;
        File libDir = appInfo.nativeLibraryDir != null && appInfo.nativeLibraryDir.length() > 0
                ? new File(appInfo.nativeLibraryDir)
                : VEnvironment.getAppLibDirectory(appInfo.packageName);
        ensureDirectory(libDir);

        List<File> targets = new ArrayList<>(3);
        addDexloadTarget(targets, new File(libDir, "libdexload.so"));
        if (dataDir != null) {
            addDexloadTarget(targets, new File(new File(dataDir, "lib-compressed"), "libdexload.so"));
            addDexloadTarget(targets, new File(new File(dataDir, "lib-main"), "libdexload.so"));
        }
        if (allDexloadTargetsReady(targets)) {
            return;
        }

        File existingDexload = findExistingFacebookDexload(appInfo, libDir);
        if (existingDexload != null) {
            installFacebookDexloadFromFile(existingDexload, targets, "existing library");
            return;
        }

        if (installFacebookDexloadFromApks(appInfo, targets)) {
            return;
        }

        File systemLibFile = new File(isCurrentRuntime64Bit() ? "/system/lib64/liblog.so" : "/system/lib/liblog.so");
        if (systemLibFile.exists()) {
            installFacebookDexloadFromFile(systemLibFile, targets, "system fallback");
        } else {
            VLog.w(TAG, "Facebook dexload fallback source missing: " + systemLibFile.getPath());
        }
    }

    private void addDexloadTarget(List<File> targets, File target) {
        if (target != null) {
            targets.add(target);
        }
    }

    private boolean allDexloadTargetsReady(List<File> targets) {
        if (targets == null || targets.isEmpty()) {
            return true;
        }
        for (File target : targets) {
            if (target == null || !target.exists() || target.length() <= 0) {
                return false;
            }
        }
        return true;
    }

    private File findExistingFacebookDexload(ApplicationInfo appInfo, File virtualLibDir) {
        File existing = findExistingDexloadInDir(virtualLibDir);
        if (existing != null) {
            return existing;
        }
        ApplicationInfo rawHostInfo = getRawHostApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
        existing = findExistingDexloadInDir(getNativeLibraryDirectory(rawHostInfo));
        if (existing != null) {
            return existing;
        }
        try {
            ApplicationInfo hostInfo = VirtualCore.get().getUnHookPackageManager()
                    .getApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
            return findExistingDexloadInDir(getNativeLibraryDirectory(hostInfo));
        } catch (Throwable ignored) {
        }
        return null;
    }

    private File getNativeLibraryDirectory(ApplicationInfo appInfo) {
        if (appInfo == null || appInfo.nativeLibraryDir == null || appInfo.nativeLibraryDir.length() == 0) {
            return null;
        }
        return new File(appInfo.nativeLibraryDir);
    }

    private File findExistingDexloadInDir(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return null;
        }
        File dexload = new File(dir, "libdexload.so");
        return dexload.exists() && dexload.length() > 0 ? dexload : null;
    }

    private void installFacebookDexloadFromFile(File source, List<File> targets, String sourceName) {
        boolean installed = false;
        for (File target : targets) {
            if (target == null || (target.exists() && target.length() > 0)) {
                continue;
            }
            ensureDirectory(target.getParentFile());
            try {
                if (target.exists() && !target.delete()) {
                    VLog.w(TAG, "Unable to replace Facebook dexload target: " + target.getPath());
                    continue;
                }
                if (source.equals(target)) {
                    installed = true;
                } else {
                    FileUtils.copyFile(source, target);
                    chmodExecutable(target);
                    installed = true;
                }
            } catch (Throwable e) {
                VLog.w(TAG, "Unable to install Facebook dexload from " + sourceName
                        + " to " + target.getPath(), e);
            }
        }
        if (installed) {
            VLog.i(TAG, "Installed Facebook dexload from " + sourceName);
        }
    }

    private boolean installFacebookDexloadFromApks(ApplicationInfo appInfo, List<File> targets) {
        List<String> apkPaths = collectFacebookApkPaths(appInfo);
        if (apkPaths.isEmpty()) {
            return false;
        }
        String[] preferredAbis = getRuntimeSupportedAbis();
        for (String apkPath : apkPaths) {
            if (apkPath == null || apkPath.length() == 0) {
                continue;
            }
            File apk = new File(apkPath);
            if (!apk.isFile()) {
                continue;
            }
            try (ZipFile zipFile = new ZipFile(apk)) {
                ZipEntry entry = findDexloadEntry(zipFile, preferredAbis);
                if (entry == null) {
                    continue;
                }
                boolean installed = false;
                for (File target : targets) {
                    if (target == null || (target.exists() && target.length() > 0)) {
                        continue;
                    }
                    ensureDirectory(target.getParentFile());
                    copyZipEntry(zipFile, entry, target);
                    chmodExecutable(target);
                    installed = true;
                }
                if (installed) {
                    VLog.i(TAG, "Extracted Facebook libdexload.so from " + apk.getName());
                    return true;
                }
            } catch (Throwable e) {
                VLog.w(TAG, "Unable to extract Facebook libdexload.so from " + apkPath, e);
            }
        }
        return false;
    }

    private List<String> collectFacebookApkPaths(ApplicationInfo appInfo) {
        List<String> paths = new ArrayList<>();
        addApkPath(paths, appInfo.sourceDir);
        addApkPath(paths, appInfo.publicSourceDir);
        addApkPaths(paths, appInfo.splitSourceDirs);
        addApkPaths(paths, appInfo.splitPublicSourceDirs);

        ApplicationInfo rawHostInfo = getRawHostApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
        addApplicationApkPaths(paths, rawHostInfo);
        try {
            ApplicationInfo hostInfo = VirtualCore.get().getUnHookPackageManager()
                    .getApplicationInfo(appInfo.packageName, PackageManager.GET_META_DATA);
            addApplicationApkPaths(paths, hostInfo);
        } catch (Throwable ignored) {
        }
        String hostSourceDir = rawHostInfo != null ? firstNonEmpty(rawHostInfo.sourceDir, rawHostInfo.publicSourceDir) : null;
        addApkPaths(paths, findSiblingSplitApks(hostSourceDir));
        return paths;
    }

    private void addApplicationApkPaths(List<String> paths, ApplicationInfo appInfo) {
        if (appInfo == null) {
            return;
        }
        addApkPath(paths, appInfo.sourceDir);
        addApkPath(paths, appInfo.publicSourceDir);
        addApkPaths(paths, appInfo.splitSourceDirs);
        addApkPaths(paths, appInfo.splitPublicSourceDirs);
        String sourceDir = firstNonEmpty(appInfo.sourceDir, appInfo.publicSourceDir);
        addApkPaths(paths, findSiblingSplitApks(sourceDir));
    }

    private void addApkPaths(List<String> paths, String[] apkPaths) {
        if (apkPaths == null) {
            return;
        }
        for (String path : apkPaths) {
            addApkPath(paths, path);
        }
    }

    private void addApkPath(List<String> paths, String path) {
        if (path == null || path.length() == 0 || !path.toLowerCase().endsWith(".apk")) {
            return;
        }
        if (!paths.contains(path)) {
            paths.add(path);
        }
    }

    private String[] getRuntimeSupportedAbis() {
        if (isCurrentRuntime64Bit() && Build.SUPPORTED_64_BIT_ABIS != null
                && Build.SUPPORTED_64_BIT_ABIS.length > 0) {
            return Build.SUPPORTED_64_BIT_ABIS;
        }
        if (Build.SUPPORTED_32_BIT_ABIS != null && Build.SUPPORTED_32_BIT_ABIS.length > 0) {
            return Build.SUPPORTED_32_BIT_ABIS;
        }
        return new String[] { Build.CPU_ABI };
    }

    private ZipEntry findDexloadEntry(ZipFile zipFile, String[] preferredAbis) {
        if (preferredAbis != null) {
            for (String abi : preferredAbis) {
                if (abi == null || abi.length() == 0) {
                    continue;
                }
                ZipEntry entry = zipFile.getEntry("lib/" + abi + "/libdexload.so");
                if (entry != null && !entry.isDirectory()) {
                    return entry;
                }
            }
        }
        java.util.Enumeration<? extends ZipEntry> entries = zipFile.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            String name = entry.getName();
            if (!entry.isDirectory() && name.startsWith("lib/")
                    && name.endsWith("/libdexload.so") && !name.contains("../")) {
                return entry;
            }
        }
        return null;
    }

    private void copyZipEntry(ZipFile zipFile, ZipEntry entry, File target) throws java.io.IOException {
        if (target.exists() && !target.delete()) {
            throw new java.io.IOException("Unable to replace " + target.getPath());
        }
        byte[] buffer = new byte[8192];
        try (InputStream input = zipFile.getInputStream(entry);
             FileOutputStream output = new FileOutputStream(target)) {
            int count;
            while ((count = input.read(buffer)) > 0) {
                output.write(buffer, 0, count);
            }
        }
    }

    private void chmodExecutable(File file) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try {
                Os.chmod(file.getPath(), 0755);
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean isCurrentRuntime64Bit() {
        try {
            return Boolean.TRUE.equals(VMRuntime.is64Bit.call(VMRuntime.getRuntime.call()));
        } catch (Throwable ignored) {
            return Build.SUPPORTED_64_BIT_ABIS != null && Build.SUPPORTED_64_BIT_ABIS.length > 0;
        }
    }

    private String[] findVirtualSplitApks(String packageName) {
        File appDir = VEnvironment.getDataAppPackageDirectory(packageName);
        return findSplitApksInDirectory(appDir);
    }

    private boolean applyHostSplitInfo(ApplicationInfo targetInfo, ApplicationInfo hostInfo, String source) {
        if (hostInfo == null) {
            return false;
        }
        String hostSourceDir = firstNonEmpty(hostInfo.sourceDir, hostInfo.publicSourceDir);
        if (isVirtualSourcePath(targetInfo.packageName, hostSourceDir)) {
            VLog.i(TAG, "Ignoring virtualized host info for " + targetInfo.packageName
                    + " from " + source + ", sourceDir=" + hostSourceDir);
            return false;
        }

        boolean changed = false;
        if (hostSourceDir != null && hostSourceDir.length() > 0) {
            targetInfo.sourceDir = firstNonEmpty(hostInfo.sourceDir, hostSourceDir);
            targetInfo.publicSourceDir = firstNonEmpty(hostInfo.publicSourceDir, hostSourceDir);
            changed = true;
        }

        String[] hostSplits = hasSplitPaths(hostInfo.splitSourceDirs)
                ? hostInfo.splitSourceDirs : hostInfo.splitPublicSourceDirs;
        String[] siblingSplits = findSiblingSplitApks(hostSourceDir);
        String[] mergedSplits = mergeSplitPaths(hostSplits, siblingSplits);
        if (hasSplitPaths(mergedSplits)) {
            targetInfo.splitSourceDirs = mergedSplits;
            targetInfo.splitPublicSourceDirs = mergeSplitPaths(hostInfo.splitPublicSourceDirs, siblingSplits);
            if (!hasSplitPaths(targetInfo.splitPublicSourceDirs)) {
                targetInfo.splitPublicSourceDirs = mergedSplits;
            }
            if (hostInfo.splitNames != null && hostInfo.splitNames.length == mergedSplits.length) {
                targetInfo.splitNames = hostInfo.splitNames;
            } else {
                ensureSplitNames(targetInfo);
            }
            ensureSplitDependencies(targetInfo);
            VLog.i(TAG, "Borrowed split APK paths from " + source + " for "
                    + targetInfo.packageName + ", splits=" + targetInfo.splitSourceDirs.length);
            return true;
        }

        if (applySplitPaths(targetInfo, siblingSplits, null, source + " sibling APKs")) {
            return true;
        }
        if (changed) {
            VLog.i(TAG, "Borrowed host base APK path from " + source + " for "
                    + targetInfo.packageName + ", sourceDir=" + targetInfo.sourceDir);
            return true;
        }
        VLog.i(TAG, "Host split check found no splits for " + targetInfo.packageName
                + " from " + source + ", sourceDir=" + hostInfo.sourceDir);
        return false;
    }

    private ApplicationInfo getRawHostApplicationInfo(String packageName, int flags) {
        Object result = callRawPackageManager("getApplicationInfo", packageName, flags, ApplicationInfo.class);
        return result instanceof ApplicationInfo ? (ApplicationInfo) result : null;
    }

    private PackageInfo getRawHostPackageInfo(String packageName, int flags) {
        Object result = callRawPackageManager("getPackageInfo", packageName, flags, PackageInfo.class);
        return result instanceof PackageInfo ? (PackageInfo) result : null;
    }

    private Object callRawPackageManager(String methodName, String packageName, int flags, Class<?> returnType) {
        IInterface rawPM = getRawPackageManager();
        if (rawPM == null) {
            return null;
        }
        Method method = findPackageManagerMethod(rawPM.getClass(), methodName, returnType);
        if (method == null) {
            VLog.w(TAG, "Raw PackageManager method not found: " + methodName);
            return null;
        }
        Object[] args = buildPackageManagerArgs(method.getParameterTypes(), packageName, flags);
        if (args == null) {
            return null;
        }
        try {
            method.setAccessible(true);
            return method.invoke(rawPM, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getTargetException();
            if (cause instanceof PackageManager.NameNotFoundException) {
                return null;
            }
            VLog.w(TAG, "Raw PackageManager " + methodName + " failed for "
                    + packageName + ": " + cause);
        } catch (Throwable e) {
            VLog.w(TAG, "Raw PackageManager " + methodName + " failed for "
                    + packageName + ": " + e);
        }
        return null;
    }

    private IInterface getRawPackageManager() {
        try {
            MethodInvocationStub<IInterface> stub = InvocationStubManager.getInstance()
                    .getInvocationStub(PackageManagerStub.class);
            if (stub != null && stub.getBaseInterface() != null) {
                return stub.getBaseInterface();
            }
        } catch (Throwable e) {
            VLog.w(TAG, "Unable to read raw PackageManager from hook: " + e.getMessage());
        }
        return null;
    }

    private Method findPackageManagerMethod(Class<?> pmClass, String methodName, Class<?> returnType) {
        for (Method method : pmClass.getMethods()) {
            if (!methodName.equals(method.getName())) {
                continue;
            }
            if (!returnType.isAssignableFrom(method.getReturnType())) {
                continue;
            }
            Class<?>[] parameterTypes = method.getParameterTypes();
            if (parameterTypes.length < 2 || parameterTypes.length > 3) {
                continue;
            }
            if (parameterTypes[0] == String.class && supportsPackageManagerArgs(parameterTypes)) {
                return method;
            }
        }
        return null;
    }

    private boolean supportsPackageManagerArgs(Class<?>[] parameterTypes) {
        for (int i = 1; i < parameterTypes.length; i++) {
            Class<?> type = parameterTypes[i];
            if (type != int.class && type != long.class && type != Integer.class && type != Long.class) {
                return false;
            }
        }
        return true;
    }

    private Object[] buildPackageManagerArgs(Class<?>[] parameterTypes, String packageName, int flags) {
        Object[] args = new Object[parameterTypes.length];
        args[0] = packageName;
        int numericIndex = 0;
        for (int i = 1; i < parameterTypes.length; i++) {
            Class<?> type = parameterTypes[i];
            boolean flagArg = numericIndex == 0;
            numericIndex++;
            if (type == long.class || type == Long.class) {
                args[i] = flagArg ? (long) flags : 0L;
            } else if (type == int.class || type == Integer.class) {
                args[i] = flagArg ? flags : 0;
            } else {
                return null;
            }
        }
        return args;
    }

    private boolean applySplitPaths(ApplicationInfo appInfo, String[] splitPaths, String[] publicSplitPaths, String source) {
        if (!hasSplitPaths(splitPaths)) {
            return false;
        }
        appInfo.splitSourceDirs = splitPaths;
        appInfo.splitPublicSourceDirs = hasSplitPaths(publicSplitPaths) ? publicSplitPaths : splitPaths;
        ensureSplitNames(appInfo);
        ensureSplitDependencies(appInfo);
        VLog.i(TAG, "Recovered split APK paths from " + source + " for "
                + appInfo.packageName + ", splits=" + splitPaths.length);
        return true;
    }

    private String[] findSiblingSplitApks(String sourcePath) {
        if (sourcePath == null || sourcePath.length() == 0) {
            return null;
        }
        File sourceFile = new File(sourcePath);
        File parent = sourceFile.isDirectory() ? sourceFile : sourceFile.getParentFile();
        return findSplitApksInDirectory(parent);
    }

    private String[] findSplitApksInDirectory(File directory) {
        if (directory == null || !directory.isDirectory()) {
            return null;
        }
        File[] splitFiles = directory.listFiles((dir, name) -> {
            String lowerName = name.toLowerCase();
            return lowerName.endsWith(".apk") && !"base.apk".equals(lowerName);
        });
        if (splitFiles == null || splitFiles.length == 0) {
            return null;
        }
        Arrays.sort(splitFiles, (left, right) -> left.getName().compareTo(right.getName()));
        String[] splitPaths = new String[splitFiles.length];
        for (int i = 0; i < splitFiles.length; i++) {
            splitPaths[i] = splitFiles[i].getPath();
        }
        return splitPaths;
    }

    private boolean hasSplitPaths(String[] paths) {
        return paths != null && paths.length > 0;
    }

    private String[] mergeSplitPaths(String[] first, String[] second) {
        List<String> merged = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        addSplitPaths(merged, seen, first);
        addSplitPaths(merged, seen, second);
        return merged.isEmpty() ? null : merged.toArray(new String[merged.size()]);
    }

    private void addSplitPaths(List<String> merged, HashSet<String> seen, String[] paths) {
        if (paths == null) {
            return;
        }
        for (String path : paths) {
            if (path == null || path.length() == 0) {
                continue;
            }
            String lowerName = new File(path).getName().toLowerCase();
            if (!lowerName.endsWith(".apk") || "base.apk".equals(lowerName)) {
                continue;
            }
            if (seen.add(path)) {
                merged.add(path);
            }
        }
    }

    private boolean isVirtualSourcePath(String packageName, String sourcePath) {
        if (sourcePath == null || sourcePath.length() == 0) {
            return false;
        }
        String virtualPath = VEnvironment.getDataAppPackageDirectory(packageName).getPath();
        return sourcePath.equals(virtualPath) || sourcePath.startsWith(virtualPath + File.separator);
    }

    private void ensureSplitNames(ApplicationInfo appInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || appInfo == null
                || appInfo.splitSourceDirs == null) {
            return;
        }
        if (appInfo.splitNames != null && appInfo.splitNames.length == appInfo.splitSourceDirs.length) {
            return;
        }
        appInfo.splitNames = new String[appInfo.splitSourceDirs.length];
        for (int i = 0; i < appInfo.splitSourceDirs.length; i++) {
            appInfo.splitNames[i] = deriveSplitName(appInfo.splitSourceDirs[i], i);
        }
    }

    /**
     * Ensure {@code ApplicationInfo.splitDependencies} is initialized when split
     * source dirs are present. On Android 16 (API 36), {@code LoadedApk} uses
     * {@code SplitDependencyLoaderImpl} which dereferences {@code splitDependencies}
     * unconditionally via {@code SparseArray.get(int)}.  Leaving it null causes an NPE
     * inside {@code SplitDependencyLoader.collectConfigSplitIndices()}.
     *
     * Each split is assigned an empty dependency array (no config-dependencies between
     * them), which is the same as what the real PackageManagerService produces for
     * splits that have no configSplit declaration in their manifest.
     */
    private void ensureSplitDependencies(ApplicationInfo appInfo) {
        if (appInfo == null || appInfo.splitSourceDirs == null) {
            return;
        }
        try {
            android.util.SparseArray existing = Reflect.on(appInfo).get("splitDependencies");
            if (existing != null) {
                return;
            }
            int splitCount = appInfo.splitSourceDirs.length;
            android.util.SparseArray<int[]> deps = new android.util.SparseArray<>(splitCount);
            for (int i = 0; i < splitCount; i++) {
                deps.put(i, new int[0]);
            }
            Reflect.on(appInfo).set("splitDependencies", deps);
        } catch (Throwable ignored) {
        }
    }

    private String deriveSplitName(String splitPath, int index) {
        if (splitPath != null) {
            String fileName = new File(splitPath).getName();
            String lowerName = fileName.toLowerCase();
            if (lowerName.endsWith(".apk")) {
                fileName = fileName.substring(0, fileName.length() - 4);
            }
            if (fileName.startsWith("split_") && fileName.length() > "split_".length()) {
                fileName = fileName.substring("split_".length());
            }
            if (fileName.length() > 0 && !"base".equalsIgnoreCase(fileName)) {
                return fileName;
            }
        }
        return "split_" + index;
    }

    private void syncLoadedApkPaths(Object loadedApk, ApplicationInfo appInfo) {
        if (loadedApk == null || appInfo == null) {
            return;
        }
        setLoadedApkField(LoadedApk.mApplicationInfo, loadedApk, appInfo);
        setLoadedApkField(LoadedApk.mPackageName, loadedApk, appInfo.packageName);
        setLoadedApkField(LoadedApk.mAppDir, loadedApk, firstNonEmpty(appInfo.sourceDir, appInfo.publicSourceDir));
        setLoadedApkField(LoadedApk.mResDir, loadedApk, firstNonEmpty(appInfo.publicSourceDir, appInfo.sourceDir));
        setLoadedApkField(LoadedApk.mSplitAppDirs, loadedApk, appInfo.splitSourceDirs);
        setLoadedApkField(LoadedApk.mSplitResDirs, loadedApk,
                appInfo.splitPublicSourceDirs != null ? appInfo.splitPublicSourceDirs : appInfo.splitSourceDirs);
        setLoadedApkField(LoadedApk.mResources, loadedApk, null);
        setLoadedApkField(LoadedApk.mDataDir, loadedApk, appInfo.dataDir);
        setLoadedApkField(LoadedApk.mLibDir, loadedApk, appInfo.nativeLibraryDir);
        if (appInfo.dataDir != null && appInfo.dataDir.length() > 0) {
            File dataDir = new File(appInfo.dataDir);
            setLoadedApkField(LoadedApk.mDataDirFile, loadedApk, dataDir);
            setLoadedApkField(LoadedApk.mCredentialProtectedDataDirFile, loadedApk, dataDir);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && appInfo.deviceProtectedDataDir != null) {
            setLoadedApkField(LoadedApk.mDeviceProtectedDataDirFile, loadedApk,
                    new File(appInfo.deviceProtectedDataDir));
        }
        VLog.i(TAG, "Synced LoadedApk paths for " + appInfo.packageName
                + ", splits=" + (appInfo.splitSourceDirs == null ? 0 : appInfo.splitSourceDirs.length));
    }

    private <T> void setLoadedApkField(mirror.RefObject<T> field, Object loadedApk, T value) {
        if (field != null) {
            field.set(loadedApk, value);
        }
    }

    private String firstNonEmpty(String first, String second) {
        return first != null && first.length() > 0 ? first : second;
    }

    private Application makeApplication(AppBindData data, Context context, ClassLoader classLoader) {
        Throwable frameworkError = null;
        try {
            Application application = LoadedApk.makeApplication.callWithException(data.info, false, null);
            if (application != null) {
                return application;
            }
            frameworkError = new NullPointerException("LoadedApk.makeApplication returned null for " + data.appInfo.packageName);
        } catch (Throwable e) {
            frameworkError = e;
            VLog.e(TAG, "LoadedApk.makeApplication failed for %s\n%s",
                    data.appInfo.packageName, VLog.getStackTraceString(e));
        }

        try {
            Application fallback = newApplicationFallback(data, context, classLoader);
            VLog.w(TAG, "Created application with manual fallback for " + data.appInfo.packageName);
            return fallback;
        } catch (Throwable fallbackError) {
            RuntimeException crash = new RuntimeException(
                    "Unable to instantiate application for " + data.appInfo.packageName,
                    fallbackError
            );
            if (frameworkError != null) {
                crash.addSuppressed(frameworkError);
            }
            throw crash;
        }
    }

    private Application newApplicationFallback(AppBindData data, Context context, ClassLoader classLoader) throws Throwable {
        String className = data.appInfo.className;
        if (className == null) {
            className = Application.class.getName();
        }

        Application application;
        try {
            application = mInstrumentation.newApplication(classLoader, className, context);
        } catch (ClassNotFoundException e) {
            if (!isMissingMultiDexApplication(className)) {
                throw e;
            }
            VLog.w(TAG, "Missing %s, falling back to plain Application", className);
            application = mInstrumentation.newApplication(classLoader, Application.class.getName(), context);
        }
        try {
            Reflect.on(context).call("setOuterContext", application);
        } catch (Throwable e) {
            VLog.w(TAG, "Unable to set application outer context\n%s", VLog.getStackTraceString(e));
        }

        if (LoadedApk.mApplication != null) {
            LoadedApk.mApplication.set(data.info, application);
        }
        if (ActivityThread.mAllApplications != null) {
            List<Application> applications = ActivityThread.mAllApplications.get(VirtualCore.mainThread());
            if (applications != null && !applications.contains(application)) {
                applications.add(application);
            }
        }
        return application;
    }

    private boolean isMissingMultiDexApplication(String className) {
        return "androidx.multidex.MultiDexApplication".equals(className)
                || "android.support.multidex.MultiDexApplication".equals(className);
    }

    private void setupUncaughtHandler() {
        // Also set a DefaultUncaughtExceptionHandler as a safety net.
        // On Android 12+, ThreadGroup internal fields may have changed,
        // causing the RootThreadGroup insertion to silently fail.
        // This ensures all uncaught exceptions (especially from WebView/Chromium
        // background threads) are caught and don't kill the virtual process.
        final Thread.UncaughtExceptionHandler previousHandler =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                CrashHandler handler = VClientImpl.gClient.crashHandler;
                if (handler != null) {
                    handler.handleUncaughtException(t, e);
                } else if (previousHandler != null) {
                    previousHandler.uncaughtException(t, e);
                } else {
                    VLog.e("uncaught", e);
                    System.exit(0);
                }
            }
        });

        ThreadGroup root = Thread.currentThread().getThreadGroup();
        while (root.getParent() != null) {
            root = root.getParent();
        }
        ThreadGroup newRoot = new RootThreadGroup(root);
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            final List<ThreadGroup> groups = mirror.java.lang.ThreadGroup.groups.get(root);
            //noinspection SynchronizationOnLocalVariableOrMethodParameter
            synchronized (groups) {
                List<ThreadGroup> newGroups = new ArrayList<>(groups);
                newGroups.remove(newRoot);
                mirror.java.lang.ThreadGroup.groups.set(newRoot, newGroups);
                groups.clear();
                groups.add(newRoot);
                mirror.java.lang.ThreadGroup.groups.set(root, groups);
                for (ThreadGroup group : newGroups) {
                    if (group == newRoot) {
                        continue;
                    }
                    mirror.java.lang.ThreadGroup.parent.set(group, newRoot);
                }
            }
        } else {
            final ThreadGroup[] groups = ThreadGroupN.groups.get(root);
            //noinspection SynchronizationOnLocalVariableOrMethodParameter
            synchronized (groups) {
                ThreadGroup[] newGroups = groups.clone();
                ThreadGroupN.groups.set(newRoot, newGroups);
                ThreadGroupN.groups.set(root, new ThreadGroup[]{newRoot});
                for (Object group : newGroups) {
                    if (group == newRoot) {
                        continue;
                    }
                    ThreadGroupN.parent.set(group, newRoot);
                }
                ThreadGroupN.ngroups.set(root, 1);
            }
        }
    }

    @SuppressLint("SdCardPath")
    private void startIOUniformer() {
        ApplicationInfo info = mBoundApplication.appInfo;
        int userId = VUserHandle.myUserId();
        String wifiMacAddressFile = deviceInfo.getWifiFile(userId).getPath();
        NativeEngine.redirectDirectory("/sys/class/net/wlan0/address", wifiMacAddressFile);
        NativeEngine.redirectDirectory("/sys/class/net/eth0/address", wifiMacAddressFile);
        NativeEngine.redirectDirectory("/sys/class/net/wifi/address", wifiMacAddressFile);

        NativeEngine.redirectDirectory("/data/data/" + info.packageName, info.dataDir);
        NativeEngine.redirectDirectory("/data/user/0/" + info.packageName, info.dataDir);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            NativeEngine.redirectDirectory("/data/user_de/0/" + info.packageName, info.dataDir);
        }

        String libPath = VEnvironment.getAppLibDirectory(info.packageName).getAbsolutePath();
        String userLibPath = new File(VEnvironment.getUserSystemDirectory(userId), info.packageName + "/lib").getAbsolutePath();
        NativeEngine.redirectDirectory(userLibPath, libPath);
        NativeEngine.redirectDirectory("/data/data/" + info.packageName + "/lib/", libPath);
        NativeEngine.redirectDirectory("/data/user/0/" + info.packageName + "/lib/", libPath);

        File dataUserLib = new File(VEnvironment.getDataUserPackageDirectory(userId, info.packageName), "lib");
        if (!dataUserLib.exists()) {
            try {
                Os.symlink(libPath, dataUserLib.getPath());
            } catch (ErrnoException e) {
                VLog.w(TAG, "symlink error", e);
            }
        }

        try {
            setupVirtualStorage(info, userId);
        } catch (Throwable e) {
            VLog.w(TAG, "setupVirtualStorage failed, skipping storage redirect", e);
        }

        // Libc inline hooks removed — Java-level redirect via LibCoreStub handles all path redirection
        VLog.i(TAG, "IO redirect ready (Java-level) for " + info.packageName);
    }


    private void setupVirtualStorage(ApplicationInfo info, int userId) {
        VirtualStorageManager vsManager = VirtualStorageManager.get();
        boolean enable = vsManager.isVirtualStorageEnable(info.packageName, userId);

        // Even if VirtualStorageManager says disabled (or vsDir doesn't exist yet),
        // we still must install storage redirects for Android/data and Android/obb,
        // otherwise Java-level path redirection will never trigger.
        if (!enable && !(Build.VERSION.SDK_INT >= 30)) {
            VLog.w(TAG, "Virtual storage disabled by config for %s (user=%d), but continuing to install redirects to fix Java-level storage redirection.",
                    info.packageName, userId);
        }

        // Use the same /storage/emulated/0/SdCard root as Context and StorageVolume.
        File vsDir = VEnvironment.getVirtualStorageBaseDir();
        if (vsDir == null) {
            VLog.w(TAG, "Unable to create virtual storage for %s (user=%d).", info.packageName, userId);
            return;
        }
        VLog.i(TAG, "Virtual storage for " + info.packageName + ": " + vsDir.getPath());

        for (String androidDir : new String[] {"Android/data", "Android/obb", "Android/media"}) {
            File virtualDir = new File(vsDir, androidDir);
            if (!virtualDir.exists() && !virtualDir.mkdirs()) {
                VLog.w(TAG, "Unable to create virtual storage directory %s for %s (user=%d).",
                        virtualDir.getAbsolutePath(), info.packageName, userId);
            }
        }

        HashSet<String> storageRoots = getMountPoints();
        storageRoots.add(getPrimaryExternalStorageRoot().getAbsolutePath());
        File environmentRoot = Environment.getExternalStorageDirectory();
        if (environmentRoot != null) {
            storageRoots.add(environmentRoot.getAbsolutePath());
        }

        // Media directories that should be redirected under SdCard:
        // These are NOT whitelisted on the real storage paths — instead, redirect rules
        // are added below so that cloned apps see their own isolated copies under
        // /storage/emulated/0/SdCard/<MediaDir>/
        // This makes SdCard act as isolated shared Android storage.
        Set<String> mediaDirs = new HashSet<>();
        mediaDirs.add(Environment.DIRECTORY_PODCASTS);
        mediaDirs.add(Environment.DIRECTORY_RINGTONES);
        mediaDirs.add(Environment.DIRECTORY_ALARMS);
        mediaDirs.add(Environment.DIRECTORY_NOTIFICATIONS);
        mediaDirs.add(Environment.DIRECTORY_PICTURES);
        mediaDirs.add(Environment.DIRECTORY_MUSIC);
        mediaDirs.add(Environment.DIRECTORY_MOVIES);
        mediaDirs.add(Environment.DIRECTORY_DOWNLOADS);
        mediaDirs.add(Environment.DIRECTORY_DCIM);
        if (Build.VERSION.SDK_INT >= 19) {
            mediaDirs.add(Environment.DIRECTORY_DOCUMENTS);
        }

        // Ensure the isolated media directories exist under SdCard even when
        // the corresponding host directories do not exist yet.
        for (String mediaDir : mediaDirs) {
            File virtualDir = new File(vsDir, mediaDir);
            if (!virtualDir.exists() && !virtualDir.mkdirs()) {
                VLog.w(TAG, "Unable to create isolated media directory %s for %s (user=%d).",
                        virtualDir.getAbsolutePath(), info.packageName, userId);
            }
        }

        String vsPath = vsDir.getAbsolutePath();
        NativeEngine.whitelist(vsPath, true);

        // Directory-root redirect targets (without package name suffix):
        // These handle the case when apps access Android/data/ or Android/obb/ directly
        // and then navigate into subdirectories.
        String privateDataRootPath = new File(vsDir, "Android/data").getAbsolutePath();
        if (!privateDataRootPath.endsWith("/")) {
            privateDataRootPath = privateDataRootPath + "/";
        }
        NativeEngine.whitelist(privateDataRootPath, true);

        String privateObbRootPath = new File(vsDir, "Android/obb").getAbsolutePath();
        if (!privateObbRootPath.endsWith("/")) {
            privateObbRootPath = privateObbRootPath + "/";
        }
        NativeEngine.whitelist(privateObbRootPath, true);

        // Package-scoped redirect targets (WITH package name suffix):
        // e.g. /storage/emulated/0/SdCard/Android/obb/com.pubg.imobile/
        // These are used for pkg-scoped redirects so the path maps 1:1.
        String privateDataPkgPath = new File(new File(vsDir, "Android/data"), info.packageName).getAbsolutePath();
        if (!privateDataPkgPath.endsWith("/")) {
            privateDataPkgPath = privateDataPkgPath + "/";
        }
        NativeEngine.whitelist(privateDataPkgPath, true);

        String privateObbPkgPath = new File(new File(vsDir, "Android/obb"), info.packageName).getAbsolutePath();
        if (!privateObbPkgPath.endsWith("/")) {
            privateObbPkgPath = privateObbPkgPath + "/";
        }
        NativeEngine.whitelist(privateObbPkgPath, true);

        for (String storageRoot : storageRoots) {
            // NOTE: Media directories (DCIM, Pictures, etc.) are NOT whitelisted here.
            // Instead, they are redirected via the storageRoot -> vsPath redirect below,
            // so all cloned app data stays isolated under SdCard.
            // Only whitelist the OBB and data directories for Android 11+ scoped storage.
            for (String mediaDir : mediaDirs) {
                // Ensure the corresponding virtual media directory exists under SdCard.
                File virtualMediaDir = new File(vsDir, mediaDir);
                if (!virtualMediaDir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    virtualMediaDir.mkdirs();
                }
            }

            // Android 11 -> see https://developer.android.com/training/data-storage#scoped-storage
            // 安卓11 打开这个链接看看 https://developer.android.google.cn/training/data-storage#scoped-storage
            // see https://android-opengrok.bangnimang.net/android-11.0.0_r8/xref/frameworks/base/core/java/android/os/Environment.java
            //
            // redirect:
            //   <storageRoot>/Android/data/<pkg>/ -> <SdCard>/Android/data/<pkg>/
            //   <storageRoot>/Android/obb/<pkg>/  -> <SdCard>/Android/obb/<pkg>/
            //
            // NOTE: many apps use a concrete <pkg> prefix (not just Android/data/ root),
            // so install explicit <pkg>-scoped rules in addition to directory-root rules.

            String pkg = info.packageName;

            String srcDataRoot = new File(storageRoot, "Android/data/").getAbsolutePath();
            String srcObbRoot = new File(storageRoot, "Android/obb/").getAbsolutePath();

            // IMPORTANT: Add pkg-scoped redirects FIRST so they are checked before directory-root
            // redirects in forwardRedirectPath() (LinkedHashMap iteration order).
            // This ensures that when an app accesses:
            //   /storage/emulated/0/Android/obb/com.pubg.imobile/main.obb
            // The pkg-scoped rule matches first and correctly redirects to:
            //   /storage/emulated/0/SdCard/Android/obb/com.pubg.imobile/main.obb
            // Without the package name being doubled by a directory-root prefix match.

            // explicit <pkg>-scoped redirects (stronger match, added first)
            String srcDataPkg = new File(storageRoot, "Android/data/" + pkg + "/").getAbsolutePath();
            String srcObbPkg = new File(storageRoot, "Android/obb/" + pkg + "/").getAbsolutePath();

            NativeEngine.redirectDirectory(srcDataPkg, privateDataPkgPath);
            NativeEngine.redirectDirectory(srcObbPkg, privateObbPkgPath);

            // Some framework APIs derive external app-specific paths from the host
            // package identity because the virtual process runs with the host UID.
            // Redirect those host-package paths to the cloned app's isolated storage.
            String hostPkg = VirtualCore.get().getHostPkg();
            if (hostPkg != null && !hostPkg.equals(pkg)) {
                String srcHostDataPkg = new File(storageRoot, "Android/data/" + hostPkg + "/").getAbsolutePath();
                String srcHostObbPkg = new File(storageRoot, "Android/obb/" + hostPkg + "/").getAbsolutePath();
                NativeEngine.redirectDirectory(srcHostDataPkg, privateDataPkgPath);
                NativeEngine.redirectDirectory(srcHostObbPkg, privateObbPkgPath);
            }

            // directory-root redirects (weaker match, added second — only matches if no pkg-scoped rule matched)
            NativeEngine.redirectDirectory(srcDataRoot, privateDataRootPath);
            NativeEngine.redirectDirectory(srcObbRoot, privateObbRootPath);

            // Standard media collection paths are isolated under their matching
            // SdCard media subdirectories.
            for (String mediaDir : mediaDirs) {
                String srcMediaPath = new File(storageRoot, mediaDir).getAbsolutePath();
                String virtualMediaPath = new File(vsDir, mediaDir).getAbsolutePath();
                NativeEngine.redirectDirectory(srcMediaPath, virtualMediaPath);
            }

            // redirect /sdcard/ -> vsdcard
            NativeEngine.redirectDirectory(storageRoot, vsPath);
        }
    }

    @SuppressLint("SdCardPath")
    private static File getPrimaryExternalStorageRoot() {
        return new File(PRIMARY_EXTERNAL_ROOT);
    }

    @SuppressLint("SdCardPath")
    private HashSet<String> getMountPoints() {
        HashSet<String> mountPoints = new HashSet<>(3);
        mountPoints.add("/mnt/sdcard/");
        mountPoints.add("/sdcard/");
        // Redmi 10X Pro, Pixel 5... More mount points?
        // 1@die.lu
        mountPoints.add("/storage/self/primary/");
        String[] points = StorageManagerCompat.getAllPoints(VirtualCore.get().getContext());
        if (points != null) {
            Collections.addAll(mountPoints, points);
        }
        return mountPoints;

    }

    private Context createPackageContext(String packageName) {
        try {
            Context hostContext = VirtualCore.get().getContext();
            return hostContext.createPackageContext(packageName, Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            VirtualRuntime.crash(new RemoteException());
        }
        throw new RuntimeException();
    }

    private Object fixBoundApp(AppBindData data) {
        Object thread = VirtualCore.mainThread();
        Object boundApp = mirror.android.app.ActivityThread.mBoundApplication.get(thread);
        mirror.android.app.ActivityThread.AppBindData.appInfo.set(boundApp, data.appInfo);
        mirror.android.app.ActivityThread.AppBindData.processName.set(boundApp, data.processName);
        mirror.android.app.ActivityThread.AppBindData.instrumentationName.set(
                boundApp,
                new ComponentName(data.appInfo.packageName, Instrumentation.class.getName())
        );
        ActivityThread.AppBindData.providers.set(boundApp, data.providers);
        return boundApp;
    }

    private void installContentProviders(Context app, List<ProviderInfo> providers) {
        long origId = Binder.clearCallingIdentity();
        Object mainThread = VirtualCore.mainThread();
        try {
            for (ProviderInfo cpi : providers) {
                try {
                    ActivityThread.installProvider(mainThread, app, cpi, null);
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            }
        } finally {
            Binder.restoreCallingIdentity(origId);
        }
    }

    @Override
    public IBinder acquireProviderClient(ProviderInfo info) {
        if (mTempLock != null) {
            mTempLock.block();
        }
        if (!isBound()) {
            VClientImpl.get().bindApplication(info.packageName, info.processName);
        }
        IInterface provider = null;
        String[] authorities = info.authority.split(";");
        String authority = authorities.length == 0 ? info.authority : authorities[0];
        ContentResolver resolver = VirtualCore.get().getContext().getContentResolver();
        ContentProviderClient client = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                client = resolver.acquireUnstableContentProviderClient(authority);
            } else {
                client = resolver.acquireContentProviderClient(authority);
            }
        } catch (Throwable e) {
            VLog.e(TAG, "", e);
        }
        if (client != null) {
            provider = mirror.android.content.ContentProviderClient.mContentProvider.get(client);
            client.release();
        }
        return provider != null ? provider.asBinder() : null;
    }

    private void fixInstalledProviders() {
        clearSettingProvider();
        Map clientMap = ActivityThread.mProviderMap.get(VirtualCore.mainThread());
        for (Object clientRecord : clientMap.values()) {
            if (BuildCompat.isOreo()) {
                IInterface provider = ActivityThread.ProviderClientRecordJB.mProvider.get(clientRecord);
                Object holder = ActivityThread.ProviderClientRecordJB.mHolder.get(clientRecord);
                if (holder == null) {
                    continue;
                }
                ProviderInfo info = ContentProviderHolderOreo.info.get(holder);
                if (!info.authority.startsWith(VASettings.STUB_CP_AUTHORITY)) {
                    provider = ProviderHook.createProxy(true, info.authority, provider);
                    ActivityThread.ProviderClientRecordJB.mProvider.set(clientRecord, provider);
                    ContentProviderHolderOreo.provider.set(holder, provider);
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
                IInterface provider = ActivityThread.ProviderClientRecordJB.mProvider.get(clientRecord);
                Object holder = ActivityThread.ProviderClientRecordJB.mHolder.get(clientRecord);
                if (holder == null) {
                    continue;
                }
                ProviderInfo info = IActivityManager.ContentProviderHolder.info.get(holder);
                if (!info.authority.startsWith(VASettings.STUB_CP_AUTHORITY)) {
                    provider = ProviderHook.createProxy(true, info.authority, provider);
                    ActivityThread.ProviderClientRecordJB.mProvider.set(clientRecord, provider);
                    IActivityManager.ContentProviderHolder.provider.set(holder, provider);
                }
            } else {
                String authority = ActivityThread.ProviderClientRecord.mName.get(clientRecord);
                IInterface provider = ActivityThread.ProviderClientRecord.mProvider.get(clientRecord);
                if (provider != null && !authority.startsWith(VASettings.STUB_CP_AUTHORITY)) {
                    provider = ProviderHook.createProxy(true, authority, provider);
                    ActivityThread.ProviderClientRecord.mProvider.set(clientRecord, provider);
                }
            }
        }

    }

    private void clearSettingProvider() {
        Object cache;
        cache = Settings.System.sNameValueCache.get();
        if (cache != null) {
            clearContentProvider(cache);
        }
        cache = Settings.Secure.sNameValueCache.get();
        if (cache != null) {
            clearContentProvider(cache);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN_MR1 && Settings.Global.TYPE != null) {
            cache = Settings.Global.sNameValueCache.get();
            if (cache != null) {
                clearContentProvider(cache);
            }
        }
    }

    private static void clearContentProvider(Object cache) {
        if (BuildCompat.isOreo()) {
            Object holder = Settings.NameValueCacheOreo.mProviderHolder.get(cache);
            if (holder != null) {
                Settings.ContentProviderHolder.mContentProvider.set(holder, null);
            }
        } else {
            Settings.NameValueCache.mContentProvider.set(cache, null);
        }
    }

    @Override
    public void finishActivity(IBinder token) {
        VActivityManager.get().finishActivity(token);
    }

    @Override
    public void scheduleNewIntent(String creator, IBinder token, Intent intent) {
        NewIntentData data = new NewIntentData();
        data.creator = creator;
        data.token = token;
        data.intent = intent;
        sendMessage(NEW_INTENT, data);
    }

    @Override
    public void scheduleReceiver(String processName, ComponentName component, Intent intent, PendingResultData resultData) {
        ReceiverData receiverData = new ReceiverData();
        receiverData.resultData = resultData;
        receiverData.intent = intent;
        receiverData.component = component;
        receiverData.processName = processName;
        sendMessage(RECEIVER, receiverData);
    }

    private void handleReceiver(ReceiverData data) {
        BroadcastReceiver.PendingResult result = data.resultData.build();
        try {
            if (!isBound()) {
                bindApplication(data.component.getPackageName(), data.processName);
            }
            Context context = mInitialApplication.getBaseContext();
            Context receiverContext = ContextImpl.getReceiverRestrictedContext.call(context);
            String className = data.component.getClassName();
            BroadcastReceiver receiver = (BroadcastReceiver) context.getClassLoader().loadClass(className).newInstance();
            mirror.android.content.BroadcastReceiver.setPendingResult.call(receiver, result);
            data.intent.setExtrasClassLoader(context.getClassLoader());
            ComponentUtils.mergeIntentExtras(data.intent, context.getClassLoader());
            if (data.intent.getComponent() == null) {
                data.intent.setComponent(data.component);
            }
            receiver.onReceive(receiverContext, data.intent);
            if (mirror.android.content.BroadcastReceiver.getPendingResult.call(receiver) != null) {
                result.finish();
            }
        } catch (Exception e) {
            // must be this for misjudge of anti-virus!!
            throw new RuntimeException(String.format("Unable to start receiver: %s ", data.component), e);
        }
        VActivityManager.get().broadcastFinish(data.resultData);
    }

    @Override
    public IBinder createProxyService(ComponentName component, IBinder binder) {
        return ProxyServiceFactory.getProxyService(getCurrentApplication(), component, binder);
    }

    @Override
    public String getDebugInfo() {
        return "process : " + VirtualRuntime.getProcessName() + "\n" +
                "initialPkg : " + VirtualRuntime.getInitialPackageName() + "\n" +
                "vuid : " + vuid;
    }

    private static class RootThreadGroup extends ThreadGroup {

        RootThreadGroup(ThreadGroup parent) {
            super(parent, "VA-Root");
        }

        @Override
        public void uncaughtException(Thread t, Throwable e) {
            CrashHandler handler = VClientImpl.gClient.crashHandler;
            if (handler != null) {
                handler.handleUncaughtException(t, e);
            } else {
                VLog.e("uncaught", e);
                System.exit(0);
            }
        }
    }

    private final class NewIntentData {
        String creator;
        IBinder token;
        Intent intent;
    }

    private final class AppBindData {
        String processName;
        ApplicationInfo appInfo;
        List<ProviderInfo> providers;
        Object info;
    }

    private final class ReceiverData {
        PendingResultData resultData;
        Intent intent;
        ComponentName component;
        String processName;
    }

    private class H extends Handler {

        private H() {
            super(Looper.getMainLooper());
        }

        @Override
        public void handleMessage(Message msg) {
            switch (msg.what) {
                case NEW_INTENT: {
                    handleNewIntent((NewIntentData) msg.obj);
                }
                break;
                case RECEIVER: {
                    handleReceiver((ReceiverData) msg.obj);
                }
            }
        }
    }
}
