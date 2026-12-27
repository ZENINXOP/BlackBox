// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.am;

import android.os.Build;
import android.os.IBinder;
import android.os.IInterface;

import com.lody.virtual.client.hook.base.BinderInvocationStub;
import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.Inject;
import com.lody.virtual.client.hook.base.ReplaceCallingPkgMethodProxy;
import com.lody.virtual.client.hook.base.ResultStaticMethodProxy;
import com.lody.virtual.client.hook.base.StaticMethodProxy;
import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.helper.compat.BuildCompat;
import com.lody.virtual.helper.utils.VLog;

import java.lang.reflect.Method;
import java.lang.reflect.Field;

import mirror.android.app.ActivityTaskManager;
import mirror.android.app.IActivityTaskManager;
import mirror.android.os.ServiceManager;
import mirror.android.util.Singleton;

@Inject(MethodProxies.class)
public class ActivityTaskManagerStub extends BinderInvocationProxy {

    private static BinderInvocationStub createStub() {
        Class<?> stubClass = IActivityTaskManager.Stub.TYPE;
        IBinder binder = ServiceManager.getService.call("activity_task");
        if (stubClass == null) {
            try {
                Object singleton = null;
                if (ActivityTaskManager.IActivityTaskManagerSingleton != null) {
                    singleton = ActivityTaskManager.IActivityTaskManagerSingleton.get();
                } else {
                    Class<?> activityTaskManagerClass = Class.forName("android.app.ActivityTaskManager");
                    Field field = activityTaskManagerClass.getDeclaredField("IActivityTaskManagerSingleton");
                    field.setAccessible(true);
                    singleton = field.get(null);
                }
                if (singleton != null) {
                    Method getMethod = singleton.getClass().getSuperclass().getDeclaredMethod("get");
                    getMethod.setAccessible(true);
                    Object service = getMethod.invoke(singleton);
                    if (service != null) {
                        Class<?> proxyClass = service.getClass();
                        for (Class<?> intf : proxyClass.getInterfaces()) {
                            if (intf.getName().equals("android.app.IActivityTaskManager")) {
                                stubClass = Class.forName("android.app.IActivityTaskManager$Stub", true, intf.getClassLoader());
                                IActivityTaskManager.Stub.TYPE = stubClass;
                                break;
                            }
                        }
                    }
                }
            } catch (Throwable e) {
                VLog.e("ActivityTaskManagerStub", "createStub dynamic resolution failed", e);
            }
        }
        return new BinderInvocationStub(stubClass, binder);
    }

    public ActivityTaskManagerStub() {
        super(createStub(), "activity_task");
    }

    @Override
    public void inject() throws Throwable {
        VLog.d("ActivityTaskManagerStub", "inject() started. Stub.TYPE=" + IActivityTaskManager.Stub.TYPE);
        Object singleton = null;
        if (ActivityTaskManager.IActivityTaskManagerSingleton != null) {
            singleton = ActivityTaskManager.IActivityTaskManagerSingleton.get();
        } else {
            try {
                Class<?> activityTaskManagerClass = Class.forName("android.app.ActivityTaskManager");
                Field field = activityTaskManagerClass.getDeclaredField("IActivityTaskManagerSingleton");
                field.setAccessible(true);
                singleton = field.get(null);
            } catch (Throwable e) {
                VLog.e("ActivityTaskManagerStub", "inject get singleton failed", e);
            }
        }
        VLog.d("ActivityTaskManagerStub", "IActivityTaskManagerSingleton=" + singleton);
        if (singleton != null) {
            Singleton.mInstance.set(singleton, getInvocationStub().getProxyInterface());
            VLog.d("ActivityTaskManagerStub", "IActivityTaskManagerSingleton injected successfully");
        }
        BinderInvocationStub hookAMBinder = new BinderInvocationStub(getInvocationStub().getBaseInterface());
        hookAMBinder.copyMethodProxies(getInvocationStub());
        IBinder serviceBinder = hookAMBinder.getServiceBinder();
        if (serviceBinder != null) {
            ServiceManager.sCache.get().put("activity_task", serviceBinder);
        }
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();

        addMethodProxy(new StaticMethodProxy("activityDestroyed") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                IBinder token = (IBinder) args[0];
                VActivityManager.get().onActivityDestroy(token);
                return super.call(who, method, args);
            }
        });
        addMethodProxy(new StaticMethodProxy("activityResumed") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                IBinder token = (IBinder) args[0];
                VActivityManager.get().onActivityResumed(token);
                return super.call(who, method, args);
            }
        });
        if (BuildCompat.isQ()) {
            addMethodProxy(new ReplaceCallingPkgMethodProxy("getAppTasks"));
        }
        if (Build.VERSION.SDK_INT >= 34) {
            addMethodProxy(new ResultStaticMethodProxy("registerScreenCaptureObserver", null));
            addMethodProxy(new ResultStaticMethodProxy("unregisterScreenCaptureObserver", null));
        }
    }
}
