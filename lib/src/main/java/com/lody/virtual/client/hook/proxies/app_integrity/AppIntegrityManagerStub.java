// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.app_integrity;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.ResultStaticMethodProxy;
import com.lody.virtual.client.hook.base.StaticMethodProxy;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;

import mirror.android.content.integrity.AppIntegrityManager;

/**
 * Proxy for IAppIntegrityManager binder (Play Protect / Integrity).
 * Stubs responses so apps querying it won't crash.
 */
public class AppIntegrityManagerStub extends BinderInvocationProxy {

    public AppIntegrityManagerStub() {
        super(AppIntegrityManager.Stub.asInterface, "app_integrity");
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        // Update rule set -> ignore
        addMethodProxy(new StaticMethodProxy("updateRuleSet") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return null;
            }
        });
        // Current rule set version -> empty
        addMethodProxy(new ResultStaticMethodProxy("getCurrentRuleSetVersion", ""));
        // Current rule set provider -> empty
        addMethodProxy(new ResultStaticMethodProxy("getCurrentRuleSetProvider", ""));
        // Current rules -> empty list
        addMethodProxy(new StaticMethodProxy("getCurrentRules") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return new ArrayList<>();
            }
        });
        // Whitelisted rule providers -> empty list
        addMethodProxy(new StaticMethodProxy("getWhitelistedRuleProviders") {
            @Override
            public Object call(Object who, Method method, Object... args) throws Throwable {
                return Collections.emptyList();
            }
        });
    }
}
