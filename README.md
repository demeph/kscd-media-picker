# KSCD Media Picker (Cordova Android Plugin)

Custom Cordova plugin allowing secure selection of images and videos\
using Android Storage Access Framework (SAF).

Fully compatible with:

-   Android 13 / 14 / 15
-   targetSdk 35
-   Cordova Android 11+
-   Google Play Media Access policies

------------------------------------------------------------------------

## Why This Plugin Exists

Google Play restricts the use of:

-   READ_MEDIA_IMAGES
-   READ_MEDIA_VIDEO
-   READ_EXTERNAL_STORAGE

Unless strictly required.

This plugin:

-   Uses Android `ACTION_OPEN_DOCUMENT`
-   Requires explicit user selection
-   Does NOT request global storage permissions
-   Is fully compliant with Scoped Storage

------------------------------------------------------------------------

## Features

-   Select images
-   Select videos
-   Select both
-   Multi-selection support
-   Automatic copy to app cache
-   Duplicate callback protection
-   Thread-safe execution
-   No dangerous permissions

------------------------------------------------------------------------

## Installation

From your project root:

``` bash
cordova plugin add ./kafein-plugin/kscd-media-picker
```

Reinstall clean:

``` bash
cordova plugin rm kscd-media-picker
cordova clean
cordova plugin add ./kafein-plugin/kscd-media-picker
cordova build android
```

------------------------------------------------------------------------

## Usage

Wait for `deviceready` before calling.

### Select Images

``` javascript
window.KscdMediaPicker.open(
    "image",
    function(files) {
        console.log("Selected images:", files);
    },
    function(error) {
        console.log("Error:", error);
    }
);
```

### Select Videos

``` javascript
window.KscdMediaPicker.open("video", success, error);
```

### Select Images & Videos

``` javascript
window.KscdMediaPicker.open("all", success, error);
```

------------------------------------------------------------------------

## Return Value

Returns an array of absolute file paths:

    [
      "/data/user/0/com.example.app/cache/file1.jpg",
      "/data/user/0/com.example.app/cache/file2.jpg"
    ]

Files are copied into the application cache directory.

------------------------------------------------------------------------

## Multi-Selection

Enabled by default:

``` java
intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
```

Android system picker manages the UI.

------------------------------------------------------------------------

## Security

This plugin does NOT request:

-   READ_MEDIA_IMAGES
-   READ_MEDIA_VIDEO
-   READ_EXTERNAL_STORAGE

Compliant with Google Play API 33+ requirements.

------------------------------------------------------------------------

## Technical Workflow

1.  JavaScript calls `exec`
2.  Java launches `ACTION_OPEN_DOCUMENT`
3.  User selects files
4.  Files copied into cache
5.  Absolute file paths returned to JS

------------------------------------------------------------------------

## License

MIT License

------------------------------------------------------------------------

## Maintainer

Kafein Studio
