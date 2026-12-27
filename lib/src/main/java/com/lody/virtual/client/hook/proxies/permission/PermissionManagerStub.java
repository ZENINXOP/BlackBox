// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.permission;

import android.content.pm.PackageManager;
import android.os.Build;

import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.MethodProxy;
import com.lody.virtual.client.env.SpecialComponentList;

import java.lang.reflect.Method;

import mirror.android.permission.IPermissionManager;

public class PermissionManagerStub extends BinderInvocationProxy {

    public PermissionManagerStub() {
        super(IPermissionManager.Stub.TYPE, "permission");
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        addMethodProxy(new CheckPermission());
        addMethodProxy(new CheckUidPermission());
    }

    private static class CheckPermission extends MethodProxy {
        @Override
        public String getMethodName() {
            return "checkPermission";
        }

        @Override
        public Object call(Object who, Method method, Object... args) throws Throwable {
            if (args.length >= 2 && args[0] instanceof String && args[1] instanceof String) {
                String pkgName = (String) args[0];
                String permissionName = (String) args[1];
                if (SpecialComponentList.isWhitePermission(permissionName)) {
                    return PackageManager.PERMISSION_GRANTED;
                }
                if (pkgName.startsWith("com.google")) {
                    return PackageManager.PERMISSION_GRANTED;
                }
                args[0] = VirtualCore.get().getHostPkg();
            }
            return method.invoke(who, args);
        }
    }

    private static class CheckUidPermission extends MethodProxy {
        @Override
        public String getMethodName() {
            return "checkUidPermission";
        }

        @Override
        public Object call(Object who, Method method, Object... args) throws Throwable {
            if (args.length >= 2) {
                String permissionName = null;
                int uidIndex = -1;
                if (args[0] instanceof Integer && args[1] instanceof String) {
                    uidIndex = 0;
                    permissionName = (String) args[1];
                } else if (args[0] instanceof String && args[1] instanceof Integer) {
                    uidIndex = 1;
                    permissionName = (String) args[0];
                }

                if (permissionName != null) {
                    if (SpecialComponentList.isWhitePermission(permissionName)) {
                        return PackageManager.PERMISSION_GRANTED;
                    }
                    if (permissionName.startsWith("com.google")) {
                        return PackageManager.PERMISSION_GRANTED;
                    }
                }

                if (uidIndex != -1) {
                    args[uidIndex] = getRealUid();
                }
            }
            return method.invoke(who, args);
        }
    }
}
