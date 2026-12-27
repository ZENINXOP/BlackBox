// Telegram - @ZENINXOP
package com.lody.virtual.server.pm;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.RemoteCallbackList;
import android.os.RemoteException;

import com.lody.virtual.client.core.InstallStrategy;
import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.helper.collection.IntArray;
import com.lody.virtual.helper.compat.NativeLibraryHelperCompat;
import com.lody.virtual.helper.utils.ArrayUtils;
import com.lody.virtual.helper.utils.FileUtils;
import com.lody.virtual.helper.utils.VLog;
import com.lody.virtual.os.VEnvironment;
import com.lody.virtual.os.VUserHandle;
import com.lody.virtual.remote.InstallResult;
import com.lody.virtual.remote.InstalledAppInfo;
import com.lody.virtual.server.IAppManager;
import com.lody.virtual.server.accounts.VAccountManagerService;
import com.lody.virtual.server.am.BroadcastSystem;
import com.lody.virtual.server.am.UidSystem;
import com.lody.virtual.server.am.VActivityManagerService;
import com.lody.virtual.server.interfaces.IAppRequestListener;
import com.lody.virtual.server.interfaces.IPackageObserver;
import com.lody.virtual.server.pm.parser.PackageParserEx;
import com.lody.virtual.server.pm.parser.VPackage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * @author Lody
 */
public class VAppManagerService extends IAppManager.Stub {

    private static final String TAG = VAppManagerService.class.getSimpleName();
    private static final AtomicReference<VAppManagerService> sService = new AtomicReference<>();
    private final UidSystem mUidSystem = new UidSystem();
    private final PackagePersistenceLayer mPersistenceLayer = new PackagePersistenceLayer(this);
    private final Set<String> mVisibleOutsidePackages = new HashSet<>();
    private boolean mBooting;
    private RemoteCallbackList<IPackageObserver> mRemoteCallbackList = new RemoteCallbackList<>();
    private IAppRequestListener mAppRequestListener;

    public static VAppManagerService get() {
        return sService.get();
    }

    public static void systemReady() {
        VEnvironment.systemReady();
        VAppManagerService instance = new VAppManagerService();
        instance.mUidSystem.initUidList();
        sService.set(instance);
    }

    public boolean isBooting() {
        return mBooting;
    }

    @Override
    public void scanApps() {
        if (mBooting) {
            return;
        }
        synchronized (this) {
            mBooting = true;
            mPersistenceLayer.read();
            PrivilegeAppOptimizer.get().performOptimizeAllApps();
            mBooting = false;
        }
    }

    private void cleanUpResidualFiles(PackageSetting ps) {
        VLog.w(TAG, "cleanUpResidualFiles: " + ps.packageName);
        File dataAppDir = VEnvironment.getDataAppPackageDirectory(ps.packageName);
        FileUtils.deleteDir(dataAppDir);

        // We shouldn't remove user data here!!! Just remove the package.
        // for (int userId : VUserManagerService.get().getUserIds()) {
        //     FileUtils.deleteDir(VEnvironment.getDataUserPackageDirectory(userId, ps.packageName));
        // }
    }


    synchronized void loadPackage(PackageSetting setting) {
        if (!loadPackageInnerLocked(setting)) {
            cleanUpResidualFiles(setting);
        }
    }

