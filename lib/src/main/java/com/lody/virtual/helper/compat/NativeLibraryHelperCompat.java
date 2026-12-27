// Telegram - @ZENINXOP
package com.lody.virtual.helper.compat;

import android.annotation.TargetApi;
import android.os.Build;
import android.os.SystemClock;

import com.lody.virtual.helper.utils.Reflect;
import com.lody.virtual.helper.utils.VLog;

import java.io.File;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import mirror.com.android.internal.content.NativeLibraryHelper;
import mirror.dalvik.system.VMRuntime;

public class NativeLibraryHelperCompat {

	private static String TAG = NativeLibraryHelperCompat.class.getSimpleName();

	public static int copyNativeBinaries(File apkFile, File sharedLibraryDir) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
			return copyNativeBinariesAfterL(apkFile, sharedLibraryDir);
		} else {
			return copyNativeBinariesBeforeL(apkFile, sharedLibraryDir);
		}
	}

	private static int copyNativeBinariesBeforeL(File apkFile, File sharedLibraryDir) {
		try {
			return Reflect.on(NativeLibraryHelper.TYPE).call("copyNativeBinariesIfNeededLI", apkFile, sharedLibraryDir)
					.get();
		} catch (Throwable e) {
			e.printStackTrace();
		}
		return -1;
	}

	@TargetApi(Build.VERSION_CODES.LOLLIPOP)
	private static int copyNativeBinariesAfterL(File apkFile, File sharedLibraryDir) {
		int result = -1;
		try {
			Object handle = NativeLibraryHelper.Handle.create.call(apkFile);
			if (handle == null) {
				// Still try to copy libc++ libs explicitly.
				copyLibcPlusPlusLibsFromApk(apkFile, sharedLibraryDir);
				return -1;
			}

			String abi = null;
			Set<String> abiSet = getABIsFromApk(apkFile.getAbsolutePath());
			if (abiSet == null || abiSet.isEmpty()) {
				copyLibcPlusPlusLibsFromApk(apkFile, sharedLibraryDir);
				return 0;
			}
			boolean is64Bit = VMRuntime.is64Bit.call(VMRuntime.getRuntime.call());
			if (is64Bit && isVM64(abiSet)) {
				if (Build.SUPPORTED_64_BIT_ABIS.length > 0) {
					int abiIndex = NativeLibraryHelper.findSupportedAbi.call(handle, Build.SUPPORTED_64_BIT_ABIS);
					if (abiIndex >= 0) {
						abi = Build.SUPPORTED_64_BIT_ABIS[abiIndex];
					}
				}
			} else {
				if (Build.SUPPORTED_32_BIT_ABIS.length > 0) {
					int abiIndex = NativeLibraryHelper.findSupportedAbi.call(handle, Build.SUPPORTED_32_BIT_ABIS);
					if (abiIndex >= 0) {
						abi = Build.SUPPORTED_32_BIT_ABIS[abiIndex];
					}
				}
			}

			if (abi == null) {
				VLog.e(TAG, "Not match any abi [%s].", apkFile.getPath());
				copyLibcPlusPlusLibsFromApk(apkFile, sharedLibraryDir);
				return -1;
			}

			result = NativeLibraryHelper.copyNativeBinaries.call(handle, sharedLibraryDir, abi);
		} catch (Throwable e) {
			VLog.d(TAG, "copyNativeBinaries with error : %s", e.getLocalizedMessage());
			e.printStackTrace();
		} finally {
			// Facebook/SoLoader stacks frequently require libc++ even when ABI-based extraction misses it.
			// Ensure it always exists for libdexload.so dependency resolution.
			try {
				copyLibcPlusPlusLibsFromApk(apkFile, sharedLibraryDir);
			} catch (Throwable t) {
				VLog.w(TAG, "copyLibcPlusPlusLibsFromApk failed: %s", t.getMessage());
			}
		}

		return result;
	}

	@TargetApi(Build.VERSION_CODES.LOLLIPOP)
	private static boolean isVM64(Set<String> supportedABIs) {
		if (Build.SUPPORTED_64_BIT_ABIS.length == 0) {
			return false;
		}

		if (supportedABIs == null || supportedABIs.isEmpty()) {
			return true;
		}

		for (String supportedAbi : supportedABIs) {
			if ("arm64-v8a".endsWith(supportedAbi) || "x86_64".equals(supportedAbi) || "mips64".equals(supportedAbi)) {
				return true;
			}
		}

		return false;
	}

	private static Set<String> getABIsFromApk(String apk) {
		// Handle split APK directories: path may be a directory containing base.apk + split APKs
		File apkPath = new File(apk);
		if (apkPath.isDirectory()) {
			Set<String> allABIs = new HashSet<>();
			File[] apkFiles = apkPath.listFiles((dir, name) -> name.endsWith(".apk"));
			if (apkFiles != null) {
				for (File f : apkFiles) {
					Set<String> abis = getABIsFromSingleApk(f.getAbsolutePath());
					if (abis != null) {
						allABIs.addAll(abis);
					}
				}
			}
			return allABIs.isEmpty() ? null : allABIs;
		}
		return getABIsFromSingleApk(apk);
	}

	private static Set<String> getABIsFromSingleApk(String apk) {
		try (ZipFile apkFile = new ZipFile(apk)) {
			Enumeration<? extends ZipEntry> entries = apkFile.entries();
			Set<String> supportedABIs = new HashSet<String>();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				String name = entry.getName();
				if (name.contains("../")) {
					continue;
				}
				if (name.startsWith("lib/") && !entry.isDirectory() && name.endsWith(".so")) {
					String supportedAbi = name.substring(name.indexOf("/") + 1, name.lastIndexOf("/"));
					supportedABIs.add(supportedAbi);
				}
			}
			return supportedABIs;
		} catch (Exception e) {
			e.printStackTrace();
		}

		return null;
	}

	private static void copyLibcPlusPlusLibsFromApk(File apkFile, File sharedLibraryDir) {
		if (apkFile == null || sharedLibraryDir == null) {
			return;
		}
		if (!sharedLibraryDir.exists() && !sharedLibraryDir.mkdirs()) {
			// can't create output dir; give up
			return;
		}
		if (!apkFile.exists()) {
			return;
		}
		// Handle split APK directories: extract from each APK inside.
		if (apkFile.isDirectory()) {
			File[] apks = apkFile.listFiles((dir, name) -> name != null && name.toLowerCase().endsWith(".apk"));
			if (apks == null || apks.length == 0) {
				return;
			}
			for (File f : apks) {
				copyLibcPlusPlusLibsFromApk(f, sharedLibraryDir);
			}
			return;
		}

		try (ZipFile zf = new ZipFile(apkFile)) {
			Enumeration<? extends ZipEntry> entries = zf.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				if (entry == null) continue;

				String name = entry.getName();
				if (entry.isDirectory() || name == null) continue;

				// Target common libc++ runtime libs; keep it broad for lib/abi/* naming variations.
				// Examples:
				//   lib/arm64-v8a/libc++.so
				//   lib/arm64-v8a/libc++_shared.so
				//   lib/arm64-v8a/libc++_shared.so, etc.
				String fileName = name;
				int lastSlash = name.lastIndexOf('/');
				if (lastSlash >= 0 && lastSlash + 1 < name.length()) {
					fileName = name.substring(lastSlash + 1);
				}

				boolean isLibc =
						(fileName != null && fileName.startsWith("libc++"))
								|| "libc++.so".equals(fileName)
								|| "libc++_shared.so".equals(fileName);

				if (!name.startsWith("lib/") || !name.endsWith(".so") || !isLibc) {
					continue;
				}

				// Copy just the .so basename into the flat sharedLibraryDir
				String outName = fileName;
				if (outName == null || outName.isEmpty()) continue;

					File out = new File(sharedLibraryDir, outName);
					if (out.exists()) {
						// Keep existing if already present.
						// (Most cases: all ABIs map to same filename like libc++.so)
						// Still ensure executable permission for SoLoader.
						try {
							com.lody.virtual.helper.utils.FileUtils.chmod(out.getAbsolutePath(),
									com.lody.virtual.helper.utils.FileUtils.FileMode.MODE_755);
						} catch (Throwable ignored) {
						}
						continue;
					}


				// Extract entry to output file.
				java.io.InputStream is = zf.getInputStream(entry);
				try (java.io.OutputStream os = new java.io.FileOutputStream(out)) {
					byte[] buffer = new byte[8192];
					int read;
					while ((read = is.read(buffer)) >= 0) {
						os.write(buffer, 0, read);
					}
					os.flush();
				} finally {
					try { is.close(); } catch (Throwable ignored) {}
				}
			}
		} catch (Throwable e) {
			VLog.d(TAG, "copyLibcPlusPlusLibsFromApk error: %s", e.getLocalizedMessage());
			e.printStackTrace();
		}
	}

	public static boolean isApk64(String apk) {
		long start = SystemClock.elapsedRealtime();
		Set<String> abIsFromApk = getABIsFromApk(apk);
		System.out.println("pkg: " + apk + " abis: " + abIsFromApk + " cost: " + (SystemClock.elapsedRealtime() - start));
		return isVM64(abIsFromApk);
	}
}
