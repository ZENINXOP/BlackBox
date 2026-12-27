// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.locale;

import android.content.Context;
import android.text.TextUtils;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.StaticMethodProxy;

import java.lang.reflect.Method;

import mirror.android.app.ILocaleManager;

/** Routes a guest's own locale lookup through the real host package identity. */
public class LocaleManagerStub extends BinderInvocationProxy {

    public LocaleManagerStub() {
        super(ILocaleManager.Stub.TYPE, Context.LOCALE_SERVICE);
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        addMethodProxy(new OwnPackageLookup("getApplicationLocales"));
        addMethodProxy(new OwnPackageLookup("getOverrideLocaleConfig"));
    }

    private static class OwnPackageLookup extends StaticMethodProxy {
        OwnPackageLookup(String name) {
            super(name);
        }

        @Override
        public Object call(Object who, Method method, Object... args) throws Throwable {
            if (args != null && args.length > 0 && args[0] instanceof String
                    && TextUtils.equals(getAppPkg(), (String) args[0])) {
                args[0] = getHostPkg();
            }
            return method.invoke(who, args);
        }
    }
}