    private boolean loadPackageInnerLocked(PackageSetting ps) {
        if (ps.dependSystem) {
            if (!VirtualCore.get().isOutsideInstalled(ps.packageName)) {
                return false;
            }
        }
        File cacheFile = VEnvironment.getPackageCacheFile(ps.packageName);
        VPackage pkg = null;
        try {
            pkg = PackageParserEx.readPackageCache(ps.packageName);
        } catch (Throwable e) {
            VLog.w(TAG, "readPackageCache failed for " + ps.packageName, e);
        }
        if (pkg == null || pkg.packageName == null) {
            // Cache is invalid/corrupt. Try to re-parse from the APK file instead of deleting.
            VLog.w(TAG, "Package cache invalid for " + ps.packageName + ", attempting re-parse from APK");
            File apkFile = ps.apkPath != null ? new File(ps.apkPath) : null;
            if (apkFile == null || !apkFile.exists()) {
                // Try the default location
                apkFile = new File(VEnvironment.getDataAppPackageDirectory(ps.packageName), "base.apk");
            }
            if (apkFile.exists()) {
                try {
                    pkg = PackageParserEx.parsePackage(apkFile);
                    if (pkg != null && pkg.packageName != null) {
                        VLog.i(TAG, "Successfully re-parsed " + ps.packageName + " from " + apkFile.getPath());
                        // Save the cache so it works next time
                        PackageParserEx.savePackageCache(pkg);
                    }
                } catch (Throwable e2) {
                    VLog.e(TAG, "Re-parse also failed for " + ps.packageName, e2);
                }
            }
            if (pkg == null || pkg.packageName == null) {
                VLog.e(TAG, "Cannot recover package " + ps.packageName + ", will clean up");
                return false;
            }
        }
        chmodPackageDictionary(cacheFile);
        PackageCacheManager.put(pkg, ps);
        BroadcastSystem.get().startApp(pkg);
        return true;
    }

    @Override
    public boolean isOutsidePackageVisible(String pkg) {
        return pkg != null && mVisibleOutsidePackages.contains(pkg);
    }

    @Override
    public void addVisibleOutsidePackage(String pkg) {
        if (pkg != null) {
            mVisibleOutsidePackages.add(pkg);
        }
    }

    @Override
    public void removeVisibleOutsidePackage(String pkg) {
        if (pkg != null) {
            mVisibleOutsidePackages.remove(pkg);
        }
    }

    @Override
    public InstallResult installPackage(String path, int flags) {
        return installPackage(path, flags, true);
    }

