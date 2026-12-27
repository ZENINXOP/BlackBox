// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.isub;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.ReplaceLastPkgMethodProxy;
import com.lody.virtual.client.hook.base.StaticMethodProxy;

import java.lang.reflect.Method;

import mirror.com.android.internal.telephony.ISub;

/**
 * @author Lody
 */
public class ISubStub extends BinderInvocationProxy {

    public ISubStub() {
        super(ISub.Stub.asInterface, "isub");
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        // Subscription info queries -> return null (prevents companion mode detection)
        addMethodProxy(new StaticMethodProxy("getAllSubInfoList") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubscriptionInfo") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubscriptionInfoForIccId") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubscriptionInfoForSimSlotIndex") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubscriptionInfoList") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getAvailableSubscriptionInfoList") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        addMethodProxy(new StaticMethodProxy("getAccessibleSubscriptionInfoList") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        // Counts -> -1 (no subscription found)
        addMethodProxy(new StaticMethodProxy("getAllSubInfoCount") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubInfoCount") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        addMethodProxy(new StaticMethodProxy("getActiveSubInfoCountMax") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        // Mutating subscription -> -1 (fail)
        addMethodProxy(new StaticMethodProxy("addSubInfoRecord") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        addMethodProxy(new StaticMethodProxy("addSubInfo") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        addMethodProxy(new StaticMethodProxy("removeSubInfo") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return -1;
            }
        });
        addMethodProxy(new ReplaceLastPkgMethodProxy("getSubscriptionProperty"));
    }
}
