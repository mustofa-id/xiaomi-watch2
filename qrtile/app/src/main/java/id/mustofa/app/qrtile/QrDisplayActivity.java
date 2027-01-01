package id.mustofa.app.qrtile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.zxing.WriterException;

/** Full-screen, bright, keep-awake QR view opened from the tile. */
public class QrDisplayActivity extends Activity {

    private View root;
    private ImageView imageView;
    private TextView errorView;
    private Bitmap currentBitmap;
    private int generation;
    private boolean rendering;
    private QrRenderer.Style style = QrRenderer.Style.GREEN_ON_BLACK;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_display);

        root = findViewById(R.id.root);
        imageView = findViewById(R.id.qr_image);
        errorView = findViewById(R.id.text_qr_error);
        imageView.setOnClickListener(view -> toggleStyle());
        imageView.setOnLongClickListener(view -> {
            startActivity(new Intent(this, QrEditorActivity.class));
            return true;
        });
        errorView.setOnClickListener(view ->
                startActivity(new Intent(this, QrEditorActivity.class)));

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams attributes = window.getAttributes();
        attributes.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL;
        window.setAttributes(attributes);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
        applyStyleChrome();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        generation++;
        rendering = false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        generation++;
        rendering = false;
        clearBitmap();
    }

    private void toggleStyle() {
        if (rendering || currentBitmap == null || errorView.getVisibility() == View.VISIBLE) {
            return;
        }
        style = style == QrRenderer.Style.GREEN_ON_BLACK
                ? QrRenderer.Style.BLACK_ON_WHITE
                : QrRenderer.Style.GREEN_ON_BLACK;
        applyStyleChrome();
        render();
    }

    private void applyStyleChrome() {
        int background = style.background;
        int foreground = style == QrRenderer.Style.GREEN_ON_BLACK ? Color.WHITE : Color.BLACK;
        root.setBackgroundColor(background);
        imageView.setBackgroundColor(background);
        errorView.setBackgroundColor(background);
        errorView.setTextColor(foreground);
        Window window = getWindow();
        window.setStatusBarColor(background);
        window.setNavigationBarColor(background);
    }

    private void render() {
        final int requestedGeneration = ++generation;
        final String value = QrConfig.getValue(this);
        rendering = true;
        if (value.isEmpty()) {
            rendering = false;
            clearBitmap();
            errorView.setText(R.string.display_no_value);
            errorView.setVisibility(View.VISIBLE);
            return;
        }
        final int canvasPx = QrConfig.displayCanvasPx(this);
        final String tooLong = getString(R.string.display_too_long);
        final QrRenderer.Style requestedStyle = style;

        new Thread(() -> {
            Bitmap logo = QrLogos.load(QrDisplayActivity.this);
            Bitmap rendered = null;
            String error = null;
            try {
                QrRenderer.Result result = QrRenderer.render(
                        value,
                        logo,
                        canvasPx,
                        Bitmap.Config.ARGB_8888,
                        requestedStyle);
                rendered = result.bitmap;
            } catch (WriterException e) {
                error = tooLong;
            } catch (IllegalArgumentException e) {
                error = getString(R.string.display_too_dense);
            } finally {
                if (logo != null) {
                    logo.recycle();
                }
            }

            final Bitmap bitmap = rendered;
            final String message = error;
            runOnUiThread(() -> {
                if (isDestroyed() || requestedGeneration != generation) {
                    if (bitmap != null && !bitmap.isRecycled()) {
                        bitmap.recycle();
                    }
                    return;
                }
                rendering = false;
                if (bitmap != null) {
                    Bitmap old = currentBitmap;
                    currentBitmap = bitmap;
                    imageView.setImageBitmap(bitmap);
                    imageView.setVisibility(View.VISIBLE);
                    errorView.setVisibility(View.GONE);
                    if (old != null && old != bitmap && !old.isRecycled()) {
                        old.recycle();
                    }
                } else {
                    clearBitmap();
                    errorView.setText(message != null
                            ? message
                            : getString(R.string.display_no_value));
                    errorView.setVisibility(View.VISIBLE);
                }
            });
        }, "qr-render").start();
    }

    private void clearBitmap() {
        imageView.setImageDrawable(null);
        if (currentBitmap != null && !currentBitmap.isRecycled()) {
            currentBitmap.recycle();
        }
        currentBitmap = null;
    }
}
