package id.mustofa.app.qrtile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
import android.util.Base64;

import java.nio.charset.StandardCharsets;

/** Explicit receiver used by ADB to change the value or refresh the tile. */
public class ConfigReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!isAllowedCaller()) {
            return;
        }
        String action = intent.getAction();
        if (action == null) {
            return;
        }
        switch (action) {
            case QrConfig.ACTION_SET_VALUE:
                String value = intent.getStringExtra(QrConfig.EXTRA_VALUE);
                if (value != null) {
                    QrConfig.setValue(context, value);
                }
                break;
            case QrConfig.ACTION_SET_VALUE_B64:
                String encoded = intent.getStringExtra(QrConfig.EXTRA_VALUE_B64);
                if (encoded != null) {
                    try {
                        byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
                        QrConfig.setValue(
                                context, new String(bytes, StandardCharsets.UTF_8));
                    } catch (IllegalArgumentException ignored) {
                        // Invalid base64 leaves the current value untouched.
                    }
                }
                break;
            case QrConfig.ACTION_CLEAR_VALUE:
                QrConfig.setValue(context, "");
                break;
            case QrConfig.ACTION_REFRESH:
                QrConfig.refresh(context);
                break;
            case QrConfig.ACTION_CLEAR_LOGO:
                QrLogos.delete(context);
                QrConfig.requestUpdate(context);
                break;
            default:
                break;
        }
    }

    private boolean isAllowedCaller() {
        if (Build.VERSION.SDK_INT >= 34) {
            int uid = getSentFromUid();
            if (uid >= 0
                    && uid != Process.SHELL_UID
                    && uid != Process.myUid()
                    && uid != 0) {
                return false;
            }
        }
        return true;
    }
}
