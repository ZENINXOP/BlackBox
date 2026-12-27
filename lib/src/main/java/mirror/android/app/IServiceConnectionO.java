// Telegram - @ZENINXOP
package mirror.android.app;

import android.content.ComponentName;
import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

import mirror.MethodParams;
import mirror.RefClass;
import mirror.RefMethod;

public class IServiceConnectionO {
    public static Class<?> TYPE = RefClass.load(IServiceConnectionO.class, "android.app.IServiceConnection");

    @MethodParams({ComponentName.class, IBinder.class, boolean.class})
    public static RefMethod<Void> connected;

    public static void connected(IInterface conn, ComponentName component, IBinder service, boolean dead) throws RemoteException {
        try {
            Class<?> serviceConnClass = null;
            try {
                serviceConnClass = Class.forName("android.app.IServiceConnection");
            } catch (ClassNotFoundException e) {
                // Ignore and fall back to searching interfaces
            }

            java.lang.reflect.Method connectedMethod = null;
            if (serviceConnClass != null) {
                for (java.lang.reflect.Method m : serviceConnClass.getDeclaredMethods()) {
                    if (m.getName().equals("connected")) {
                        connectedMethod = m;
                        break;
                    }
                }
            }

            if (connectedMethod == null) {
                connectedMethod = getConnectedMethodRecursively(conn.getClass());
            }

            if (connectedMethod != null) {
                connectedMethod.setAccessible(true);
                int paramCount = connectedMethod.getParameterTypes().length;
                if (paramCount == 3) {
                    connectedMethod.invoke(conn, component, service, dead);
                    return;
                } else if (paramCount == 2) {
                    connectedMethod.invoke(conn, component, service);
                    return;
                }
            }
        } catch (Throwable t) {
            if (t.getCause() instanceof RemoteException) {
                throw (RemoteException) t.getCause();
            }
        }
        if (connected != null) {
            connected.call(conn, component, service, dead);
        } else {
            throw new RemoteException("connected method not found on IServiceConnection");
        }
    }

    private static java.lang.reflect.Method getConnectedMethodRecursively(Class<?> cls) {
        if (cls == null) return null;
        for (Class<?> iface : cls.getInterfaces()) {
            if (iface.getName().equals("android.app.IServiceConnection") || iface.getName().endsWith("IServiceConnection")) {
                for (java.lang.reflect.Method m : iface.getDeclaredMethods()) {
                    if (m.getName().equals("connected")) {
                        return m;
                    }
                }
            }
            java.lang.reflect.Method m = getConnectedMethodRecursively(iface);
            if (m != null) return m;
        }
        return getConnectedMethodRecursively(cls.getSuperclass());
    }
}