    public synchronized InstallResult installPackage(String path, int flags, boolean notify) {
        long installTime = System.currentTimeMillis();
        if (path == null) {
            return InstallResult.makeFailure("path = NULL");
        }
        File packageFile = new File(path);
        if (!packageFile.exists()) {
            return InstallResult.makeFailure("Package File is not exist.");
        }
        // If path is a directory (split APK), look for base.apk inside
        if (packageFile.isDirectory()) {
            File baseApk = new File(packageFile, "base.apk");
            if (!baseApk.exists()) {
                // Try to find any APK file in the directory
                File[] apks = packageFile.listFiles((dir, name) -> name.toLowerCase().endsWith(".apk"));
                if (apks != null && apks.length > 0) {
                    // Use the directory itself for PackageParser (it handles split APK dirs)
                    // packageFile stays as directory
                } else {
                    return InstallResult.makeFailure("No APK found in directory: " + path);
                }
            }
        }
        VPackage pkg = null;
        try {
            pkg = PackageParserEx.parsePackage(packageFile);
        } catch (Throwable e) {
            VLog.e(TAG, "parsePackage failed for: " + path, e);
            e.printStackTrace();
        }
        if (pkg == null || pkg.packageName == null) {
            return InstallResult.makeFailure("Unable to parse the package: " + path);
        }
        InstallResult res = new InstallResult();
        res.packageName = pkg.packageName;
        // PackageCache holds all packages, try to check if we need to update.
        VPackage existOne = PackageCacheManager.get(pkg.packageName);
        PackageSetting existSetting = existOne != null ? (PackageSetting) existOne.mExtras : null;
        if (existOne != null) {
            if ((flags & InstallStrategy.IGNORE_NEW_VERSION) != 0) {
                res.isUpdate = true;
                return res;
            }
            if (!canUpdate(existOne, pkg, flags)) {
                return InstallResult.makeFailure("Can not update the package (such as version downrange).");
            }
            res.isUpdate = true;
        }
        File appDir = VEnvironment.getDataAppPackageDirectory(pkg.packageName);
        File libDir = new File(appDir, "lib");
        File compressedLibDir = new File(appDir, "lib-compressed");
        if (res.isUpdate) {
            FileUtils.deleteDir(libDir);
            FileUtils.deleteDir(compressedLibDir);
            VEnvironment.getOdexFile(pkg.packageName).delete();
            VActivityManagerService.get().killAppByPkg(pkg.packageName, VUserHandle.USER_ALL);
        }
        if (!libDir.exists() && !libDir.mkdirs()) {
            return InstallResult.makeFailure("Unable to create lib dir.");
        }
        if (!compressedLibDir.exists() && !compressedLibDir.mkdirs()) {
            return InstallResult.makeFailure("Unable to create lib-compressed dir.");
        }
        boolean dependSystem = (flags & InstallStrategy.DEPEND_SYSTEM_IF_EXIST) != 0
                && VirtualCore.get().isOutsideInstalled(pkg.packageName);
        if (dependSystem) {
            applyHostApplicationInfoToPackage(pkg);
        }

        String[] splitCodePaths = null;
        File sourcePackageDir = packageFile.isDirectory()
                ? packageFile
                : packageFile.getParentFile();

        if (dependSystem) {
            File baseApkFile = resolveBaseApkFile(packageFile, pkg);
            if (baseApkFile == null || !baseApkFile.exists()) {
                return InstallResult.makeFailure("Unable to resolve host base APK.");
            }
            packageFile = baseApkFile;
            NativeLibraryHelperCompat.copyNativeBinaries(baseApkFile, libDir);
            NativeLibraryHelperCompat.copyNativeBinaries(baseApkFile, compressedLibDir);
            splitCodePaths = mergeSplitApkPaths(pkg.splitCodePaths, findSiblingSplitApks(sourcePackageDir));
            copyNativeBinaries(splitCodePaths, libDir);
            copyNativeBinaries(splitCodePaths, compressedLibDir);
            VLog.i(TAG, "Using host APK paths for " + pkg.packageName
                    + ", base=" + packageFile.getPath()
                    + ", splits=" + (splitCodePaths == null ? 0 : splitCodePaths.length));
        } else {
            File privatePackageFile = new File(appDir, "base.apk");
            File parentFolder = privatePackageFile.getParentFile();
            if (!parentFolder.exists() && !parentFolder.mkdirs()) {
                VLog.w(TAG, "Warning: unable to create folder : " + privatePackageFile.getPath());
            } else if (privatePackageFile.exists() && !privatePackageFile.delete()) {
                VLog.w(TAG, "Warning: unable to delete file : " + privatePackageFile.getPath());
            }
            File baseApkFile = resolveBaseApkFile(packageFile, pkg);
            if (baseApkFile == null || !baseApkFile.exists()) {
                return InstallResult.makeFailure("Unable to resolve base APK.");
            }
            try {
                FileUtils.copyFile(baseApkFile, privatePackageFile);
            } catch (IOException e) {
                privatePackageFile.delete();
                return InstallResult.makeFailure("Unable to copy the package file.");
            }
            // copy lib in base apk
            NativeLibraryHelperCompat.copyNativeBinaries(baseApkFile, libDir);
            NativeLibraryHelperCompat.copyNativeBinaries(baseApkFile, compressedLibDir);

            packageFile = privatePackageFile;

            String[] sourceSplitPaths = mergeSplitApkPaths(pkg.splitCodePaths, findSiblingSplitApks(sourcePackageDir));
            if (sourceSplitPaths != null && sourceSplitPaths.length > 0) {
                // ensure splits native binaries also exist in lib-compressed
                splitCodePaths = copySplitApks(sourceSplitPaths, appDir, libDir);
                copyNativeBinaries(splitCodePaths, compressedLibDir);
            }
        }

        if (existOne != null) {
            PackageCacheManager.remove(pkg.packageName);
        }
        if (!dependSystem) {
            chmodPackageDictionary(appDir);
        }
        PackageSetting ps;
        if (existSetting != null) {
            ps = existSetting;
        } else {
            ps = new PackageSetting();
        }
        ps.dependSystem = dependSystem;
        ps.apkPath = packageFile.getPath();
        ps.libPath = libDir.getPath();
        ps.packageName = pkg.packageName;
        ps.appId = VUserHandle.getAppId(mUidSystem.getOrCreateUid(pkg));
        if (res.isUpdate) {
            ps.lastUpdateTime = installTime;
        } else {
            ps.firstInstallTime = installTime;
            ps.lastUpdateTime = installTime;
            for (int userId : VUserManagerService.get().getUserIds()) {
                boolean installed = userId == 0;
                ps.setUserState(userId, false/*launched*/, false/*hidden*/, installed);
            }
        }
        ps.splitCodePaths = splitCodePaths;
        pkg.splitCodePaths = splitCodePaths;
        pkg.splitNames = deriveSplitNames(splitCodePaths);
        PackageParserEx.savePackageCache(pkg);
        PackageCacheManager.put(pkg, ps);
        mPersistenceLayer.save();
        BroadcastSystem.get().startApp(pkg);
        if (notify) {
            notifyAppInstalled(ps, -1);
        }
        res.isSuccess = true;
        return res;
    }

