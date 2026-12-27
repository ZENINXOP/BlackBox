// Telegram - @ZENINXOP
package com.lody.virtual.remote;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;

/**
 * @author Lody
 */

public class StubActivityRecord  {
        private static final String EXTRA_LAUNCH_CANCELED = "_VA_|_launch_canceled_";

        public Intent intent;
        public ActivityInfo info;
        public ComponentName caller;
        public int userId;

        public StubActivityRecord(Intent intent, ActivityInfo info, ComponentName caller, int userId) {
            this.intent = intent;
            this.info = info;
            this.caller = caller;
            this.userId = userId;
        }

        public StubActivityRecord(Intent stub) {
            Intent selector = stub.getSelector();
            Intent source = selector != null ? selector : stub;
            this.intent = source.getParcelableExtra("_VA_|_intent_");
            this.info = source.getParcelableExtra("_VA_|_info_");
            this.caller = source.getParcelableExtra("_VA_|_caller_");
            this.userId = source.getIntExtra("_VA_|_user_id_", 0);
        }

    public void saveToIntent(Intent stub) {
        stub.putExtra("_VA_|_intent_", intent);
        stub.putExtra("_VA_|_info_", info);
        stub.putExtra("_VA_|_caller_", caller);
        stub.putExtra("_VA_|_user_id_", userId);
    }

    public static void cancelLaunch(Intent stub) {
        stub.putExtra(EXTRA_LAUNCH_CANCELED, true);
    }

    public static boolean isLaunchCanceled(Intent stub) {
        return stub.getBooleanExtra(EXTRA_LAUNCH_CANCELED, false);
    }
}
