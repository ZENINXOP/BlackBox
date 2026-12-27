// Telegram - @ZENINXOP
package android.window;

import android.os.Parcel;
import android.os.Parcelable;

public class SplashScreenView$SplashScreenViewParcelable implements Parcelable {
    public static final Creator<SplashScreenView$SplashScreenViewParcelable> CREATOR = new Creator<SplashScreenView$SplashScreenViewParcelable>() {
        @Override
        public SplashScreenView$SplashScreenViewParcelable createFromParcel(Parcel in) {
            return new SplashScreenView$SplashScreenViewParcelable();
        }

        @Override
        public SplashScreenView$SplashScreenViewParcelable[] newArray(int size) {
            return new SplashScreenView$SplashScreenViewParcelable[size];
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