    private File resolveBaseApkFile(File packageFile, VPackage pkg) {
        if (packageFile != null && packageFile.isFile()) {
            return packageFile;
        }
        if (pkg != null && pkg.baseCodePath != null && pkg.baseCodePath.length() > 0) {
            return new File(pkg.baseCodePath);
        }
        if (packageFile != null && packageFile.isDirectory()) {
            File baseApk = new File(packageFile, "base.apk");
            if (baseApk.exists()) {
                return baseApk;
            }
        }
        return null;
    }

    private void applyHostApplicationInfoToPackage(VPackage pkg) {
        if (pkg == null || pkg.packageName == null) {
            return;
        }
        try {
            PackageInfo hostInfo = VirtualCore.get().getUnHookPackageManager()
                    .getPackageInfo(pkg.packageName,
                            PackageManager.GET_META_DATA | PackageManager.GET_SHARED_LIBRARY_FILES);
            if (hostInfo != null) {
                applyHostApplicationInfoToPackage(pkg, hostInfo.applicationInfo);
            }
        } catch (PackageManager.NameNotFoundException e) {
            VLog.w(TAG, "Host package not found for dependSystem install: " + pkg.packageName);
        } catch (Throwable e) {
            VLog.w(TAG, "Unable to apply host ApplicationInfo for "
                    + pkg.packageName + ": " + e.getMessage());
        }
    }

    private void applyHostApplicationInfoToPackage(VPackage pkg, ApplicationInfo hostAppInfo) {
        if (pkg == null || hostAppInfo == null) {
            return;
        }
        String hostSourceDir = hostAppInfo.sourceDir != null ? hostAppInfo.sourceDir : hostAppInfo.publicSourceDir;
        if (isVirtualSourcePath(pkg.packageName, hostSourceDir)) {
            VLog.i(TAG, "Ignoring virtualized host ApplicationInfo for "
                    + pkg.packageName + ", sourceDir=" + hostSourceDir);
            return;
        }
        if (hostSourceDir != null && hostSourceDir.length() > 0) {
            pkg.baseCodePath = hostSourceDir;
            File parentFile = new File(hostSourceDir).getParentFile();
            if (parentFile != null) {
                pkg.codePath = parentFile.getPath();
            }
        }
        String[] hostSplits = hostAppInfo.splitSourceDirs != null && hostAppInfo.splitSourceDirs.length > 0
                ? hostAppInfo.splitSourceDirs : hostAppInfo.splitPublicSourceDirs;
        if (hostSplits != null && hostSplits.length > 0) {
            pkg.splitCodePaths = hostSplits.clone();
            if (hostAppInfo.splitNames != null && hostAppInfo.splitNames.length == hostSplits.length) {
                pkg.splitNames = hostAppInfo.splitNames.clone();
            } else {
                pkg.splitNames = deriveSplitNames(hostSplits);
            }
        }
    }

    private boolean isVirtualSourcePath(String packageName, String sourcePath) {
        if (sourcePath == null || sourcePath.length() == 0) {
            return false;
        }
        String virtualPath = VEnvironment.getDataAppPackageDirectory(packageName).getPath();
        return sourcePath.equals(virtualPath) || sourcePath.startsWith(virtualPath + File.separator);
    }

    private String[] deriveSplitNames(String[] splitCodePaths) {
        if (splitCodePaths == null || splitCodePaths.length == 0) {
            return null;
        }
        String[] splitNames = new String[splitCodePaths.length];
        for (int i = 0; i < splitCodePaths.length; i++) {
            splitNames[i] = deriveSplitName(splitCodePaths[i], i);
        }
        return splitNames;
    }

