cordova.define("lighttools-accessibility.LightTools", function(require, exports, module) {
/**
 * LightTools - Native Plugin JS Interface
 * Bridges JS ↔ Native Android AccessibilityService.
 *
 * Expose window.LightTools secara langsung (lebih reliable daripada clobbers).
 */

(function() {
    if (window.LightTools) return; // already defined

    var cordovaExec = cordova && cordova.require ? cordova.require('cordova/exec') : null;
    if (!cordovaExec && window.cordova && window.cordova.exec) {
        cordovaExec = window.cordova.exec;
    }

    function exec(action, args, success, error) {
        if (!cordovaExec) {
            if (error) error('Cordova exec not available');
            return;
        }
        cordovaExec(
            function(r) { if (success) success(r); },
            function(e) { if (error) error(e); },
            'LightToolsAccessibility',
            action,
            args || []
        );
    }

    var LightTools = {
        isAccessibilityEnabled: function() {
            return new Promise(function(resolve, reject) {
                exec('isAccessibilityEnabled', [], function(r) {
                    resolve(r === 1 || r === '1' || r === true);
                }, reject);
            });
        },
        openAccessibilitySettings: function() {
            return new Promise(function(resolve, reject) {
                exec('openAccessibilitySettings', [], resolve, reject);
            });
        },
        showBubble: function() {
            return new Promise(function(resolve, reject) {
                exec('showBubble', [], resolve, reject);
            });
        },
        hideBubble: function() {
            return new Promise(function(resolve, reject) {
                exec('hideBubble', [], resolve, reject);
            });
        },
        updateBubbleConfig: function(cfg) {
            return new Promise(function(resolve, reject) {
                exec('updateBubbleConfig', [cfg], resolve, reject);
            });
        },
        setEnabledFeatures: function(features) {
            return new Promise(function(resolve, reject) {
                exec('setEnabledFeatures', [features], resolve, reject);
            });
        }
    };

    // Expose globally
    window.LightTools = LightTools;

    // Also expose via module.exports for Cordova module system
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = LightTools;
    }
})();

});
