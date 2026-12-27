// Telegram - @ZENINXOP
package mirror.android.app;

import mirror.RefClass;
import mirror.RefStaticObject;

public class ActivityTaskManager {
    public static Class<?> TYPE = RefClass.load(ActivityTaskManager.class, "android.app.ActivityTaskManager");
    public static RefStaticObject<Object> IActivityTaskManagerSingleton;
}