    private String deriveSplitName(String splitPath, int index) {
        if (splitPath != null) {
            String fileName = new File(splitPath).getName();
            String lowerName = fileName.toLowerCase();
            if (lowerName.endsWith(".apk")) {
                fileName = fileName.substring(0, fileName.length() - 4);
            }
            if (fileName.startsWith("split_") && fileName.length() > "split_".length()) {
                fileName = fileName.substring("split_".length());
            }
            if (fileName.length() > 0 && !"base".equalsIgnoreCase(fileName)) {
                return fileName;
            }
        }
        return "split_" + index;
    }

    private String[] copySiblingSplitApks(File sourcePackageDir, File appDir, File libDir) {
        File[] splitApks = listSiblingSplitApks(sourcePackageDir);
        if (splitApks == null || splitApks.length == 0) {
            return null;
        }
        String[] splitPaths = new String[splitApks.length];
        for (int i = 0; i < splitApks.length; i++) {
            splitPaths[i] = splitApks[i].getPath();
        }
        return copySplitApks(splitPaths, appDir, libDir);
    }

    private String[] copySplitApks(String[] sourceSplitPaths, File appDir, File libDir) {
        if (sourceSplitPaths == null || sourceSplitPaths.length == 0) {
            return null;
        }
        List<String> copiedPaths = new ArrayList<>(sourceSplitPaths.length);
        for (String sourceSplitPath : sourceSplitPaths) {
            if (sourceSplitPath == null || sourceSplitPath.length() == 0) {
                continue;
            }
            File splitApk = new File(sourceSplitPath);
            if (!splitApk.exists() || !splitApk.isFile()) {
                continue;
            }
            File privateSplitFile = new File(appDir, splitApk.getName());
            try {
                FileUtils.copyFile(splitApk, privateSplitFile);
                NativeLibraryHelperCompat.copyNativeBinaries(privateSplitFile, libDir);
                copiedPaths.add(privateSplitFile.getPath());
                VLog.i(TAG, "Copied split APK: " + splitApk.getName());
            } catch (IOException e) {
                privateSplitFile.delete();
                VLog.w(TAG, "Unable to copy split APK " + splitApk.getPath() + ": " + e.getMessage());
            }
        }
        return copiedPaths.isEmpty() ? null : copiedPaths.toArray(new String[copiedPaths.size()]);
    }

    private String[] findSiblingSplitApks(File sourcePackageDir) {
        File[] splitApks = listSiblingSplitApks(sourcePackageDir);
        if (splitApks == null || splitApks.length == 0) {
            return null;
        }
        String[] splitPaths = new String[splitApks.length];
        for (int i = 0; i < splitApks.length; i++) {
            splitPaths[i] = splitApks[i].getPath();
        }
        return splitPaths;
    }

    private File[] listSiblingSplitApks(File sourcePackageDir) {
        if (sourcePackageDir == null || !sourcePackageDir.isDirectory()) {
            return null;
        }
        File[] splitApks = sourcePackageDir.listFiles((dir, name) -> {
            String lowerName = name.toLowerCase();
            return lowerName.endsWith(".apk") && !"base.apk".equals(lowerName);
        });
        if (splitApks != null) {
            Arrays.sort(splitApks, (left, right) -> left.getName().compareTo(right.getName()));
        }
        return splitApks;
    }

    private void copyNativeBinaries(String[] apkPaths, File libDir) {
        if (apkPaths == null) {
            return;
        }
        for (String apkPath : apkPaths) {
            if (apkPath != null) {
                NativeLibraryHelperCompat.copyNativeBinaries(new File(apkPath), libDir);
            }
        }
    }

    private String[] mergeSplitApkPaths(String[] first, String[] second) {
        List<String> merged = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        addSplitApkPaths(merged, seen, first);
        addSplitApkPaths(merged, seen, second);
        return merged.isEmpty() ? null : merged.toArray(new String[merged.size()]);
    }

    private void addSplitApkPaths(List<String> merged, HashSet<String> seen, String[] paths) {
        if (paths == null) {
            return;
        }
        for (String path : paths) {
            if (path == null || path.length() == 0) {
                continue;
            }
            String lowerName = new File(path).getName().toLowerCase();
            if (!lowerName.endsWith(".apk") || "base.apk".equals(lowerName)) {
                continue;
            }
            if (seen.add(path)) {
                merged.add(path);
            }
        }
    }


