cordova.define('cordova/plugin_list', function(require, exports, module) {
  module.exports = [
    {
      "id": "cordova-plugin-inappbrowser.inappbrowser",
      "file": "plugins/cordova-plugin-inappbrowser/www/inappbrowser.js",
      "pluginId": "cordova-plugin-inappbrowser",
      "clobbers": [
        "cordova.InAppBrowser.open"
      ]
    },
    {
      "id": "lighttools-accessibility.LightTools",
      "file": "plugins/lighttools-accessibility/www/lighttools.js",
      "pluginId": "lighttools-accessibility",
      "clobbers": [
        "LightTools"
      ]
    }
  ];
  module.exports.metadata = {
    "cordova-plugin-inappbrowser": "7.0.0",
    "lighttools-accessibility": "1.0.0"
  };
});