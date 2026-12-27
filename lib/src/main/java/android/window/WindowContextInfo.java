// Telegram - @ZENINXOP
package android.window;

import android.os.Parcel;
import android.os.Parcelable;

public class WindowContextInfo implements Parcelable {
    public static final Creator<WindowContextInfo> CREATOR = new Creator<WindowContextInfo>() {
        @Override
        public WindowContextInfo createFromParcel(Parcel in) {
            return new WindowContextInfo();
        }

        @Override
        public WindowContextInfo[] newArray(int size) {
            return new WindowContextInfo[size];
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
