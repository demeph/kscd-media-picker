package com.kafein.kscdmediapicker;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.util.Log;

import org.apache.cordova.*;
import org.json.JSONArray;

import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;

public class KscdMediaPicker extends CordovaPlugin {

    private static final int FILE_REQUEST_CODE = 1001;

    private CallbackContext callbackContext;
    private String requestedType = "all";
    private boolean callbackSent = false;

    @Override
    public boolean execute(String action, JSONArray args, CallbackContext callbackContext) {

        Log.d("KSCD", "execute() called with action: " + action);

        if ("open".equals(action)) {

            this.callbackContext = callbackContext;
            this.callbackSent = false;

            if (args.length() > 0) {
                requestedType = args.optString(0, "all");
            }

            cordova.getThreadPool().execute(new Runnable() {
                @Override
                public void run() {
                    openPicker();
                }
            });

            return true;
        }

        callbackContext.error("Invalid action");
        return false;
    }

    private void openPicker() {

        cordova.getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {

                Log.d("KSCD", "Launching picker");

                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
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

                cordova.setActivityResultCallback(KscdMediaPicker.this);
                cordova.startActivityForResult(KscdMediaPicker.this, intent, FILE_REQUEST_CODE);
            }
        });
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {

        Log.d("KSCD", "onActivityResult() called");
        Log.d("KSCD", "requestCode=" + requestCode);
        Log.d("KSCD", "resultCode=" + resultCode);

        // Vérifie que c'est bien notre requête
        if (requestCode != FILE_REQUEST_CODE) {
            Log.d("KSCD", "Ignoring unrelated requestCode");
            return;
        }

        // Protection anti double callback
        if (callbackSent) {
            Log.d("KSCD", "Duplicate callback prevented");
            return;
        }

        // Si data est null = utilisateur a annulé
        if (data == null) {
            Log.d("KSCD", "No data returned (cancel)");
            callbackSent = true;
            callbackContext.error("User cancelled");
            return;
        }

        JSONArray resultArray = new JSONArray();

        try {

            // Cas multi sélection
            if (data.getClipData() != null) {

                ClipData clipData = data.getClipData();
                int count = clipData.getItemCount();

                Log.d("KSCD", "Multiple files selected: " + count);

                for (int i = 0; i < count; i++) {
                    Uri uri = clipData.getItemAt(i).getUri();
                    String path = copyToCache(uri);
                    resultArray.put(path);
                }

            }
            // Cas sélection unique
            else if (data.getData() != null) {

                Uri uri = data.getData();
                Log.d("KSCD", "Single file selected");

                String path = copyToCache(uri);
                resultArray.put(path);
            }
            // Cas bizarre mais possible
            else {
                Log.d("KSCD", "No valid URI found");
                callbackSent = true;
                callbackContext.error("No file selected");
                return;
            }

            Log.d("KSCD", "Sending SUCCESS to JS");
            callbackSent = true;
            callbackContext.success(resultArray);

        } catch (Exception e) {

            Log.e("KSCD", "Exception: " + e.toString());
            callbackSent = true;
            callbackContext.error(e.toString());
        }
    }


    private String copyToCache(Uri uri) throws Exception {

        Log.d("KSCD", "Copying file to cache");

        InputStream inputStream = cordova.getActivity()
                .getContentResolver()
                .openInputStream(uri);

        if (inputStream == null) {
            throw new Exception("Unable to open input stream");
        }

        String fileName = getFileName(uri);
        File file = new File(cordova.getContext().getCacheDir(), fileName);

        FileOutputStream outputStream = new FileOutputStream(file);

        byte[] buffer = new byte[4096];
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

            try {
                if (cursor != null && cursor.moveToFirst()) {

                    int nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);

                    if (nameIndex >= 0) {
                        result = cursor.getString(nameIndex);
                    }
                }
            } finally {
                if (cursor != null) cursor.close();
            }
        }

        return result;
    }
}
