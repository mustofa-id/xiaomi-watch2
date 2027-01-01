package id.mustofa.app.qrtile;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.WriterException;

/** Settings screen for the single QR value and optional logo. */
public class QrEditorActivity extends Activity {

    private static final int REQUEST_LOGO = 1;

    private EditText valueEdit;
    private TextView infoText;
    private TextView logoStatus;
    private Button removeLogoButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_qr_editor);

        valueEdit = findViewById(R.id.edit_value);
        infoText = findViewById(R.id.text_qr_info);
        logoStatus = findViewById(R.id.text_logo_status);
        removeLogoButton = findViewById(R.id.button_remove_logo);

        valueEdit.setText(QrConfig.getValue(this));
        valueEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateInfo();
            }
        });

        findViewById(R.id.button_save).setOnClickListener(view -> save(false));
        findViewById(R.id.button_show_qr).setOnClickListener(view -> save(true));
        findViewById(R.id.button_choose_logo).setOnClickListener(view -> chooseLogo());
        removeLogoButton.setOnClickListener(view -> removeLogo());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshLogoUi();
        updateInfo();
    }

    private boolean save(boolean show) {
        String value = valueEdit.getText().toString();
        if (value.isEmpty()) {
            Toast.makeText(this, R.string.value_required, Toast.LENGTH_SHORT).show();
            return false;
        }
        try {
            QrEncoder.encode(value, QrConfig.hasLogo(this));
        } catch (WriterException | IllegalArgumentException e) {
            Toast.makeText(this, R.string.value_too_long, Toast.LENGTH_SHORT).show();
            return false;
        }
        QrConfig.setValue(this, value);
        updateInfo();
        if (show) {
            startActivity(new Intent(this, QrDisplayActivity.class));
        } else {
            Toast.makeText(this, R.string.value_saved, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void chooseLogo() {
        String value = valueEdit.getText().toString();
        if (!value.isEmpty()) {
            try {
                QrEncoder.encode(value, true);
            } catch (WriterException | IllegalArgumentException e) {
                Toast.makeText(this, R.string.logo_value_too_long, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, REQUEST_LOGO);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.logo_picker_missing, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_LOGO || resultCode != RESULT_OK || data == null) {
            return;
        }
        Uri uri = data.getData();
        if (uri == null) {
            return;
        }
        try {
            if (!QrLogos.importUri(this, uri)) {
                Toast.makeText(this, R.string.logo_import_failed, Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (Exception e) {
            Toast.makeText(this, R.string.logo_import_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        QrConfig.requestUpdate(this);
        refreshLogoUi();
        updateInfo();
        Toast.makeText(this, R.string.logo_updated, Toast.LENGTH_SHORT).show();
    }

    private void removeLogo() {
        QrLogos.delete(this);
        QrConfig.requestUpdate(this);
        refreshLogoUi();
        updateInfo();
        Toast.makeText(this, R.string.logo_removed, Toast.LENGTH_SHORT).show();
    }

    private void refreshLogoUi() {
        boolean hasLogo = QrConfig.hasLogo(this);
        logoStatus.setText(hasLogo ? R.string.logo_custom : R.string.logo_none);
        removeLogoButton.setEnabled(hasLogo);
        removeLogoButton.setAlpha(hasLogo ? 1f : 0.4f);
    }

    private void updateInfo() {
        String value = valueEdit.getText().toString();
        if (value.isEmpty()) {
            infoText.setText(R.string.qr_info_empty);
            return;
        }
        boolean hasLogo = QrConfig.hasLogo(this);
        try {
            QrEncoder.Encoded encoded = QrEncoder.encode(value, hasLogo);
            QrGeometry geometry = QrGeometry.compute(
                    QrConfig.displayCanvasPx(this), encoded.modules);
            if (!geometry.fits()) {
                infoText.setText(R.string.qr_info_too_dense);
            } else if (geometry.modulePx < 4) {
                infoText.setText(getString(
                        R.string.qr_info_dense, encoded.modules, geometry.modulePx));
            } else {
                infoText.setText(getString(
                        R.string.qr_info, encoded.modules, geometry.modulePx));
            }
        } catch (WriterException e) {
            infoText.setText(hasLogo
                    ? R.string.qr_info_error_logo
                    : R.string.qr_info_error);
        } catch (IllegalArgumentException e) {
            infoText.setText(R.string.qr_info_too_dense);
        }
    }
}
