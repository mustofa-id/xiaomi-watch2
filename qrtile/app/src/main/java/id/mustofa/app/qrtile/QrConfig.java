package id.mustofa.app.qrtile;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;

import androidx.wear.tiles.TileService;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Persistent QR value and logo location shared by the tile and activities. */
final class QrConfig {

    static final String ACTION_SET_VALUE = "id.mustofa.app.qrtile.SET_VALUE";
    static final String ACTION_SET_VALUE_B64 = "id.mustofa.app.qrtile.SET_VALUE_B64";
    static final String ACTION_CLEAR_VALUE = "id.mustofa.app.qrtile.CLEAR_VALUE";
    static final String ACTION_REFRESH = "id.mustofa.app.qrtile.REFRESH";
    static final String ACTION_CLEAR_LOGO = "id.mustofa.app.qrtile.CLEAR_LOGO";
    static final String EXTRA_VALUE = "value";
    static final String EXTRA_VALUE_B64 = "value_b64";

    private static final String PREFS_NAME = "qr_config";
    private static final String KEY_VALUE = "value";
    private static final String KEY_REVISION = "revision";
    private static final String LOGO_FILE = "logo.png";
    private static final int RENDER_REVISION = 4;

    private QrConfig() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    static String getValue(Context context) {
        return prefs(context).getString(KEY_VALUE, "");
    }

    static void setValue(Context context, String value) {
        prefs(context).edit().putString(KEY_VALUE, value == null ? "" : value).apply();
        requestUpdate(context);
    }

    static File logoDir(Context context) {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) {
            dir = new File(context.getFilesDir(), "files");
        }
        if (!dir.isDirectory()) {
            // Best effort; callers handle a missing file as "no logo".
            dir.mkdirs();
        }
        return dir;
    }

    static File logoFile(Context context) {
        return new File(logoDir(context), LOGO_FILE);
    }

    static boolean hasLogo(Context context) {
        File file = logoFile(context);
        return file.isFile() && file.length() > 0;
    }

    static int displayCanvasPx(Context context) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        return Math.min(metrics.widthPixels, metrics.heightPixels);
    }

    /**
     * Changes whenever the value, logo file, or rendering geometry changes.
     * The host uses this to invalidate its cached inline QR image.
     */
    static String version(Context context, int canvasPx) {
        File logo = logoFile(context);
        String value = getValue(context);
        int revision = prefs(context).getInt(KEY_REVISION, 0);
        String seed = RENDER_REVISION
                + "\n" + canvasPx
                + "\n" + revision
                + "\n" + value
                + "\n" + (logo.isFile() ? logo.length() : 0)
                + "\n" + (logo.isFile() ? logo.lastModified() : 0);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(seed.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(24);
            for (int i = 0; i < 12; i++) {
                hex.append(String.format("%02x", hash[i]));
            }
            return "qr-" + hex;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    static void requestUpdate(Context context) {
        try {
            Context appContext = context.getApplicationContext();
            TileService.getUpdater(appContext != null ? appContext : context)
                    .requestUpdate(QrTileService.class);
        } catch (RuntimeException ignored) {
            // No active tile or no tile host; the next bind still sees the new state.
        }
    }

    /** Forces a different resource version even if the logo file metadata did not change. */
    static void refresh(Context context) {
        SharedPreferences preferences = prefs(context);
        preferences.edit()
                .putInt(KEY_REVISION, preferences.getInt(KEY_REVISION, 0) + 1)
                .apply();
        requestUpdate(context);
    }
}
