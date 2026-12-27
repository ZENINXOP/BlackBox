// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.providers;

import com.lody.virtual.client.VClientImpl;
import com.lody.virtual.client.fixer.ContextFixer;

/**
 * @author Lody
 */

public class InternalProviderHook extends ProviderHook {

    public InternalProviderHook(Object base) {
        super(base);
    }

    @Override
    protected void tryFixAttributionSource(Object[] args) {
        if (args == null || args.length == 0 || args[0] == null
                || !"android.content.AttributionSource".equals(args[0].getClass().getName())) {
            return;
        }
        VClientImpl client = VClientImpl.get();
        ContextFixer.fixAttributionSource(args[0], client.getCurrentPackage(), client.getBaseVUid());
    }
}
