// Telegram - @ZENINXOP
package com.lody.virtual.client.stub;

import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.helper.utils.ComponentUtils;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;


/**
 * @author Lody
 */

public class StubPendingService extends Service {
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        stopSelf();
        ComponentUtils.IntentSenderInfo info = ComponentUtils.unpackIntentSender(intent, false);
        if (info == null || info.userId == -1) {
            return START_NOT_STICKY;
        }
        VActivityManager.get().startService(null, info.intent, null, info.userId);
        return START_NOT_STICKY;
    }
}
