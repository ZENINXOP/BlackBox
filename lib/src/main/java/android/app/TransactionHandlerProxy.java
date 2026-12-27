// Telegram - @ZENINXOP
package android.app;

import android.app.ActivityThread.ActivityClientRecord;
import android.app.servertransaction.PendingTransactionActions;
import android.app.servertransaction.TransactionExecutor;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.res.CompatibilityInfo;
import android.content.res.Configuration;
import android.os.IBinder;
import android.os.Parcelable;
import android.util.Log;
import android.util.MergedConfiguration;
import android.view.DisplayAdjustments;
import android.view.SurfaceControl;

import com.lody.virtual.client.VClientImpl;
import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.helper.utils.ComponentUtils;
import com.lody.virtual.remote.InstalledAppInfo;
import com.lody.virtual.remote.StubActivityRecord;

import java.util.List;
import java.util.Map;

import mirror.android.app.ActivityManagerNative;
import mirror.android.app.IActivityManager;
import mirror.com.android.internal.content.ReferrerIntent;


/**
 * @author weishu
 * @date 2018/8/7.
 */
public class TransactionHandlerProxy extends ClientTransactionHandler {

    private static final String TAG = "TransactionHandlerProxy";

    private ClientTransactionHandler originalHandler;

    public TransactionHandlerProxy(ClientTransactionHandler originalHandler) {
        this.originalHandler = originalHandler;
    }

    @Override
    TransactionExecutor getTransactionExecutor() {
        return originalHandler.getTransactionExecutor();
    }

    @Override
    void sendMessage(int what, Object obj) {
        originalHandler.sendMessage(what, obj);
    }

    @Override
    public void updatePendingConfiguration(Configuration config) {
        originalHandler.updatePendingConfiguration(config);
    }

    @Override
    public void updateProcessState(int processState, boolean fromIpc) {
        originalHandler.updateProcessState(processState, fromIpc);
    }

    @Override
    public void handleDestroyActivity(IBinder token, boolean finishing, int configChanges, boolean getNonConfigInstance, String reason) {
        originalHandler.handleDestroyActivity(token, finishing, configChanges, getNonConfigInstance, reason);
    }

    @Override
    public void handlePauseActivity(IBinder token, boolean finished, boolean userLeaving, int configChanges, PendingTransactionActions pendingActions, String reason) {
        originalHandler.handlePauseActivity(token, finished, userLeaving, configChanges, pendingActions, reason);
    }

    @Override
    public void handleDestroyActivity(ActivityClientRecord r, boolean finishing, int configChanges, boolean getNonConfigInstance, String reason) {
        originalHandler.handleDestroyActivity(r, finishing, configChanges, getNonConfigInstance, reason);
    }

    // Android 15 (configChanges removed)
    @Override
    public void handleDestroyActivity(ActivityClientRecord r, boolean finishing, boolean getNonConfigInstance, String reason) {
        originalHandler.handleDestroyActivity(r, finishing, getNonConfigInstance, reason);
    }

    @Override
    public void handlePauseActivity(ActivityClientRecord r, boolean finished, boolean userLeaving, int configChanges, PendingTransactionActions pendingActions, String reason) {
        originalHandler.handlePauseActivity(r, finished, userLeaving, configChanges, pendingActions, reason);
    }

    // Android 14
    @Override
    public void handlePauseActivity(ActivityClientRecord r, boolean finished, boolean userLeaving, int configChanges, boolean autoEnteringPip, PendingTransactionActions pendingActions, String reason) {
        originalHandler.handlePauseActivity(r, finished, userLeaving, configChanges, autoEnteringPip, pendingActions, reason);
    }

    // Android 15 (configChanges removed)
    @Override
    public void handlePauseActivity(ActivityClientRecord r, boolean finished, boolean userLeaving, boolean autoEnteringPip, PendingTransactionActions pendingActions, String reason) {
        originalHandler.handlePauseActivity(r, finished, userLeaving, autoEnteringPip, pendingActions, reason);
    }

