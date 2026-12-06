/**
 * LightTools Bridge - Native ↔ JS communication via window.AndroidBridge
 *
 * Pakai addJavascriptInterface (lebih reliable daripada cordova.exec).
 * Method native langsung dipanggil: window.AndroidBridge.methodName(args)
 *
 * Semua method native return String (untuk kompatibilitas JS).
 * Method yang butuh UI thread (openAccessibilitySettings, minimizeApp) jalan di background.
 */

(function() {
    if (window.LightTools) return;

    // Wait for AndroidBridge to be available (injected by MainActivity)
    function getBridge(maxRetries) {
        maxRetries = maxRetries || 20;
        return new Promise(function(resolve, reject) {
            var retries = 0;
            function check() {
                if (window.AndroidBridge) {
                    resolve(window.AndroidBridge);
                    return;
                }
                retries++;
                if (retries >= maxRetries) {
                    reject('AndroidBridge tidak tersedia setelah ' + retries + ' retries');
                    return;
                }
                setTimeout(check, 150);
            }
            check();
        });
    }

    var LightTools = {
        /**
         * Check if AndroidBridge native interface is ready.
         */
        isReady: function() {
            return new Promise(function(resolve) {
                getBridge(20).then(function() {
                    try {
                        var result = window.AndroidBridge.isReady();
                        resolve(result === '1' || result === 1);
                    } catch (e) {
                        resolve(false);
                    }
                }).catch(function() { resolve(false); });
            });
        },

        /**
         * Check if user has enabled our AccessibilityService.
         */
        isAccessibilityEnabled: function() {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        var result = bridge.isAccessibilityEnabled();
                        resolve(result === '1' || result === 1);
                    } catch (e) {
                        reject(e);
                    }
                }).catch(reject);
            });
        },

        /**
         * Open Android Settings > Accessibility.
         */
        openAccessibilitySettings: function() {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        bridge.openAccessibilitySettings();
                        resolve();
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        },

        /**
         * Show floating bubble overlay. App will auto-minimize.
         */
        showBubble: function() {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        var result = bridge.triggerOverlayBubble("show");
                        if (result && result.indexOf('error:') === 0) {
                            reject(result.substring(6).trim());
                        } else {
                            resolve(result);
                        }
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        },

        /**
         * Hide floating bubble.
         */
        hideBubble: function() {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        var result = bridge.triggerOverlayBubble("hide");
                        if (result && result.indexOf('error:') === 0) {
                            reject(result.substring(6).trim());
                        } else {
                            resolve(result);
                        }
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        },

        /**
         * Update bubble config.
         * @param {Object} cfg {shape, alpha, scale, edgeMargin, hitArea, autoHide, autoHideDelay}
         */
        updateBubbleConfig: function(cfg) {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        var result = bridge.updateBubbleConfig(JSON.stringify(cfg));
                        if (result && result.indexOf('error:') === 0) {
                            reject(result.substring(6).trim());
                        } else {
                            resolve(result);
                        }
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        },

        /**
         * Set which features appear in bubble menu.
         * @param {string[]} features ['translate','calculator','draw','gallery']
         */
        setEnabledFeatures: function(features) {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        var result = bridge.setEnabledFeatures(JSON.stringify(features));
                        if (result && result.indexOf('error:') === 0) {
                            reject(result.substring(6).trim());
                        } else {
                            resolve(result);
                        }
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        },

        /**
         * Move app to background (minimize).
         */
        minimizeApp: function() {
            return new Promise(function(resolve, reject) {
                getBridge().then(function(bridge) {
                    try {
                        bridge.minimizeApp();
                        resolve();
                    } catch (e) { reject(e); }
                }).catch(reject);
            });
        }
    };

    window.LightTools = LightTools;
    console.log('[LightTools Bridge] initialized. AndroidBridge available:', !!window.AndroidBridge);

    /**
     * Poll pending action from native (kalau ada scan/feature yang queued saat app start).
     * Dipanggil saat deviceready + tiap 1 detik selama 10 detik pertama.
     */
    function pollPendingAction() {
        if (!window.AndroidBridge || !AndroidBridge.getPendingAction) return;
        try {
            var result = AndroidBridge.getPendingAction();
            if (result && result !== 'null') {
                var action = JSON.parse(result);
                console.log('[LightTools Bridge] Pending action:', action);
                if (action.type === 'scan' && window.LightToolsBridge) {
                    LightToolsBridge._fireScannedText(action.text, action.target);
                } else if (action.type === 'feature' && window.LightToolsBridge) {
                    LightToolsBridge._fireOpenFeature(action.feature);
                }
            }
        } catch (e) {
            console.warn('[LightTools Bridge] pollPendingAction error:', e);
        }
    }

    // Poll setiap 500ms selama 30 detik (untuk tangkap action yang queued saat app start/resume)
    var pollCount = 0;
    var pollInterval = setInterval(function() {
        pollPendingAction();
        pollCount++;
        if (pollCount > 60) clearInterval(pollInterval); // 30 detik
    }, 500);

    // Juga poll saat app resume (visibility change)
    document.addEventListener('resume', function() {
        console.log('[LightTools Bridge] App resumed, polling pending action');
        pollPendingAction();
    });
    document.addEventListener('visibilitychange', function() {
        if (!document.hidden) {
            console.log('[LightTools Bridge] App visible, polling pending action');
            pollPendingAction();
        }
    });

    // Pre-warm: check if AndroidBridge ready
    LightTools.isReady().then(function(ready) {
        console.log('[LightTools Bridge] Native bridge ready:', ready);
        if (ready) pollPendingAction(); // poll immediately
    }).catch(function(e) {
        console.warn('[LightTools Bridge] Native bridge check failed:', e);
    });
})();
