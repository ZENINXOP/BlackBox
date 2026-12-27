// Telegram - @ZENINXOP
package com.lody.virtual.client.stub;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.helper.utils.ComponentUtils;
import com.lody.virtual.remote.StubActivityRecord;

/**
 * @author Lody
 */

public class StubPendingActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent intent = getIntent();
        ComponentUtils.IntentSenderInfo info = ComponentUtils.unpackIntentSender(intent, true);
        if (info == null || info.intent == null) {
            StubActivityRecord r = new StubActivityRecord(intent);
            if (r.intent != null) {
                r.intent.addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT);
                VActivityManager.get().startActivity(r.intent, r.userId);
            }
            finish();
            return;
        }
        info.intent.addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT);
        VActivityManager.get().startActivity(info.intent, info.userId);
        finish();
    }
}
