// Telegram - @ZENINXOP
package mirror.android.content.integrity;

import android.os.IBinder;
import android.os.IInterface;

import mirror.RefClass;
import mirror.MethodParams;
import mirror.RefStaticMethod;

public class AppIntegrityManager {
    public static Class<?> TYPE = RefClass.load(AppIntegrityManager.class, "android.content.integrity.AppIntegrityManager");

    public static class Stub {
        public static Class<?> TYPE = RefClass.load(Stub.class, "android.content.integrity.AppIntegrityManager$Stub");
        @MethodParams({IBinder.class})
        public static RefStaticMethod<IInterface> asInterface;
    }
}
