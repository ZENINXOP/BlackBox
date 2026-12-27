// Telegram - @ZENINXOP
package com.lody.virtual.helper.utils;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.ComponentInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcelable;

import com.lody.virtual.GmsSupport;
import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.helper.compat.BundleCompat;
import com.lody.virtual.client.env.SpecialComponentList;
import com.lody.virtual.client.ipc.VActivityManager;
import com.lody.virtual.client.stub.StubPendingActivity;
import com.lody.virtual.client.stub.StubPendingReceiver;
import com.lody.virtual.client.stub.StubPendingService;
import com.lody.virtual.helper.compat.ObjectsCompat;
import com.lody.virtual.os.VUserHandle;

import static android.content.pm.ActivityInfo.LAUNCH_SINGLE_INSTANCE;

/**
 * @author Lody
 */
public class ComponentUtils {

    public static String getTaskAffinity(ActivityInfo info) {
        if (info.launchMode == LAUNCH_SINGLE_INSTANCE) {
            return "-SingleInstance-" + info.packageName + "/" + info.name;
        } else if (info.taskAffinity == null && info.applicationInfo.taskAffinity == null) {
            return info.packageName;
        } else if (info.taskAffinity != null) {
            return info.taskAffinity;
        }
        return info.applicationInfo.taskAffinity;
    }

    public static boolean isSameIntent(Intent a, Intent b) {
        if (a != null && b != null) {
            if (!ObjectsCompat.equals(a.getAction(), b.getAction())) {
                return false;
            }
            if (!ObjectsCompat.equals(a.getData(), b.getData())) {
                return false;
            }
            if (!ObjectsCompat.equals(a.getType(), b.getType())) {
                return false;
            }
            Object pkgA = a.getPackage();
            if (pkgA == null && a.getComponent() != null) {
                pkgA = a.getComponent().getPackageName();
            }
            String pkgB = b.getPackage();
            if (pkgB == null && b.getComponent() != null) {
                pkgB = b.getComponent().getPackageName();
            }
            if (!ObjectsCompat.equals(pkgA, pkgB)) {
                return false;
            }
            if (!ObjectsCompat.equals(a.getComponent(), b.getComponent())) {
                return false;
            }
            if (!ObjectsCompat.equals(a.getCategories(), b.getCategories())) {
                return false;
            }
        }
        return true;
    }

    public static String getProcessName(ComponentInfo componentInfo) {
        String processName = componentInfo.processName;
        if (processName == null) {
            processName = componentInfo.packageName;
            componentInfo.processName = processName;
        }
        return processName;
    }

    public static boolean isSameComponent(ComponentInfo first, ComponentInfo second) {

        if (first != null && second != null) {
            String pkg1 = first.packageName + "";
            String pkg2 = second.packageName + "";
            String name1 = first.name + "";
            String name2 = second.name + "";
            return pkg1.equals(pkg2) && name1.equals(name2);
        }
        return false;
    }

    public static ComponentName toComponentName(ComponentInfo componentInfo) {
        return new ComponentName(componentInfo.packageName, componentInfo.name);
    }

    public static boolean isSystemApp(ApplicationInfo applicationInfo) {
        return !GmsSupport.isGmsFamilyPackage(applicationInfo.packageName)
                && ((ApplicationInfo.FLAG_SYSTEM & applicationInfo.flags) != 0
                || SpecialComponentList.SpecSystemComponent.isSpecSystemPackage(applicationInfo.packageName));
    }

    public static boolean isStubComponent(Intent intent) {
        return intent != null
                && intent.getComponent() != null
                && VirtualCore.get().getHostPkg().equals(intent.getComponent().getPackageName());
    }

    public static Intent redirectBroadcastIntent(Intent intent, int userId) {
        Intent newIntent = intent.cloneFilter();
        newIntent.setComponent(null);
        newIntent.setPackage(null);
        ComponentName component = intent.getComponent();
        String pkg = intent.getPackage();
        if (component != null) {
            newIntent.putExtra("_VA_|_user_id_", userId);
            newIntent.setAction(String.format("_VA_%s_%s", component.getPackageName(), component.getClassName()));
            newIntent.putExtra("_VA_|_component_", component);
            newIntent.putExtra("_VA_|_intent_", new Intent(intent));
        } else if (pkg != null) {
            newIntent.putExtra("_VA_|_user_id_", userId);
            newIntent.putExtra("_VA_|_creator_", pkg);
            newIntent.putExtra("_VA_|_intent_", new Intent(intent));
            String protectedAction = SpecialComponentList.protectAction(intent.getAction());
            if (protectedAction != null) {
                newIntent.setAction(protectedAction);
            }
        } else {
            newIntent.putExtra("_VA_|_user_id_", userId);
            newIntent.putExtra("_VA_|_intent_", new Intent(intent));
            String protectedAction = SpecialComponentList.protectAction(intent.getAction());
            if (protectedAction != null) {
                newIntent.setAction(protectedAction);
            }
        }
        return newIntent;
    }

    public static class IntentSenderInfo {
        public int userId;
        public String targetPkg;
        public String originalType;
        public String type;
        public Bundle fillIn;
        public Bundle base;
        public Bundle options;
        public IBinder callerActivity;
        public Intent intent;
    }

