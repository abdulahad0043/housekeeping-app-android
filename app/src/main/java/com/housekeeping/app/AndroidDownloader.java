package com.housekeeping.app;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Bridges the web app's PDF-report download (which uses a blob: URL and an
 * <a download> click) to real native file saving.
 *
 * Android's WebView cannot save blob: URLs itself - there's no error, the
 * click just silently does nothing. The JS injected from MainActivity
 * intercepts that click, reads the blob as base64 in JS, and calls
 * saveBase64AsFile() here, which writes the PDF to the device's Downloads
 * folder and opens it.
 */
public class AndroidDownloader {

    private final Activity activity;

    public AndroidDownloader(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public void saveBase64AsFile(String base64Data, String fileName, String mimeType) {
        try {
            byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
            String finalMime = (mimeType == null || mimeType.isEmpty()) ? "application/pdf" : mimeType;

            Uri savedUri;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, finalMime);
                values.put(MediaStore.Downloads.IS_PENDING, 1);

                Uri collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI;
                savedUri = activity.getContentResolver().insert(collection, values);
                if (savedUri == null) throw new Exception("Could not create file in Downloads");

                try (OutputStream out = activity.getContentResolver().openOutputStream(savedUri)) {
                    out.write(bytes);
                }

                values.clear();
                values.put(MediaStore.Downloads.IS_PENDING, 0);
                activity.getContentResolver().update(savedUri, values, null, null);
            } else {
                File downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (!downloadsDir.exists()) downloadsDir.mkdirs();
                File file = new File(downloadsDir, fileName);
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(bytes);
                }
                savedUri = androidx.core.content.FileProvider.getUriForFile(
                    activity,
                    activity.getPackageName() + ".fileprovider",
                    file
                );
            }

            final Uri openUri = savedUri;
            final String openMime = finalMime;
            activity.runOnUiThread(() -> {
                Toast.makeText(activity, fileName + " downloaded", Toast.LENGTH_SHORT).show();
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW);
                    intent.setDataAndType(openUri, openMime);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    activity.startActivity(intent);
                } catch (Exception ignored) {
                    // No PDF viewer installed - file is still saved in Downloads, that's fine.
                }
            });
        } catch (Exception e) {
            activity.runOnUiThread(() ->
                Toast.makeText(activity, "Could not save file: " + e.getMessage(), Toast.LENGTH_LONG).show()
            );
        }
    }
}