    @Override
    public void handleResumeActivity(IBinder token, boolean finalStateRequest, boolean isForward, String reason) {
        originalHandler.handleResumeActivity(token, finalStateRequest, isForward, reason);
    }

    @Override
    public void handleResumeActivity(ActivityClientRecord record, boolean finalStateRequest, boolean isForward, String reason) {
        originalHandler.handleResumeActivity(record, finalStateRequest, isForward, reason);
    }

    // Android 14
    @Override
    public void handleResumeActivity(ActivityClientRecord record, boolean finalStateRequest, boolean isForward, boolean shouldSendCompatFakeFocus, String reason) {
        originalHandler.handleResumeActivity(record, finalStateRequest, isForward, shouldSendCompatFakeFocus, reason);
    }

    @Override
    public void handleStopActivity(IBinder token, boolean show, int configChanges, PendingTransactionActions pendingActions, boolean finalStateRequest, String reason) {
        originalHandler.handleStopActivity(token, show, configChanges, pendingActions, finalStateRequest, reason);
    }

    @Override
    public void handleStopActivity(IBinder token, int configChanges, PendingTransactionActions pendingActions, boolean finalStateRequest, String reason) {
        originalHandler.handleStopActivity(token, configChanges, pendingActions, finalStateRequest, reason);
    }

    @Override
    public void handleStopActivity(ActivityClientRecord r, int configChanges, PendingTransactionActions pendingActions, boolean finalStateRequest, String reason) {
        originalHandler.handleStopActivity(r, configChanges, pendingActions, finalStateRequest, reason);
    }