    public static Intent redirectIntentSender(int type, String creator, Intent intent, IBinder iBinder) {
        if (type == 3) {
            return null;
        }
        Intent cloneFilter = intent.cloneFilter();
        cloneFilter.setSourceBounds(intent.getSourceBounds());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            cloneFilter.setClipData(intent.getClipData());
        }
        cloneFilter.addFlags(3 & intent.getFlags());
        cloneFilter.addFlags(intent.getFlags() & 64);
        cloneFilter.addFlags(intent.getFlags() & 128);
        String typeStr = cloneFilter.getType();
        ComponentName component = cloneFilter.getComponent();
        String str2;
        if (typeStr == null) {
            str2 = creator;
        } else {
            str2 = typeStr + ":" + creator;
        }
        if (component != null) {
            str2 = str2 + ":" + component.flattenToString();
        }
        cloneFilter.setDataAndType(cloneFilter.getData(), str2);

        if (type == 2) {
            cloneFilter.setClass(VirtualCore.get().getContext(), StubPendingActivity.class);
            cloneFilter.setFlags(intent.getFlags());
            if (iBinder != null) {
                try {
                    Parcelable activityForToken = VActivityManager.get().getActivityForToken(iBinder);
                    if (activityForToken != null) {
                        cloneFilter.putExtra("_VA_|_caller_", activityForToken);
                    }
                } catch (Throwable th) {
                    // ignore
                }
            }
        } else if (type == 4) {
            cloneFilter.setClass(VirtualCore.get().getContext(), StubPendingService.class);
        } else {
            cloneFilter.setClass(VirtualCore.get().getContext(), StubPendingReceiver.class);
        }
        Intent selector = new Intent();
        selector.putExtra("_VA_|_user_id_", VUserHandle.myUserId());
        selector.putExtra("_VA_|_intent_", intent);
        selector.putExtra("_VA_|_target_pkg_", creator);
        selector.putExtra("_VA_|_original_type_", typeStr);
        selector.putExtra("_VA_|_type_", str2);
        cloneFilter.setPackage(null);
        cloneFilter.setSelector(selector);
        return cloneFilter;
    }

    public static void prepareIntentSender(Intent intent, IBinder callerActivity, Bundle options) {
        Bundle extras = intent.getExtras();
        if (extras != null) {
            intent.getExtras().clear();
            intent.putExtra("_VA_|_fill_in_", extras);
        }
        if (options != null) {
            intent.putExtra("_VA_|_options_", options);
        }
        if (callerActivity != null) {
            Bundle bundle = new Bundle();
            BundleCompat.putBinder(bundle, "binder", callerActivity);
            intent.putExtra("_VA_|_caller_activity_", bundle);
        }
    }

    public static IntentSenderInfo unpackIntentSender(Intent intent, boolean includeActivityCaller) {
        Intent selector = intent.getSelector();
        if (selector == null) {
            return null;
        }
        IntentSenderInfo info = new IntentSenderInfo();
        info.userId = selector.getIntExtra("_VA_|_user_id_", -1);
        info.targetPkg = selector.getStringExtra("_VA_|_target_pkg_");
        info.originalType = selector.getStringExtra("_VA_|_original_type_");
        info.type = selector.getStringExtra("_VA_|_type_");
        info.fillIn = intent.getExtras();

        Intent innerIntent = selector.getParcelableExtra("_VA_|_intent_");
        if (innerIntent != null) {
            info.base = innerIntent.getExtras();
        }

        Intent clone = intent.cloneFilter();
        if (innerIntent != null) {
            clone.setComponent(innerIntent.getComponent());
            clone.setPackage(innerIntent.getPackage());
            clone.setSelector(innerIntent.getSelector());
            clone.setFlags(innerIntent.getFlags());
            if (android.text.TextUtils.equals(info.type, intent.getType())) {
                clone.setDataAndType(innerIntent.getData(), info.originalType);
            }
            if (innerIntent.getClipData() == null && intent.getClipData() != null) {
                clone.setClipData(intent.getClipData());
                if ((intent.getFlags() & Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) != 0) {
                    clone.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                }
            }
        }

        if (includeActivityCaller) {
            Bundle bundle = intent.getBundleExtra("_VA_|_caller_activity_");
            if (bundle != null) {
                info.callerActivity = BundleCompat.getBinder(bundle, "binder");
            }
            info.options = intent.getBundleExtra("_VA_|_options_");
            info.fillIn = intent.getBundleExtra("_VA_|_fill_in_");
        }

        clone.putExtra("_VA_|_fill_in_", info.fillIn);
        clone.putExtra("_VA_|_base_", info.base);
        info.intent = clone;
        return info;
    }

    public static void mergeIntentExtras(Intent intent, ClassLoader classLoader) {
        intent.setExtrasClassLoader(classLoader);
        try {
            Bundle extras = intent.getExtras();
            if (extras != null) {
                Bundle fillIn = extras.getBundle("_VA_|_fill_in_");
                Bundle base = extras.getBundle("_VA_|_base_");
                if (fillIn == null && base == null) {
                    return;
                }
                if (fillIn != null) {
                    fillIn.setClassLoader(classLoader);
                }
                if (base != null) {
                    base.setClassLoader(classLoader);
                }
                if (fillIn != null && base != null) {
                    fillIn.putAll(base);
                }
                if (fillIn == null) {
                    fillIn = base;
                }
                intent.replaceExtras(fillIn);
            }
        } catch (Throwable th) {
            th.printStackTrace();
        }
    }
}
