var exec = require('cordova/exec');

exports.open = function (type, success, error) {

    if (typeof success !== "function") {
        success = function () {console.log(8);};
    }

    if (typeof error !== "function") {
        error = function () {console.log(12);};
    }

    exec(success, error, "KscdMediaPicker", "open", [type]);
};