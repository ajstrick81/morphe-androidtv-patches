package ajstrick81.morphe.extension.tvunplugged.slate;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Grid of scene tiles, centred over the slate: a picture of each scene with its name.
 * Left/Right and Up/Down move the highlight, OK picks, Back closes (keys are routed here by
 * {@link SlateController#onKey}).
 *
 * <p>The slate is a SurfaceView placed on top of the activity window, so views in
 * that window can't draw over it. The tiles live in their own Dialog window, which
 * sits above it. The dialog is not focusable, so remote keys keep going to the
 * activity, where SlateController handles them.
 */
final class ScenePicker {

    private static final String TAG = "MorpheYttvSlate";
    private static final int THUMB_W = 384;
    private static final int THUMB_H = 216;
    private static final int PER_ROW = 3;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** Thumbnails by asset path, made once per app run. */
    private static final Map<String, Bitmap> THUMBS = new HashMap<>();

    private static Dialog sDialog;
    private static final List<FrameLayout> sTiles = new ArrayList<>();
    private static final List<ImageView> sImages = new ArrayList<>();
    private static List<String> sPreviews = new ArrayList<>();
    private static int sSelected;

    private ScenePicker() {
    }

    static boolean isOpen() {
        return sDialog != null;
    }

    static int selected() {
        return sSelected;
    }

    static void open(final Activity activity, List<String> names, List<String> previews,
            int selected) {
        close();
        if (activity.isFinishing() || names.isEmpty()) {
            return;
        }
        sPreviews = new ArrayList<>(previews);
        sSelected = Math.max(0, Math.min(selected, names.size() - 1));
        sTiles.clear();
        sImages.clear();

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable panelBg = new GradientDrawable();
        panelBg.setCornerRadius(dp(activity, 16));
        panelBg.setColor(Color.parseColor("#E6101418"));
        panel.setBackground(panelBg);
        int pad = dp(activity, 20);
        panel.setPadding(pad, dp(activity, 14), pad, pad);

        TextView title = new TextView(activity);
        title.setText("CHOOSE A SCENE");
        title.setTextColor(Color.parseColor("#B8C2CC"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        title.setLetterSpacing(0.18f);
        title.setPadding(0, 0, 0, dp(activity, 6));
        panel.addView(title);

        // Grid: PER_ROW tiles to a row, each row centred (5 scenes -> 3 on top, 2 below).
        LinearLayout grid = new LinearLayout(activity);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gridLp.gravity = Gravity.CENTER_HORIZONTAL;
        panel.addView(grid, gridLp);
        LinearLayout row = null;

        for (int i = 0; i < names.size(); i++) {
            if (i % PER_ROW == 0) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                // Room for the highlighted tile's 8% growth so it isn't clipped.
                row.setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10),
                        dp(activity, 8));
                row.setClipChildren(false);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rowLp.gravity = Gravity.CENTER_HORIZONTAL;
                grid.addView(row, rowLp);
            }
            FrameLayout tile = new FrameLayout(activity);
            int border = dp(activity, 4);
            tile.setPadding(border, border, border, border);

            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);

            ImageView image = new ImageView(activity);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(Color.parseColor("#22282E"));
            Bitmap cached = THUMBS.get(previews.get(i));
            if (cached != null) {
                image.setImageBitmap(cached);
            }
            content.addView(image, new LinearLayout.LayoutParams(
                    dp(activity, 224), dp(activity, 126)));

            TextView label = new TextView(activity);
            label.setText(prettyName(names.get(i)));
            label.setTextColor(Color.WHITE);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(activity, 6), 0, dp(activity, 2));
            content.addView(label);

            tile.addView(content);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(activity, 8), 0, dp(activity, 8), 0);
            row.addView(tile, lp);
            sTiles.add(tile);
            sImages.add(image);
        }

        TextView hint = new TextView(activity);
        hint.setText("◀ ▶ ▲ ▼ move   ·   OK select   ·   Back close");
        hint.setTextColor(Color.parseColor("#8A949E"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setPadding(0, dp(activity, 6), 0, 0);
        panel.addView(hint);

        grid.setClipChildren(false);
        panel.setClipChildren(false);

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        dialog.setCancelable(false);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.CENTER);
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            // Not focusable: remote keys stay with the activity (SlateController.onKey).
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
            WindowManager.LayoutParams attrs = window.getAttributes();
            // Size to the panel; the default dialog theme can fill the screen.
            attrs.width = WindowManager.LayoutParams.WRAP_CONTENT;
            attrs.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.setAttributes(attrs);
        }
        try {
            dialog.show();
        } catch (RuntimeException e) {
            Log.w(TAG, "scene tiles failed to open", e);
            return;
        }
        sDialog = dialog;
        render();
        loadMissingThumbs(activity.getApplicationContext());
        Log.i(TAG, "scene tiles open");
    }

    static void move(int delta) {
        if (sTiles.isEmpty()) {
            return;
        }
        sSelected = (sSelected + delta + sTiles.size()) % sTiles.size();
        render();
    }

    /** Up/Down: jump a row, landing on the nearest tile of a shorter row. */
    static void moveRow(int delta) {
        int n = sTiles.size();
        if (n == 0) {
            return;
        }
        int rows = (n + PER_ROW - 1) / PER_ROW;
        int row = (sSelected / PER_ROW + delta + rows) % rows;
        sSelected = Math.min(row * PER_ROW + sSelected % PER_ROW, n - 1);
        render();
    }

    static void close() {
        Dialog dialog = sDialog;
        sDialog = null;
        sTiles.clear();
        sImages.clear();
        if (dialog != null) {
            try {
                dialog.dismiss();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private static void render() {
        for (int i = 0; i < sTiles.size(); i++) {
            FrameLayout tile = sTiles.get(i);
            boolean on = i == sSelected;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(tile.getContext(), 10));
            bg.setColor(on ? Color.WHITE : Color.TRANSPARENT);
            tile.setBackground(bg);
            tile.setScaleX(on ? 1.08f : 1f);
            tile.setScaleY(on ? 1.08f : 1f);
            tile.setAlpha(on ? 1f : 0.7f);
            // Dark text on the white highlight, white text elsewhere.
            LinearLayout content = (LinearLayout) tile.getChildAt(0);
            TextView label = (TextView) content.getChildAt(1);
            label.setTextColor(on ? Color.parseColor("#101418") : Color.WHITE);
        }
    }

    /** Grabs one frame per scene off the main thread, then fills in the tiles. */
    private static void loadMissingThumbs(final Context context) {
        final List<String> wanted = new ArrayList<>();
        for (String p : sPreviews) {
            if (!THUMBS.containsKey(p)) {
                wanted.add(p);
            }
        }
        if (wanted.isEmpty()) {
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                for (final String path : wanted) {
                    final Bitmap thumb = grabFrame(context, path);
                    if (thumb == null) {
                        continue;
                    }
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            THUMBS.put(path, thumb);
                            int i = sPreviews.indexOf(path);
                            if (sDialog != null && i >= 0 && i < sImages.size()) {
                                sImages.get(i).setImageBitmap(thumb);
                            }
                        }
                    });
                }
            }
        }, "MorpheYttvSlateThumbs").start();
    }

    private static Bitmap grabFrame(Context context, String assetPath) {
        MediaMetadataRetriever retriever = new MediaMetadataRetriever();
        try {
            AssetFileDescriptor fd = context.getAssets().openFd(assetPath);
            try {
                retriever.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(),
                        fd.getLength());
            } finally {
                fd.close();
            }
            Bitmap frame = retriever.getScaledFrameAtTime(500_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC, THUMB_W, THUMB_H);
            return frame;
        } catch (Exception e) {
            // A compressed asset can't be opened by descriptor; the tile keeps its
            // plain background and still works.
            Log.w(TAG, "no thumbnail for " + assetPath + ": " + e);
            return null;
        } finally {
            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }
    }

    /** "30_creek" -> "Creek"; underscores after the order prefix become spaces. */
    private static String prettyName(String name) {
        String s = name.replaceFirst("^\\d+_", "").replace('_', ' ');
        if (s.isEmpty()) {
            return name;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }
}
