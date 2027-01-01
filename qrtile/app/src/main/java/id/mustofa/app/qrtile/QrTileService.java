package id.mustofa.app.qrtile;

import android.content.ComponentName;
import android.graphics.Bitmap;

import androidx.wear.protolayout.ActionBuilders;
import androidx.wear.protolayout.ColorBuilders;
import androidx.wear.protolayout.DimensionBuilders;
import androidx.wear.protolayout.LayoutElementBuilders;
import androidx.wear.protolayout.ModifiersBuilders;
import androidx.wear.protolayout.ResourceBuilders;
import androidx.wear.protolayout.TimelineBuilders;
import androidx.wear.tiles.RequestBuilders;
import androidx.wear.tiles.TileBuilders;
import androidx.wear.tiles.TileService;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.zxing.WriterException;

/** Wear OS tile that shows one QR code, or a message when it is not ready. */
public class QrTileService extends TileService {

    private static final String IMAGE_ID = "qr";
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    @Override
    protected ListenableFuture<TileBuilders.Tile> onTileRequest(
            RequestBuilders.TileRequest requestParams) {
        return new ImmediateFuture<>(buildTile());
    }

    @Override
    protected ListenableFuture<ResourceBuilders.Resources> onTileResourcesRequest(
            RequestBuilders.ResourcesRequest requestParams) {
        return new ImmediateFuture<>(buildResources());
    }

    private TileBuilders.Tile buildTile() {
        String value = QrConfig.getValue(this);
        int canvasPx = QrConfig.displayCanvasPx(this);
        String version = QrConfig.version(this, canvasPx);
        LayoutElementBuilders.LayoutElement layout;

        if (value.isEmpty()) {
            layout = messageLayout(
                    getString(R.string.tile_empty_message),
                    QrEditorActivity.class);
        } else {
            boolean withLogo = QrConfig.hasLogo(this);
            try {
                QrEncoder.encode(value, withLogo);
                layout = qrLayout();
            } catch (WriterException | IllegalArgumentException e) {
                layout = messageLayout(
                        getString(R.string.tile_error_message),
                        QrEditorActivity.class);
            }
        }

        return new TileBuilders.Tile.Builder()
                .setResourcesVersion(version)
                .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
                .build();
    }

    private ResourceBuilders.Resources buildResources() {
        String value = QrConfig.getValue(this);
        int canvasPx = QrConfig.displayCanvasPx(this);
        String version = QrConfig.version(this, canvasPx);
        ResourceBuilders.Resources.Builder resources = new ResourceBuilders.Resources.Builder()
                .setVersion(version);

        if (value.isEmpty()) {
            return resources.build();
        }

        Bitmap logo = QrLogos.load(this);
        try {
            QrRenderer.Result result = QrRenderer.render(
                    value,
                    logo,
                    canvasPx,
                    Bitmap.Config.RGB_565,
                    QrRenderer.Style.GREEN_ON_BLACK);
            byte[] data = QrRenderer.toRgb565(result.bitmap);
            result.bitmap.recycle();
            resources.addIdToImageMapping(
                    IMAGE_ID,
                    new ResourceBuilders.ImageResource.Builder()
                            .setInlineResource(new ResourceBuilders.InlineImageResource.Builder()
                                    .setData(data)
                                    .setWidthPx(canvasPx)
                                    .setHeightPx(canvasPx)
                                    .setFormat(ResourceBuilders.IMAGE_FORMAT_RGB_565)
                                    .build())
                            .build());
        } catch (WriterException | IllegalArgumentException ignored) {
            // The tile layout shows the corresponding message instead of the image.
        } finally {
            if (logo != null) {
                logo.recycle();
            }
        }
        return resources.build();
    }

    private LayoutElementBuilders.LayoutElement qrLayout() {
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.expand())
                .setModifiers(clickableModifiers(QrDisplayActivity.class))
                .addContent(new LayoutElementBuilders.Image.Builder()
                        .setResourceId(IMAGE_ID)
                        .setWidth(DimensionBuilders.expand())
                        .setHeight(DimensionBuilders.expand())
                        .setContentScaleMode(LayoutElementBuilders.CONTENT_SCALE_MODE_FIT)
                        .build())
                .build();
    }

    private LayoutElementBuilders.LayoutElement messageLayout(
            String message,
            Class<?> targetActivity) {
        return new LayoutElementBuilders.Box.Builder()
                .setWidth(DimensionBuilders.expand())
                .setHeight(DimensionBuilders.expand())
                .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
                .setModifiers(clickableModifiers(targetActivity))
                .addContent(new LayoutElementBuilders.Text.Builder()
                        .setText(message)
                        .setMultilineAlignment(LayoutElementBuilders.TEXT_ALIGN_CENTER)
                        .setFontStyle(new LayoutElementBuilders.FontStyle.Builder()
                                .setColor(new ColorBuilders.ColorProp.Builder(WHITE).build())
                                .setSize(DimensionBuilders.sp(15f))
                                .setWeight(LayoutElementBuilders.FONT_WEIGHT_MEDIUM)
                                .build())
                        .build())
                .build();
    }

    private ModifiersBuilders.Modifiers clickableModifiers(Class<?> targetActivity) {
        return new ModifiersBuilders.Modifiers.Builder()
                .setBackground(new ModifiersBuilders.Background.Builder()
                        .setColor(new ColorBuilders.ColorProp.Builder(BLACK).build())
                        .build())
                .setClickable(new ModifiersBuilders.Clickable.Builder()
                        .setId("open")
                        .setOnClick(ActionBuilders.launchAction(
                                new ComponentName(this, targetActivity)))
                        .setVisualFeedbackEnabled(false)
                        .build())
                .build();
    }
}
