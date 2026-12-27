// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.libcore;

import com.lody.virtual.client.NativeEngine;
import com.lody.virtual.client.hook.base.MethodInvocationStub;
import com.lody.virtual.client.hook.base.Inject;
import com.lody.virtual.client.hook.base.MethodInvocationProxy;
import com.lody.virtual.client.hook.base.ReplaceUidMethodProxy;
import com.lody.virtual.client.hook.utils.MethodParameterUtils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import mirror.libcore.io.ForwardingOs;
import mirror.libcore.io.Libcore;

/**
 * @author Lody
 *
 * IO path redirection uses a generic wrapper around the raw Os object that
 * intercepts ALL String arguments starting with "/" on every method call,
 * inspired by ClonePlus's OsStub approach. This catches every libcore.io.Os
 * method that takes a file path, without needing per-method proxies.
 */
@Inject(MethodProxies.class)
public class LibCoreStub extends MethodInvocationProxy<MethodInvocationStub<Object>> {

    public LibCoreStub() {
        super(new MethodInvocationStub<Object>(createWrappedOs()));
    }

    private static Object getRawOs() {
        Object os = Libcore.os.get();
        if (ForwardingOs.os != null) {
            Object posix = ForwardingOs.os.get(os);
            if (posix != null) {
                os = posix;
            }
        }
        return os;
    }

    private static Object createWrappedOs() {
        Object rawOs = getRawOs();
        Object finalOs = rawOs;
        return Proxy.newProxyInstance(rawOs.getClass().getClassLoader(),
                MethodParameterUtils.getAllInterface(rawOs.getClass()),
                (proxy, method, args) -> {
                    if (args != null) {
                        for (int i = 0; i < args.length; i++) {
                            if (args[i] instanceof String) {
                                String path = (String) args[i];
                                if (path.startsWith("/")) {
                                    String redirected = NativeEngine.forwardRedirectPath(path);
                                    args[i] = redirected;
                                    // Ensure parent directory exists for any path redirected to our private sandbox
                                    if (redirected.contains("/virtual/")) {
                                        try {
                                            java.io.File file = new java.io.File(redirected);
                                            java.io.File parent = file.getParentFile();
                                            if (parent != null && !parent.exists()) {
                                                parent.mkdirs();
                                            }
                                        } catch (Throwable ignored) {
                                        }
                                    }
                                }
                            }
                        }
                    }
                    try {
                        return method.invoke(finalOs, args);
                    } catch (InvocationTargetException e) {
                        throw e.getTargetException();
                    }
                });
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        addMethodProxy(new ReplaceUidMethodProxy("chown", 1));
        addMethodProxy(new ReplaceUidMethodProxy("fchown", 1));
        addMethodProxy(new ReplaceUidMethodProxy("getpwuid", 0));
        addMethodProxy(new ReplaceUidMethodProxy("lchown", 1));
        addMethodProxy(new ReplaceUidMethodProxy("setuid", 0));
    }

    @Override
    public void inject() throws Throwable {
        Libcore.os.set(getInvocationStub().getProxyInterface());
    }

    @Override
    public boolean isEnvBad() {
        return getRawOs() != getInvocationStub().getProxyInterface();
    }
}
