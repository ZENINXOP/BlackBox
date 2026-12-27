// Telegram - @ZENINXOP
package android.window;

import android.os.Parcel;
import android.os.Parcelable;

public class ActivityWindowInfo implements Parcelable {
    public static final Creator<ActivityWindowInfo> CREATOR = new Creator<ActivityWindowInfo>() {
        @Override
        public ActivityWindowInfo createFromParcel(Parcel in) {
            return new ActivityWindowInfo();
        }

        @Override
        public ActivityWindowInfo[] newArray(int size) {
            return new ActivityWindowInfo[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
    }
}