    // Android 15 (configChanges removed)
    @Override
    public void handleStopActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, boolean finalStateRequest, String reason) {
        originalHandler.handleStopActivity(r, pendingActions, finalStateRequest, reason);
    }

    @Override
    public void reportStop(PendingTransactionActions pendingActions) {
        originalHandler.reportStop(pendingActions);
    }

    @Override
    public void performRestartActivity(IBinder token, boolean start) {
        originalHandler.performRestartActivity(token, start);
    }

    @Override
    public void performRestartActivity(ActivityClientRecord r, boolean start) {
        originalHandler.performRestartActivity(r, start);
    }

    @Override
    public void handleActivityConfigurationChanged(IBinder activityToken, Configuration overrideConfig, int displayId) {
        originalHandler.handleActivityConfigurationChanged(activityToken, overrideConfig, displayId);
    }

    @Override
    public void handleActivityConfigurationChanged(ActivityClientRecord r, Configuration overrideConfig, int displayId) {
        originalHandler.handleActivityConfigurationChanged(r, overrideConfig, displayId);
    }

    // Android 16: handleActivityConfigurationChanged(ACR, Configuration, int, ActivityWindowInfo)
    @Override
    public void handleActivityConfigurationChanged(ActivityClientRecord r, Configuration overrideConfig, int displayId, android.window.ActivityWindowInfo activityWindowInfo) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleActivityConfigurationChanged",
                    ActivityClientRecord.class, Configuration.class, int.class, Class.forName("android.window.ActivityWindowInfo"));
            m.invoke(originalHandler, r, overrideConfig, displayId, activityWindowInfo);
        } catch (NoSuchMethodException e) {
            // Fallback: call 3-arg version without ActivityWindowInfo
            originalHandler.handleActivityConfigurationChanged(r, overrideConfig, displayId);
        } catch (Throwable e) {
            Log.w(TAG, "handleActivityConfigurationChanged 4-arg failed", e);
            originalHandler.handleActivityConfigurationChanged(r, overrideConfig, displayId);
        }
    }

    @Override
    public void handleSendResult(IBinder token, List results, String reason) {
        originalHandler.handleSendResult(token, results, reason);
    }

    @Override
    public void handleSendResult(ActivityClientRecord r, List results, String reason) {
        originalHandler.handleSendResult(r, results, reason);
    }

    @Override
    public void handleMultiWindowModeChanged(IBinder token, boolean isInMultiWindowMode, Configuration overrideConfig) {
        originalHandler.handleMultiWindowModeChanged(token, isInMultiWindowMode, overrideConfig);
    }

    @Override
    public void handleNewIntent(IBinder token, List intents, boolean andPause) {
        originalHandler.handleNewIntent(token, intents, andPause);
    }

    @Override
    public void handlePictureInPictureModeChanged(IBinder token, boolean isInPipMode, Configuration overrideConfig) {
        originalHandler.handlePictureInPictureModeChanged(token, isInPipMode, overrideConfig);
    }

    @Override
    public void handlePictureInPictureRequested(IBinder token) {
        originalHandler.handlePictureInPictureRequested(token);
    }

    @Override
    public void handlePictureInPictureRequested(ActivityClientRecord r) {
        originalHandler.handlePictureInPictureRequested(r);
    }

    @Override
    public void handlePictureInPictureStateChanged(ActivityClientRecord r, Parcelable pipState) {
        originalHandler.handlePictureInPictureStateChanged(r, pipState);
    }

    @Override
    public boolean isHandleSplashScreenExit(IBinder token) {
        ActivityClientRecord r = getActivityClient(token);
        if (isVirtualActivityRecord(r)) {
            return false;
        }
        return originalHandler.isHandleSplashScreenExit(token);
    }

    @Override
    public void handleAttachSplashScreenView(ActivityClientRecord r, Parcelable parcelable) {
        if (isVirtualActivityRecord(r)) {
            Log.i(TAG, "Skip platform splash screen attach for virtual activity.");
            return;
        }
        try {
            originalHandler.handleAttachSplashScreenView(r, parcelable);
        } catch (Throwable e) {
            // Fallback for Android 16+ where only 3-arg version exists
            handleAttachSplashScreenView(r, (android.window.SplashScreenView$SplashScreenViewParcelable) parcelable, null);
        }
    }

    // Android 16: handleAttachSplashScreenView(ACR, SplashScreenViewParcelable, SurfaceControl)
    @Override
    public void handleAttachSplashScreenView(ActivityClientRecord r, android.window.SplashScreenView$SplashScreenViewParcelable parcelable, android.view.SurfaceControl startingWindowLeash) {
        if (isVirtualActivityRecord(r)) {
            Log.i(TAG, "Skip platform splash screen attach for virtual activity.");
            removeStartingWindowLeash(startingWindowLeash);
            return;
        }
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleAttachSplashScreenView",
                    ActivityClientRecord.class, Class.forName("android.window.SplashScreenView$SplashScreenViewParcelable"), Class.forName("android.view.SurfaceControl"));
            m.invoke(originalHandler, r, parcelable, startingWindowLeash);
        } catch (NoSuchMethodException e) {
            // Fallback: call 2-arg version
            originalHandler.handleAttachSplashScreenView(r, parcelable);
        } catch (Throwable e) {
            Log.w(TAG, "handleAttachSplashScreenView 3-arg failed", e);
            originalHandler.handleAttachSplashScreenView(r, parcelable);
        }
    }

    @Override
    public void handOverSplashScreenView(ActivityClientRecord r) {
        if (isVirtualActivityRecord(r)) {
            Log.i(TAG, "Skip platform splash screen handover for virtual activity.");
            return;
        }
        originalHandler.handOverSplashScreenView(r);
    }

    private boolean isVirtualActivityRecord(ActivityClientRecord r) {
        if (r == null) {
            return false;
        }
        try {
            Intent recordIntent = mirror.android.app.ActivityThread.ActivityClientRecord.intent.get(r);
            if (recordIntent != null) {
                StubActivityRecord stubRecord = new StubActivityRecord(recordIntent);
                if (stubRecord.intent != null) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            ActivityInfo info = mirror.android.app.ActivityThread.ActivityClientRecord.activityInfo.get(r);
            return info != null && !VirtualCore.get().getHostPkg().equals(info.packageName);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void removeStartingWindowLeash(SurfaceControl startingWindowLeash) {
        if (startingWindowLeash == null) {
            return;
        }
        try {
            java.lang.reflect.Constructor<?> constructor = Class.forName("android.view.SurfaceControl$Transaction")
                    .getDeclaredConstructor();
            constructor.setAccessible(true);
            Object transaction = constructor.newInstance();
            transaction.getClass()
                    .getMethod("remove", SurfaceControl.class)
                    .invoke(transaction, startingWindowLeash);
            transaction.getClass()
                    .getMethod("apply")
                    .invoke(transaction);
        } catch (Throwable e) {
            Log.w(TAG, "Unable to remove starting window leash", e);
        }
    }

    private void patchLaunchRecords(IBinder token, ActivityClientRecord r, ActivityInfo info, Intent intent) {
        Object loadedApk = VClientImpl.get().getLoadedApk();
        patchActivityClientRecord(r, info, intent, loadedApk);

        ActivityClientRecord launchingRecord = getLaunchingActivitySafely(token);
        if (launchingRecord != null && launchingRecord != r) {
            patchActivityClientRecord(launchingRecord, info, intent, loadedApk);
        }
    }

    private ActivityClientRecord getLaunchingActivitySafely(IBinder token) {
        if (android.os.Build.VERSION.SDK_INT < 31) {
            return null;
        }
        try {
            return getLaunchingActivity(token);
        } catch (Throwable e) {
            Log.w(TAG, "Unable to get launching ActivityClientRecord", e);
            return null;
        }
    }

    private void patchActivityClientRecord(ActivityClientRecord r, ActivityInfo info, Intent intent, Object loadedApk) {
        if (r == null || info == null || intent == null) {
            return;
        }
        if (loadedApk != null) {
            mirror.android.app.ActivityThread.ActivityClientRecord.packageInfo.set(r, loadedApk);
        }
        ClassLoader appClassLoader = VClientImpl.get().getClassLoader(info.applicationInfo);
        intent.setExtrasClassLoader(appClassLoader);
        mirror.android.app.ActivityThread.ActivityClientRecord.intent.set(r, intent);
        mirror.android.app.ActivityThread.ActivityClientRecord.activityInfo.set(r, info);
    }

    @Override
    public void handleWindowVisibility(IBinder token, boolean show) {
        originalHandler.handleWindowVisibility(token, show);
    }

    @Override
    public Activity handleLaunchActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, Intent customIntent) {

        Intent stubIntent = mirror.android.app.ActivityThread.ActivityClientRecord.intent.get(r);
        if (StubActivityRecord.isLaunchCanceled(stubIntent)) {
            return originalHandler.handleLaunchActivity(r, pendingActions, customIntent);
        }
        StubActivityRecord saveInstance = new StubActivityRecord(stubIntent);
        if (saveInstance.intent == null) {
            Log.i(TAG, "save instance intent is null, return");
            return null;
        }
        Intent intent = saveInstance.intent;
        ComponentName caller = saveInstance.caller;
        IBinder token = mirror.android.app.ActivityThread.ActivityClientRecord.token.get(r);
        ActivityInfo info = saveInstance.info;
        if (VClientImpl.get().getToken() == null) {
            InstalledAppInfo installedAppInfo = VirtualCore.get().getInstalledAppInfo(info.packageName, 0);
            if (installedAppInfo == null) {
                Log.i(TAG, "install app info is null, return");
                return null;
            }
            VActivityManager.get().processRestarted(info.packageName, info.processName, saveInstance.userId);
            // getH().sendMessageAtFrontOfQueue(Message.obtain(msg));
            Log.i(TAG, "restart process, return");
            return handleLaunchActivity(r, pendingActions, customIntent);
        }
        if (!VClientImpl.get().isBound()) {
            VClientImpl.get().bindApplicationForActivity(info.packageName, info.processName, intent);
            // getH().sendMessageAtFrontOfQueue(Message.obtain(msg));
            Log.i(TAG, "rebound application, return");
            return handleLaunchActivity(r, pendingActions, customIntent);
        }
        int taskId = IActivityManager.getTaskForActivity.call(
                ActivityManagerNative.getDefault.call(),
                token,
                false
        );

        VActivityManager.get().onActivityCreate(ComponentUtils.toComponentName(info), caller, token, info, intent, ComponentUtils.getTaskAffinity(info), taskId, info.launchMode, info.flags);
        patchLaunchRecords(token, r, info, intent);

        return originalHandler.handleLaunchActivity(r, pendingActions, customIntent);
    }

    // Android 14
    @Override
    public Activity handleLaunchActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, int deviceId, Intent customIntent) {

        Intent stubIntent = mirror.android.app.ActivityThread.ActivityClientRecord.intent.get(r);
        if (StubActivityRecord.isLaunchCanceled(stubIntent)) {
            return originalHandler.handleLaunchActivity(r, pendingActions, deviceId, customIntent);
        }
        StubActivityRecord saveInstance = new StubActivityRecord(stubIntent);
        if (saveInstance.intent == null) {
            Log.i(TAG, "save instance intent is null, return");
            return null;
        }
        Intent intent = saveInstance.intent;
        ComponentName caller = saveInstance.caller;
        IBinder token = mirror.android.app.ActivityThread.ActivityClientRecord.token.get(r);
        ActivityInfo info = saveInstance.info;
        if (VClientImpl.get().getToken() == null) {
            InstalledAppInfo installedAppInfo = VirtualCore.get().getInstalledAppInfo(info.packageName, 0);
            if (installedAppInfo == null) {
                Log.i(TAG, "install app info is null, return");
                return null;
            }
            VActivityManager.get().processRestarted(info.packageName, info.processName, saveInstance.userId);
            Log.i(TAG, "restart process, return");
            return handleLaunchActivity(r, pendingActions, deviceId, customIntent);
        }
        if (!VClientImpl.get().isBound()) {
            VClientImpl.get().bindApplicationForActivity(info.packageName, info.processName, intent);
            Log.i(TAG, "rebound application, return");
            return handleLaunchActivity(r, pendingActions, deviceId, customIntent);
        }
        int taskId = IActivityManager.getTaskForActivity.call(
                ActivityManagerNative.getDefault.call(),
                token,
                false
        );

        VActivityManager.get().onActivityCreate(ComponentUtils.toComponentName(info), caller, token, info, intent, ComponentUtils.getTaskAffinity(info), taskId, info.launchMode, info.flags);
        patchLaunchRecords(token, r, info, intent);

        return originalHandler.handleLaunchActivity(r, pendingActions, deviceId, customIntent);
    }

    @Override
    public void handleStartActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, ActivityOptions options) {
        originalHandler.handleStartActivity(r, pendingActions, options);
    }

    // Android 14
    @Override
    public void handleStartActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, int deviceId, ActivityOptions options) {
        originalHandler.handleStartActivity(r, pendingActions, deviceId, options);
    }

    // Android 15. Object-typed because compileSdk may not expose SceneTransitionInfo.
    // No @Override — this is NOT an override of any framework method at the JVM level.
    // The real framework ClientTransactionHandler has SceneTransitionInfo, not Object.
    public void handleStartActivity(ActivityClientRecord r, PendingTransactionActions pendingActions, Object sceneTransitionInfo) {
        if (sceneTransitionInfo == null) {
            originalHandler.handleStartActivity(r, pendingActions);
            return;
        }
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleStartActivity", ActivityClientRecord.class, PendingTransactionActions.class, sceneTransitionInfo.getClass());
            m.invoke(originalHandler, r, pendingActions, sceneTransitionInfo);
        } catch (NoSuchMethodException e) {
            originalHandler.handleStartActivity(r, pendingActions);
        } catch (Throwable e) {
            Log.w(TAG, "handleStartActivity SceneTransitionInfo failed", e);
            originalHandler.handleStartActivity(r, pendingActions);
        }
    }

    // Android 15-16: The framework's TransactionExecutor resolves to this exact method
    // descriptor (ActivityOptions$SceneTransitionInfo, not Object). Without this overload,
    // the JVM finds the abstract method in the real ClientTransactionHandler superclass
    // and throws AbstractMethodError.
    // No @Override — the compile-time stub does not declare this method (erasure clash).
    // Reflection-only delegation avoids compile-time dependency on SceneTransitionInfo.
    public void handleStartActivity(ActivityClientRecord r, PendingTransactionActions pendingActions,
            android.app.ActivityOptions$SceneTransitionInfo sceneTransitionInfo) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleStartActivity", ActivityClientRecord.class, PendingTransactionActions.class,
                    Class.forName("android.app.ActivityOptions$SceneTransitionInfo"));
            m.invoke(originalHandler, r, pendingActions, sceneTransitionInfo);
        } catch (Throwable e) {
            Log.w(TAG, "handleStartActivity with SceneTransitionInfo failed", e);
        }
    }

    @Override
    public void handleStartActivity(ActivityClientRecord r, PendingTransactionActions pendingActions) {
        originalHandler.handleStartActivity(r, pendingActions);
    }

    @Override
    public void handleStartActivity(IBinder binder, PendingTransactionActions pendingActions) {
        originalHandler.handleStartActivity(binder, pendingActions);
    }

    @Override
    public LoadedApk getPackageInfoNoCheck(ApplicationInfo ai, CompatibilityInfo compatInfo) {
        return originalHandler.getPackageInfoNoCheck(ai, compatInfo);
    }

    // Android 14
    @Override
    public LoadedApk getPackageInfoNoCheck(ApplicationInfo ai) {
        return originalHandler.getPackageInfoNoCheck(ai);
    }

    @Override
    public void handleConfigurationChanged(Configuration config) {
        originalHandler.handleConfigurationChanged(config);
    }

    // Android 16: handleConfigurationChanged(Configuration, int deviceId)
    @Override
    public void handleConfigurationChanged(Configuration config, int deviceId) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleConfigurationChanged", Configuration.class, int.class);
            m.invoke(originalHandler, config, deviceId);
        } catch (NoSuchMethodException e) {
            // Fallback: call single-arg version
            originalHandler.handleConfigurationChanged(config);
        } catch (Throwable e) {
            Log.w(TAG, "handleConfigurationChanged(config, deviceId) failed", e);
            originalHandler.handleConfigurationChanged(config);
        }
    }

    @Override
    public void handleFixedRotationAdjustments(IBinder token, DisplayAdjustments.FixedRotationAdjustments fixedRotationAdjustments) {
        originalHandler.handleFixedRotationAdjustments(token, fixedRotationAdjustments);
    }

    @Override
    public void addLaunchingActivity(IBinder token, ActivityClientRecord activity) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod("addLaunchingActivity", IBinder.class, ActivityClientRecord.class);
            m.invoke(originalHandler, token, activity);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public ActivityClientRecord getLaunchingActivity(IBinder token) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod("getLaunchingActivity", IBinder.class);
            return (ActivityClientRecord) m.invoke(originalHandler, token);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public void removeLaunchingActivity(IBinder token) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod("removeLaunchingActivity", IBinder.class);
            m.invoke(originalHandler, token);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public ActivityClientRecord getActivityClient(IBinder token) {
        if (token == null) {
            return null;
        }
        return originalHandler.getActivityClient(token);
    }

    @Override
    public ActivityClientRecord prepareRelaunchActivity(IBinder token, List pendingResults, List pendingNewIntents, int configChanges, MergedConfiguration config, boolean preserveWindow) {
        return originalHandler.prepareRelaunchActivity(token, pendingResults, pendingNewIntents, configChanges, config, preserveWindow);
    }

    @Override
    public void handleRelaunchActivity(ActivityClientRecord r, PendingTransactionActions pendingActions) {
        originalHandler.handleRelaunchActivity(r, pendingActions);
    }

    @Override
    public void reportRelaunch(IBinder token, PendingTransactionActions pendingActions) {
        originalHandler.reportRelaunch(token, pendingActions);
    }

    // Android 15
    @Override
    public void reportRelaunch(ActivityClientRecord r) {
        originalHandler.reportRelaunch(r);
    }

    @Override
    public Map getActivitiesToBeDestroyed() {
        return originalHandler.getActivitiesToBeDestroyed();
    }

    @Override
    public Activity getActivity(IBinder token) {
        return originalHandler.getActivity(token);
    }

    @Override
    public void updatePendingActivityConfiguration(IBinder arg1, Configuration arg2) {
        originalHandler.updatePendingActivityConfiguration(arg1, arg2);
    }

    @Override
    public void handleTopResumedActivityChanged(IBinder arg1, boolean arg2, String arg3) {
        originalHandler.handleTopResumedActivityChanged(arg1, arg2, arg3);
    }

    @Override
    public void handleTopResumedActivityChanged(ActivityClientRecord record, boolean arg2, String arg3) {
        originalHandler.handleTopResumedActivityChanged(record, arg2, arg3);
    }

    @Override
    public void countLaunchingActivities(int num) {
        originalHandler.countLaunchingActivities(num);
    }

    @Override
    public void handleNewIntent(IBinder token, List intents) {
        originalHandler.handleNewIntent(token, intents);
    }

    @Override
    public void handleNewIntent(ActivityClientRecord r, List<ReferrerIntent> intents) {
        originalHandler.handleNewIntent(r, intents);
    }

    // Android 16: reportRefresh(ActivityClientRecord)
    @Override
    public void reportRefresh(ActivityClientRecord r) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "reportRefresh", ActivityClientRecord.class);
            m.invoke(originalHandler, r);
        } catch (Throwable e) {
            Log.w(TAG, "reportRefresh not available on API " + android.os.Build.VERSION.SDK_INT);
        }
    }

    // Android 16: handleWindowContextInfoChanged(IBinder, WindowContextInfo)
    @Override
    public void handleWindowContextInfoChanged(IBinder clientToken, android.window.WindowContextInfo info) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleWindowContextInfoChanged", IBinder.class, Class.forName("android.window.WindowContextInfo"));
            m.invoke(originalHandler, clientToken, info);
        } catch (Throwable e) {
            Log.w(TAG, "handleWindowContextInfoChanged failed", e);
        }
    }

    // Android 16: handleWindowContextWindowRemoval(IBinder)
    @Override
    public void handleWindowContextWindowRemoval(IBinder clientToken) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "handleWindowContextWindowRemoval", IBinder.class);
            m.invoke(originalHandler, clientToken);
        } catch (Throwable e) {
            Log.w(TAG, "handleWindowContextWindowRemoval failed", e);
        }
    }

    // Android 16: prepareRelaunchActivity with ActivityWindowInfo
    @Override
    public ActivityClientRecord prepareRelaunchActivity(IBinder token, List pendingResults,
            List pendingNewIntents, int configChanges, MergedConfiguration config,
            boolean preserveWindow, android.window.ActivityWindowInfo activityWindowInfo) {
        try {
            java.lang.reflect.Method m = originalHandler.getClass().getMethod(
                    "prepareRelaunchActivity", IBinder.class, List.class, List.class, int.class,
                    MergedConfiguration.class, boolean.class, Class.forName("android.window.ActivityWindowInfo"));
            return (ActivityClientRecord) m.invoke(originalHandler, token, pendingResults,
                    pendingNewIntents, configChanges, config, preserveWindow, activityWindowInfo);
        } catch (Throwable e) {
            Log.w(TAG, "prepareRelaunchActivity 7-arg failed", e);
        }
        // Fallback to 6-arg version
        return originalHandler.prepareRelaunchActivity(token, pendingResults, pendingNewIntents,
                configChanges, config, preserveWindow);
    }

}
