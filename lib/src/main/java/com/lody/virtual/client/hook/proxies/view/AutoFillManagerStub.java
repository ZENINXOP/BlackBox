// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.view;

import android.os.Bundle;
import android.util.Log;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.ReplaceLastPkgMethodProxy;
import com.lody.virtual.client.hook.base.StaticMethodProxy;

import java.lang.reflect.Method;

import mirror.android.view.IAutoFillManager;

/**
 * Hooks the AutoFill manager service for virtual apps.
 *
 * In a virtual environment, autofill session creation will always fail because the
 * system_server performs a UID check: the host process UID doesn't match the virtual
 * app's ComponentName. On Android 9+ this causes the IResultReceiver to never be
 * signalled, leading to a 5-second SyncResultReceiver timeout on the main thread (ANR).
 *
 * The fix: intercept startSession/updateOrRestartSession, do not call through to the
 * real service, and instead signal the IResultReceiver with a NO_SESSION result so the
 * client-side AutofillManager immediately sees "no session" without blocking.
 */
public class AutoFillManagerStub extends BinderInvocationProxy {

    private static final String TAG = "AutoFillManagerStub";

    private static final String AUTO_FILL_NAME = "autofill";

    public AutoFillManagerStub() {
        super(IAutoFillManager.Stub.asInterface, AUTO_FILL_NAME);
    }

    @Override
    public void inject() throws Throwable {
        super.inject();
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        addMethodProxy(new SafeAutofillSessionProxy("startSession"));
        addMethodProxy(new SafeAutofillSessionProxy("updateOrRestartSession"));
        addMethodProxy(new ReplaceLastPkgMethodProxy("isServiceEnabled"));
    }

    /**
     * Proxy for startSession / updateOrRestartSession that prevents the binder call
     * from reaching system_server and instead signals the IResultReceiver directly
     * with a NO_SESSION result.
     */
    static class SafeAutofillSessionProxy extends StaticMethodProxy {

        /** AutofillManager.NO_SESSION = Integer.MIN_VALUE */
        private static final int NO_SESSION = Integer.MIN_VALUE;

        SafeAutofillSessionProxy(String name) {
            super(name);
        }

        @Override
        public Object call(Object who, Method method, Object... args) throws Throwable {
            // Do not call through to the real service. system_server rejects the call
            // due to UID mismatch and may never signal the waiting client receiver.

            if (args != null) {
                for (int i = args.length - 1; i >= 0; i--) {
                    Object arg = args[i];
                    if (arg == null) {
                        continue;
                    }
                    try {
                        Method sendMethod = arg.getClass().getMethod("send", int.class, Bundle.class);
                        sendMethod.setAccessible(true);
                        sendMethod.invoke(arg, NO_SESSION, null);
                        Log.d(TAG, getMethodName() + ": sent NO_SESSION to receiver for virtual app");
                        break;
                    } catch (NoSuchMethodException ignored) {
                        // Not a receiver, try next arg.
                    } catch (Throwable t) {
                        Log.w(TAG, getMethodName() + ": failed to signal receiver", t);
                    }
                }
            }

            Class<?> returnType = method.getReturnType();
            if (returnType == int.class) {
                return NO_SESSION;
            }
            if (returnType == long.class) {
                return (long) NO_SESSION;
            }
            if (returnType == boolean.class) {
                return false;
            }
            return null;
        }
    }
}
