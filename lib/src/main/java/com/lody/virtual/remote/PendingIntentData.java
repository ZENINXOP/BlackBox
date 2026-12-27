// Telegram - @ZENINXOP
package com.lody.virtual.remote;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

public class PendingIntentData implements Parcelable {

    public static final Creator<PendingIntentData> CREATOR = new Creator<PendingIntentData>() {
        public final PendingIntentData createFromParcel(Parcel source) {
            return new PendingIntentData(source);
        }

        public final PendingIntentData[] newArray(int size) {
            return new PendingIntentData[size];
        }
    };
    public String creator;
    public PendingIntent pendingIntent;
    public IBinder token;
    public int type;
    public int userId;
    public Intent intent;
    public int flags;

    protected PendingIntentData(Parcel source) {
        this.creator = source.readString();
        this.token = source.readStrongBinder();
        this.type = source.readInt();
        this.userId = source.readInt();
        this.intent = source.readParcelable(Intent.class.getClassLoader());
        this.flags = source.readInt();
        this.pendingIntent = PendingIntent.readPendingIntentOrNullFromParcel(source);
    }

    public PendingIntentData(String creator, IBinder binder) {
        this.creator = creator;
        this.token = binder;
        this.pendingIntent = readPendingIntent(binder);
    }

    public PendingIntentData(String creator, IBinder token, int type, int userId, Intent intent, int flags) {
        this.creator = creator;
        this.token = token;
        this.type = type;
        this.userId = userId;
        this.intent = intent;
        this.flags = flags;
        this.pendingIntent = readPendingIntent(token);
    }

    public static PendingIntent readPendingIntent(IBinder binder) {
        Parcel parcel = Parcel.obtain();
        parcel.writeStrongBinder(binder);
        parcel.setDataPosition(0);
        try {
            return PendingIntent.readPendingIntentOrNullFromParcel(parcel);
        } finally {
            parcel.recycle();
        }
    }

    public int describeContents() {
        return 0;
    }

    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(this.creator);
        dest.writeStrongBinder(this.token);
        dest.writeInt(this.type);
        dest.writeInt(this.userId);
        dest.writeParcelable(this.intent, flags);
        dest.writeInt(this.flags);
        this.pendingIntent.writeToParcel(dest, flags);
    }
}