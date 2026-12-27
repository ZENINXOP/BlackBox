// Telegram - @ZENINXOP
package com.lody.virtual.server.am;

import android.os.IBinder;
import android.os.RemoteException;

import com.lody.virtual.remote.PendingIntentData;

import java.util.HashMap;
import java.util.Map;


/**
 * @author Lody
 */
public final class PendingIntents {

    private final Map<IBinder, PendingIntentData> mLruHistory = new HashMap<>();

    final PendingIntentData getPendingIntent(IBinder binder) {
        synchronized (mLruHistory) {
            return mLruHistory.get(binder);
        }
    }

    final void addPendingIntent(final PendingIntentData data) {
        if (data == null || data.token == null) {
            return;
        }
        final IBinder binder = data.token;
        synchronized (mLruHistory) {
            try {
                binder.linkToDeath(new IBinder.DeathRecipient() {
                    @Override
                    public void binderDied() {
                        binder.unlinkToDeath(this, 0);
                        mLruHistory.remove(binder);
                    }
                }, 0);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
            PendingIntentData pendingIntentData = mLruHistory.get(binder);
            if (pendingIntentData == null) {
                mLruHistory.put(binder, data);
            } else {
                pendingIntentData.creator = data.creator;
                pendingIntentData.type = data.type;
                pendingIntentData.userId = data.userId;
                pendingIntentData.intent = data.intent;
                pendingIntentData.flags = data.flags;
                pendingIntentData.pendingIntent = data.pendingIntent;
            }
        }
    }

    final void removePendingIntent(IBinder binder) {
        synchronized (mLruHistory) {
            mLruHistory.remove(binder);
        }
    }
}