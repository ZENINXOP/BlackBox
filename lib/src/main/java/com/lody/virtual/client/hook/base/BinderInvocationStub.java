// Telegram - @ZENINXOP
package com.lody.virtual.client.hook.base;

import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;
import android.util.Log;

import com.lody.virtual.client.core.VirtualCore;

import java.io.FileDescriptor;
import java.lang.reflect.Method;

import mirror.RefStaticMethod;
import mirror.android.os.ServiceManager;

/**
 * @author Lody
 */
@SuppressWarnings("unchecked")
public class BinderInvocationStub extends MethodInvocationStub<IInterface> implements IBinder {

    private static final String TAG = BinderInvocationStub.class.getSimpleName();
    private IBinder mBaseBinder;
    private IBinder mServiceBinder;

    public BinderInvocationStub(RefStaticMethod<IInterface> asInterfaceMethod, IBinder binder) {
        this(asInterface(asInterfaceMethod, binder));
    }

    public BinderInvocationStub(Class<?> stubClass, IBinder binder) {
        this(asInterface(stubClass, binder));
    }


    public BinderInvocationStub(IInterface mBaseInterface) {
        super(mBaseInterface);
        mBaseBinder = getBaseInterface() != null ? getBaseInterface().asBinder() : null;
        addMethodProxy(new AsBinder());
        mServiceBinder = createServiceBinder();
    }

    private static IInterface asInterface(RefStaticMethod<IInterface> asInterfaceMethod, IBinder binder) {
        if (asInterfaceMethod == null || binder == null) {
            return null;
        }
        return asInterfaceMethod.call(binder);
    }

    private static IInterface asInterface(Class<?> stubClass, IBinder binder) {
        try {
            if (stubClass == null || binder == null) {
                return null;
            }
            Method asInterface = stubClass.getMethod("asInterface", IBinder.class);
            return (IInterface) asInterface.invoke(null, binder);
        } catch (Exception e) {
            Log.d(TAG, "Could not create stub " + stubClass.getName() + ". Cause: " + e);
            return null;
        }
    }

    /**
     * Creates a real android.os.Binder that can be safely marshalled through native Parcel code.
     * On Android 16+, ibinderForJavaObject() requires the object to be an instanceof
     * android.os.Binder (it checks for the native peer mNativeData). BinderInvocationStub
     * implements IBinder but does NOT extend Binder, so passing it directly to native code
     * causes "ibinderForJavaObject: is not a Binder object" and "markForBinder is null".
     * This wrapper is a real Binder subclass whose onTransact delegates to the stub's transact.
     */
    private IBinder createServiceBinder() {
        if (mBaseBinder == null) {
            return null;
        }
        final BinderInvocationStub stub = this;
        return new android.os.Binder() {
            @Override
            protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
                if (stub.mBaseBinder == null) {
                    return false;
                }
                return stub.mBaseBinder.transact(code, data, reply, flags);
            }

            @Override
            public IInterface queryLocalInterface(String descriptor) {
                return stub.getProxyInterface();
            }

            @Override
            public String getInterfaceDescriptor() {
                try {
                    return stub.getInterfaceDescriptor();
                } catch (RemoteException e) {
                    return null;
                }
            }

            @Override
            public boolean pingBinder() {
                return stub.pingBinder();
            }

            @Override
            public boolean isBinderAlive() {
                return stub.isBinderAlive();
            }

            @Override
            public void dump(FileDescriptor fd, String[] args) {
                try {
                    stub.dump(fd, args);
                } catch (RemoteException e) {
                    // ignored
                }
            }

            @Override
            public void dumpAsync(FileDescriptor fd, String[] args) {
                try {
                    stub.dumpAsync(fd, args);
                } catch (RemoteException e) {
                    // ignored
                }
            }

            @Override
            public void linkToDeath(DeathRecipient recipient, int flags) {
                try {
                    stub.linkToDeath(recipient, flags);
                } catch (RemoteException e) {
                    // ignored
                }
            }

            @Override
            public boolean unlinkToDeath(DeathRecipient recipient, int flags) {
                return stub.unlinkToDeath(recipient, flags);
            }
        };
    }

    /**
     * Returns the real android.os.Binder wrapper that is safe for native marshalling.
     * Returns null if there is no base binder.
     */
    public IBinder getServiceBinder() {
        return mServiceBinder;
    }

    public void replaceService(String name) {
        if (mServiceBinder != null) {
            ServiceManager.sCache.get().put(name, mServiceBinder);
        }
    }

    private final class AsBinder extends MethodProxy {

        @Override
        public String getMethodName() {
            return "asBinder";
        }

        @Override
        public Object call(Object who, Method method, Object... args) throws Throwable {
            if (mServiceBinder != null) {
                return mServiceBinder;
            }
            return BinderInvocationStub.this;
        }
    }


    @Override
    public String getInterfaceDescriptor() throws RemoteException {
        if (mBaseBinder == null) {
            return null;
        }
        return mBaseBinder.getInterfaceDescriptor();
    }

    public Context getContext() {
        return VirtualCore.get().getContext();
    }

    @Override
    public boolean pingBinder() {
        return mBaseBinder != null && mBaseBinder.pingBinder();
    }

    @Override
    public boolean isBinderAlive() {
        return mBaseBinder != null && mBaseBinder.isBinderAlive();
    }

    @Override
    public IInterface queryLocalInterface(String descriptor) {
        return getProxyInterface();
    }

    @Override
    public void dump(FileDescriptor fd, String[] args) throws RemoteException {
        if (mBaseBinder == null) {
            return;
        }
        mBaseBinder.dump(fd, args);
    }

    @TargetApi(Build.VERSION_CODES.HONEYCOMB_MR2)
    @Override
    public void dumpAsync(FileDescriptor fd, String[] args) throws RemoteException {
        if (mBaseBinder == null) {
            return;
        }
        mBaseBinder.dumpAsync(fd, args);
    }

    @Override
    public boolean transact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
        if (mBaseBinder == null) {
            return false;
        }
        return mBaseBinder.transact(code, data, reply, flags);
    }

    @Override
    public void linkToDeath(DeathRecipient recipient, int flags) throws RemoteException {
        if (mBaseBinder == null) {
            throw new RemoteException("Cannot linkToDeath: mBaseBinder is null");
        }
        mBaseBinder.linkToDeath(recipient, flags);
    }

    @Override
    public boolean unlinkToDeath(DeathRecipient recipient, int flags) {
        if (mBaseBinder == null) {
            return true;
        }
        return mBaseBinder.unlinkToDeath(recipient, flags);
    }

    public IBinder getBaseBinder() {
        return mBaseBinder;
    }

}
