// Telegram - @ZENINXOP
package mirror.android.app;

import android.content.Context;
import android.content.pm.PackageManager;

import java.io.File;

import mirror.RefClass;
import mirror.RefMethod;
import mirror.RefObject;
import mirror.MethodParams;

public class ContextImpl {
    public static Class<?> TYPE = RefClass.load(ContextImpl.class, "android.app.ContextImpl");
    @MethodParams({Context.class})
    public static RefObject<String> mBasePackageName;
    public static RefObject<Object> mPackageInfo;
    public static RefObject<PackageManager> mPackageManager;
    public static RefObject<android.content.res.Resources> mResources;

    public static RefObject<File> mCacheDir;
    public static RefObject<File> mFilesDir;
    public static RefObject<File> mNoBackupFilesDir;
    public static RefObject<File> mCodeCacheDir;
    public static RefObject<File> mDataDir;

    public static RefMethod<Context> getReceiverRestrictedContext;

    public static RefMethod<Object> getAttributionSource;
}
