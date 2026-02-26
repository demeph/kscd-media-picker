package com.kafein.kscdmediapicker;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.os.Build;
import android.util.Log;
import android.media.MediaMetadataRetriever;

import org.apache.cordova.*;
import org.json.JSONArray;

import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class KscdMediaPicker extends CordovaPlugin {

    private static final int FILE_REQUEST_CODE = 1001;

    private CallbackContext callbackContext;
    private String requestedType = "all";
    private final AtomicBoolean callbackSent = new AtomicBoolean(false);

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) {

        if (!"open".equals(action)) {
            callbackContext.error("Invalid action");
            return false;
        }

        this.callbackContext = callbackContext;
        this.callbackSent.set(false);

        if (args.length() > 0) {
            requestedType = args.optString(0, "all");
        }

        cordova.getActivity().runOnUiThread(this::launchPicker);

        return true;
    }

    private void launchPicker() {

        Intent intent;

        // Android 13+ → Use Modern Photo Picker
        if (Build.VERSION.SDK_INT >= 33) {

            Log.d("KSCD", "Using Modern Photo Picker API");

            if ("video".equals(requestedType)) {
                intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
                intent.setType("video/*");
            } else if ("image".equals(requestedType)) {
                intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
                intent.setType("image/*");
            } else {
                intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
            }

            intent.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 50);

        }
        // Fallback Android 12 and below
        else {

            Log.d("KSCD", "Using ACTION_OPEN_DOCUMENT fallback");

            intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);

            if ("image".equals(requestedType)) {
                intent.setType("image/*");
            } else if ("video".equals(requestedType)) {
                intent.setType("video/*");
            } else {
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES,
                        new String[]{"image/*", "video/*"});
            }

            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }

        cordova.setActivityResultCallback(this);
        cordova.startActivityForResult(this, intent, FILE_REQUEST_CODE);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {

        if (requestCode != FILE_REQUEST_CODE) return;

        if (callbackSent.get()) return;

        // Ignore fake canceled callback
        if (resultCode == Activity.RESULT_CANCELED && data == null) {
            Log.d("KSCD", "Ignoring intermediate cancel callback");
            return;
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            sendError("User cancelled");
            return;
        }

        cordova.getThreadPool().execute(() -> handleResult(data));
    }

    private void handleResult(Intent data) {

        try {

            JSONArray results = new JSONArray();

            // Android 13 Photo Picker may return clipData OR single URI
            if (data.getClipData() != null) {

                ClipData clipData = data.getClipData();
                int count = clipData.getItemCount();

                for (int i = 0; i < count; i++) {
                    Uri uri = clipData.getItemAt(i).getUri();
                    results.put(processUri(uri));
                }

            } else if (data.getData() != null) {

                Uri uri = data.getData();
                results.put(processUri(uri));
            }

            sendSuccess(results);

        } catch (Exception e) {

            sendError(e.toString());
        }
    }

    private String processUri(Uri uri) throws Exception {

        String mime = cordova.getActivity()
                .getContentResolver()
                .getType(uri);

        if (mime != null) {
            if (mime.startsWith("video")) {

                long duration = getVideoDuration(uri);

                if (duration < 0) {
                    throw new Exception("Unable to read video duration");
                }

                long maxDuration = 120000; // 2 minutes

                if (duration > maxDuration) {

                    long seconds = duration / 1000;

                    throw new Exception(
                            "Video too long (" + seconds +
                                    " seconds). Maximum allowed is 120 seconds."
                    );
                }

                return uri.toString();
            }

            // 🔹 IMAGE
            if (mime.startsWith("image")) {

                return copyToCache(uri);
            }
        }

        // Fallback
        return uri.toString();
    }

    private String copyToCache(Uri uri) throws Exception {

        InputStream inputStream = cordova.getActivity()
                .getContentResolver()
                .openInputStream(uri);

        if (inputStream == null)
            throw new Exception("Cannot open input stream");

        String fileName = getFileName(uri);
        File file = new File(cordova.getContext().getCacheDir(), fileName);

        FileOutputStream outputStream = new FileOutputStream(file);

        byte[] buffer = new byte[8192];
        int length;

        while ((length = inputStream.read(buffer)) > 0) {
            outputStream.write(buffer, 0, length);
        }

        outputStream.close();
        inputStream.close();

        return file.getAbsolutePath();
    }

    private String getFileName(Uri uri) {

        String result = "file_" + System.currentTimeMillis();

        if ("content".equals(uri.getScheme())) {

            Cursor cursor = cordova.getActivity()
                    .getContentResolver()
                    .query(uri, null, null, null, null);

            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (nameIndex >= 0)
                            result = cursor.getString(nameIndex);
                    }
                } finally {
                    cursor.close();
                }
            }
        }

        return result;
    }

    private void sendSuccess(JSONArray data) {

        if (callbackSent.getAndSet(true)) return;

        PluginResult result =
                new PluginResult(PluginResult.Status.OK, data);

        result.setKeepCallback(false);
        callbackContext.sendPluginResult(result);
    }

    private void sendError(String message) {

        if (callbackSent.getAndSet(true)) return;

        PluginResult result =
                new PluginResult(PluginResult.Status.ERROR, message);

        result.setKeepCallback(false);
        callbackContext.sendPluginResult(result);
    }

    private long getVideoDuration(Uri uri) {

        try {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            retriever.setDataSource(cordova.getActivity(), uri);

            String durationStr = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION);

            retriever.release();

            if (durationStr == null) return -1;

            return Long.parseLong(durationStr);

        } catch (Exception e) {
            return -1;
        }
    }
}
