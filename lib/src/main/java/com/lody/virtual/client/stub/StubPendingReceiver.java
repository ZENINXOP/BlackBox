// Telegram - @ZENINXOP
package com.lody.virtual.client.stub;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.helper.utils.ComponentUtils;
import com.lody.virtual.os.VUserHandle;
import com.lody.virtual.remote.PendingIntentData;

/**
 * @author Lody
 */

public class StubPendingReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        ComponentUtils.IntentSenderInfo info = ComponentUtils.unpackIntentSender(intent, false);
        if (info == null || info.userId == -1) {
            return;
        }
        Intent intent3 = info.intent;
        try {
            PendingIntentData intentSenderData = (PendingIntentData) intent.getParcelableExtra("_VA_|_IntentSenderData_");
            if (intentSenderData != null) {
                PendingIntentData serverData = VActivityManager.get().getPendingIntent(intentSenderData.token);
                if (serverData != null && serverData.intent != null) {
                    intent3 = serverData.intent;
                }
            }
        } catch (Throwable th) {
            // ignore
        }
        Intent newIntent = ComponentUtils.redirectBroadcastIntent(intent3, info.userId);
        if (newIntent != null) {
            context.sendBroadcast(newIntent);
        }
    }
}
