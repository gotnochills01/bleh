package com.example.mahila.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.widget.ImageView;

import com.example.mahila.AppPreferences;
import com.example.mahila.R;

import java.io.File;

/** Loads the same per-user avatar source and botanical fallback across profile surfaces. */
public final class ProfileAvatar {
    private static final int MAX_DECODE_DIMENSION = 512;

    private ProfileAvatar() { }

    public static void bind(Context context, ImageView target, AppPreferences preferences,
                            String userEmail, int fallbackPaddingDp) {
        if (context == null || target == null) return;
        target.setImageTintList(null);
        target.setScaleType(ImageView.ScaleType.CENTER_CROP);

        String path = preferences == null ? "" : preferences.getProfileImagePath(userEmail);
        Bitmap bitmap = decodeSafely(path);
        if (bitmap != null) {
            target.setPadding(0, 0, 0, 0);
            target.setImageBitmap(bitmap);
            return;
        }

        int padding = Math.round(fallbackPaddingDp * context.getResources().getDisplayMetrics().density);
        target.setPadding(padding, padding, padding, padding);
        target.setImageResource(R.drawable.ic_scrapbook_daisy);
    }

    private static Bitmap decodeSafely(String path) {
        if (path == null || path.trim().isEmpty()) return null;
        File file = new File(path);
        if (!file.isFile() || !file.canRead()) return null;

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > MAX_DECODE_DIMENSION
                || bounds.outHeight / options.inSampleSize > MAX_DECODE_DIMENSION) {
            options.inSampleSize *= 2;
        }
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        try {
            return BitmapFactory.decodeFile(path, options);
        } catch (OutOfMemoryError | RuntimeException ignored) {
            return null;
        }
    }
}