    @Override
    public synchronized boolean installPackageAsUser(int userId, String packageName) {
        if (VUserManagerService.get().exists(userId)) {
            PackageSetting ps = PackageCacheManager.getSetting(packageName);
            if (ps != null) {
                if (!ps.isInstalled(userId)) {
                    ps.setInstalled(userId, true);
                    notifyAppInstalled(ps, userId);
                    mPersistenceLayer.save();
                    return true;
                }
            }
        }
        return false;
    }

    private void chmodPackageDictionary(File packageFile) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (FileUtils.isSymlink(packageFile)) {
                    return;
                }
                FileUtils.chmod(packageFile.getParentFile().getAbsolutePath(), FileUtils.FileMode.MODE_755);
                FileUtils.chmod(packageFile.getAbsolutePath(), FileUtils.FileMode.MODE_755);
                chmodCodeFilesReadOnly(packageFile);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void chmodCodeFilesReadOnly(File file) {
        if (file == null || !file.exists()) {
            return;
        }
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) {
                return;
            }
            for (File child : children) {
                chmodCodeFilesReadOnly(child);
            }
            return;
        }
        String name = file.getName().toLowerCase();
        if (name.endsWith(".apk") || name.endsWith(".jar") || name.endsWith(".dex")) {
            try {
                FileUtils.chmod(file.getAbsolutePath(),
                        FileUtils.FileMode.MODE_IRUSR
                                | FileUtils.FileMode.MODE_IRGRP
                                | FileUtils.FileMode.MODE_IROTH);
            } catch (Exception e) {
                VLog.w(TAG, "Unable to chmod code file readonly: " + file + ", " + e.getMessage());
            }
        }
    }

    private boolean canUpdate(VPackage existOne, VPackage newOne, int flags) {
        if ((flags & InstallStrategy.COMPARE_VERSION) != 0) {
            if (existOne.mVersionCode < newOne.mVersionCode) {
                return true;
            }
        }
        if ((flags & InstallStrategy.TERMINATE_IF_EXIST) != 0) {
            return false;
        }
        if ((flags & InstallStrategy.UPDATE_IF_EXIST) != 0) {
            return true;
        }
        return false;
    }


    @Override
    public synchronized boolean uninstallPackage(String packageName) {
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        if (ps != null) {
            uninstallPackageFully(ps);
            return true;
        }
        return false;
    }

    @Override
    public boolean clearPackageAsUser(int userId, String packageName) throws RemoteException {
        if (!VUserManagerService.get().exists(userId)) {
            return false;
        }
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        if (ps != null) {
            int[] userIds = getPackageInstalledUsers(packageName);
            if (!ArrayUtils.contains(userIds, userId)) {
                return false;
            }
            if (userIds.length == 1) {
                clearPackage(packageName);
            } else {
                // Just hidden it
                VActivityManagerService.get().killAppByPkg(packageName, userId);
                ps.setInstalled(userId, false);
                mPersistenceLayer.save();
                FileUtils.deleteDir(VEnvironment.getDataUserPackageDirectory(userId, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateStorageDir(userId, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateObbDir(userId, packageName));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean clearPackage(String packageName) throws RemoteException {
        try {
            BroadcastSystem.get().stopApp(packageName);
            VActivityManagerService.get().killAppByPkg(packageName, VUserHandle.USER_ALL);

            for (int id : VUserManagerService.get().getUserIds()) {
                FileUtils.deleteDir(VEnvironment.getDataUserPackageDirectory(id, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateStorageDir(id, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateObbDir(id, packageName));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public synchronized boolean uninstallPackageAsUser(String packageName, int userId) {
        if (!VUserManagerService.get().exists(userId)) {
            return false;
        }
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        if (ps != null) {
            int[] userIds = getPackageInstalledUsers(packageName);
            if (!ArrayUtils.contains(userIds, userId)) {
                return false;
            }
            if (userIds.length == 1) {
                uninstallPackageFully(ps);
            } else {
                // Just hidden it
                VActivityManagerService.get().killAppByPkg(packageName, userId);
                ps.setInstalled(userId, false);
                notifyAppUninstalled(ps, userId);
                mPersistenceLayer.save();
                FileUtils.deleteDir(VEnvironment.getDataUserPackageDirectory(userId, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateStorageDir(userId, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateObbDir(userId, packageName));
            }
            return true;
        }
        return false;
    }

    private void uninstallPackageFully(PackageSetting ps) {
        String packageName = ps.packageName;
        try {
            BroadcastSystem.get().stopApp(packageName);
            VActivityManagerService.get().killAppByPkg(packageName, VUserHandle.USER_ALL);
            VEnvironment.getPackageResourcePath(packageName).delete();
            FileUtils.deleteDir(VEnvironment.getDataAppPackageDirectory(packageName));
            VEnvironment.getOdexFile(packageName).delete();
            for (int id : VUserManagerService.get().getUserIds()) {
                FileUtils.deleteDir(VEnvironment.getDataUserPackageDirectory(id, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateStorageDir(id, packageName));
                FileUtils.deleteDir(VEnvironment.getVirtualPrivateObbDir(id, packageName));
            }
            PackageCacheManager.remove(packageName);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            notifyAppUninstalled(ps, -1);
        }
    }

    @Override
    public int[] getPackageInstalledUsers(String packageName) {
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        if (ps != null) {
            IntArray installedUsers = new IntArray(5);
            int[] userIds = VUserManagerService.get().getUserIds();
            for (int userId : userIds) {
                if (ps.readUserState(userId).installed) {
                    installedUsers.add(userId);
                }
            }
            return installedUsers.getAll();
        }
        return new int[0];
    }

    @Override
    public List<InstalledAppInfo> getInstalledApps(int flags) {
        List<InstalledAppInfo> infoList = new ArrayList<>(getInstalledAppCount());
        for (VPackage p : PackageCacheManager.PACKAGE_CACHE.values()) {
            PackageSetting setting = (PackageSetting) p.mExtras;
            infoList.add(setting.getAppInfo());
        }
        return infoList;
    }

    @Override
    public List<InstalledAppInfo> getInstalledAppsAsUser(int userId, int flags) {
        List<InstalledAppInfo> infoList = new ArrayList<>(getInstalledAppCount());
        for (VPackage p : PackageCacheManager.PACKAGE_CACHE.values()) {
            PackageSetting setting = (PackageSetting) p.mExtras;
            boolean visible = setting.isInstalled(userId);
            if ((flags & VirtualCore.GET_HIDDEN_APP) == 0 && setting.isHidden(userId)) {
                visible = false;
            }
            if (visible) {
                infoList.add(setting.getAppInfo());
            }
        }
        return infoList;
    }

    @Override
    public int getInstalledAppCount() {
        return PackageCacheManager.PACKAGE_CACHE.size();
    }

    @Override
    public boolean isAppInstalled(String packageName) {
        return packageName != null && PackageCacheManager.PACKAGE_CACHE.containsKey(packageName);
    }

    @Override
    public boolean isAppInstalledAsUser(int userId, String packageName) {
        if (packageName == null || !VUserManagerService.get().exists(userId)) {
            return false;
        }
        PackageSetting setting = PackageCacheManager.getSetting(packageName);
        if (setting == null) {
            return false;
        }
        return setting.isInstalled(userId);
    }

    private void notifyAppInstalled(PackageSetting setting, int userId) {
        final String pkg = setting.packageName;
        try {
            if (userId == -1) {
                for (int id : VUserManagerService.get().getUserIds()) {
                    VEnvironment.getVirtualPrivateStorageDir(id, pkg);
                    VEnvironment.getVirtualPrivateObbDir(id, pkg);
                }
            } else {
                VEnvironment.getVirtualPrivateStorageDir(userId, pkg);
                VEnvironment.getVirtualPrivateObbDir(userId, pkg);
            }
        } catch (Throwable e) {
            e.printStackTrace();
        }
        int N = mRemoteCallbackList.beginBroadcast();
        while (N-- > 0) {
            try {
                if (userId == -1) {
                    sendInstalledBroadcast(pkg);
                    mRemoteCallbackList.getBroadcastItem(N).onPackageInstalled(pkg);
                    mRemoteCallbackList.getBroadcastItem(N).onPackageInstalledAsUser(0, pkg);

                } else {
                    mRemoteCallbackList.getBroadcastItem(N).onPackageInstalledAsUser(userId, pkg);
                }
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
        mRemoteCallbackList.finishBroadcast();
        VAccountManagerService.get().refreshAuthenticatorCache(null);
    }

    private void notifyAppUninstalled(PackageSetting setting, int userId) {
        final String pkg = setting.packageName;
        int N = mRemoteCallbackList.beginBroadcast();
        while (N-- > 0) {
            try {
                if (userId == -1) {
                    sendUninstalledBroadcast(pkg);
                    mRemoteCallbackList.getBroadcastItem(N).onPackageUninstalled(pkg);
                    mRemoteCallbackList.getBroadcastItem(N).onPackageUninstalledAsUser(0, pkg);
                } else {
                    mRemoteCallbackList.getBroadcastItem(N).onPackageUninstalledAsUser(userId, pkg);
                }
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
        mRemoteCallbackList.finishBroadcast();
        VAccountManagerService.get().refreshAuthenticatorCache(null);
    }


    private void sendInstalledBroadcast(String packageName) {
        Intent intent = new Intent(Intent.ACTION_PACKAGE_ADDED);
        intent.setData(Uri.parse("package:" + packageName));
        VActivityManagerService.get().sendBroadcastAsUser(intent, VUserHandle.ALL);
    }

    private void sendUninstalledBroadcast(String packageName) {
        Intent intent = new Intent(Intent.ACTION_PACKAGE_REMOVED);
        intent.setData(Uri.parse("package:" + packageName));
        VActivityManagerService.get().sendBroadcastAsUser(intent, VUserHandle.ALL);
    }

    @Override
    public void registerObserver(IPackageObserver observer) {
        try {
            mRemoteCallbackList.register(observer);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    @Override
    public void unregisterObserver(IPackageObserver observer) {
        try {
            mRemoteCallbackList.unregister(observer);
        } catch (Throwable e) {
            e.printStackTrace();
        }
    }

    @Override
    public IAppRequestListener getAppRequestListener() {
        return mAppRequestListener;
    }

    @Override
    public void setAppRequestListener(final IAppRequestListener listener) {
        this.mAppRequestListener = listener;
        if (listener != null) {
            try {
                listener.asBinder().linkToDeath(new DeathRecipient() {
                    @Override
                    public void binderDied() {
                        listener.asBinder().unlinkToDeath(this, 0);
                        VAppManagerService.this.mAppRequestListener = null;
                    }
                }, 0);
            } catch (RemoteException e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void clearAppRequestListener() {
        this.mAppRequestListener = null;
    }

    @Override
    public InstalledAppInfo getInstalledAppInfo(String packageName, int flags) {
        synchronized (PackageCacheManager.class) {
            if (packageName != null) {
                PackageSetting setting = PackageCacheManager.getSetting(packageName);
                if (setting != null) {
                    return setting.getAppInfo();
                }
            }
            return null;
        }
    }

    public boolean isPackageLaunched(int userId, String packageName) {
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        return ps != null && ps.isLaunched(userId);
    }

    public void setPackageHidden(int userId, String packageName, boolean hidden) {
        PackageSetting ps = PackageCacheManager.getSetting(packageName);
        if (ps != null && VUserManagerService.get().exists(userId)) {
            ps.setHidden(userId, hidden);
            mPersistenceLayer.save();
        }
    }

    public int getAppId(String packageName) {
        PackageSetting setting = PackageCacheManager.getSetting(packageName);
        return setting != null ? setting.appId : -1;
    }


    void restoreFactoryState() {
        VLog.w(TAG, "Warning: Restore the factory state...");
        VEnvironment.getDalvikCacheDirectory().delete();
        VEnvironment.getUserSystemDirectory().delete();
        VEnvironment.getDataAppDirectory().delete();
    }

    public void savePersistenceData() {
        mPersistenceLayer.save();
    }
}
