// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.proxies.role;

import com.lody.virtual.client.hook.base.BinderInvocationProxy;
import com.lody.virtual.client.hook.base.ReplaceSpecPkgMethodProxy;

import mirror.android.app.role.IRoleManager;

public class RoleManagerStub extends BinderInvocationProxy {

    public RoleManagerStub() {
        super(IRoleManager.Stub.TYPE, "role");
    }

    @Override
    protected void onBindMethods() {
        super.onBindMethods();
        addMethodProxy(new ReplaceSpecPkgMethodProxy("isRoleHeld", 1));
        addMethodProxy(new ReplaceSpecPkgMethodProxy("isRoleHeldAsUser", 1));
        addMethodProxy(new ReplaceSpecPkgMethodProxy("addRoleHolderAsUser", 1));
        addMethodProxy(new ReplaceSpecPkgMethodProxy("removeRoleHolderAsUser", 1));
    }
}
