/* =====================================================
   Floating Zero 2 - Main script
   Boot sequence, desktop, taskbar, start menu
   ===================================================== */

(function() {
    'use strict';

    // ---- Boot sequence ----
    function boot() {
        // Update clock immediately
        updateClock();
        setInterval(updateClock, 1000);

        // Wire up desktop icons
        document.querySelectorAll('.desktop-icon').forEach(icon => {
            icon.addEventListener('click', () => {
                const appId = icon.dataset.app;
                openApp(appId);
            });
        });

        // Wire up start menu apps
        document.querySelectorAll('.start-app').forEach(app => {
            app.addEventListener('click', () => {
                const appId = app.dataset.app;
                openApp(appId);
                closeStartMenu();
            });
        });

        // Start button toggle
        const startBtn = document.getElementById('start-btn');
        startBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleStartMenu();
        });

        // Power button
        document.getElementById('start-power-btn').addEventListener('click', () => {
            if (navigator.app) {
                navigator.app.exitApp();
            } else {
                if (confirm('Tutup aplikasi?')) {
                    WindowManager.closeAll();
                    closeStartMenu();
                }
            }
        });

        // Click outside start menu closes it
        document.addEventListener('click', (e) => {
            const menu = document.getElementById('start-menu');
            const btn = document.getElementById('start-btn');
            if (!menu.classList.contains('hidden') &&
                !menu.contains(e.target) &&
                !btn.contains(e.target)) {
                closeStartMenu();
            }
        });

        // Prevent context menu (long-press on mobile)
        document.addEventListener('contextmenu', (e) => {
            if (!e.target.closest('input, textarea, [contenteditable]')) {
                e.preventDefault();
            }
        });

        // Fade out boot screen
        setTimeout(() => {
            const boot = document.getElementById('boot-screen');
            boot.classList.add('fade-out');
            setTimeout(() => {
                boot.remove();
                document.getElementById('desktop').classList.remove('hidden');
            }, 600);
        }, 1400);

        // ---- Taskbar Close Button ----
        // Shows when there's an active window; click to close it.
        setupTaskbarCloseButton();

        // ---- Taskbar Bubble Button ----
        // Quick-access floating bubble toggle.
        setupTaskbarBubbleButton();

        // ---- Taskbar Settings Button ----
        setupTaskbarSettingsButton();

        // ---- LightToolsBridge: handle scanned text from Accessibility Service ----
        setupScannedTextHandler();
    }

    function setupTaskbarBubbleButton() {
        const btn = document.getElementById('taskbar-bubble-btn');
        if (!btn) return;
        btn.addEventListener('click', async (e) => {
            e.stopPropagation();
            if (!window.LightTools) {
                notify('Plugin belum siap');
                return;
            }
            try {
                const enabled = await LightTools.isAccessibilityEnabled();
                if (!enabled) {
                    notify('Aktifkan accessibility dulu di Settings');
                    Apps.bubbleSettings.open();
                    return;
                }
                // Toggle: if bubble shown, hide; else show
                // We don't have a "isShown" query, so just show always
                await LightTools.showBubble();
                notify('Bubble ditampilkan');
            } catch (err) {
                notify('Gagal: ' + err);
                Apps.bubbleSettings.open();
            }
        });
    }

    function setupTaskbarSettingsButton() {
        const btn = document.getElementById('taskbar-settings-btn');
        if (!btn) return;
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            Apps.bubbleSettings.open();
        });
    }

    function setupScannedTextHandler() {
        if (!window.LightToolsBridge) return;
        LightToolsBridge.onScannedText((text, target) => {
            console.log('Scanned text received:', text.length, 'chars, target:', target);
            if (!text.trim()) {
                notify('Tidak ada teks terdeteksi');
                return;
            }
            if (target === 'translate') {
                // Open Translate app with scanned text
                Apps.translate.open();
                setTimeout(() => {
                    const trWin = WindowManager.get('translate');
                    if (!trWin) return;
                    const input = trWin.el.querySelector('#tr-input');
                    if (input) {
                        input.value = text;
                        // Auto-trigger translate
                        const goBtn = trWin.el.querySelector('#tr-go');
                        if (goBtn) goBtn.click();
                        notify('Teks di-scan → Translate');
                    }
                }, 600);
            } else {
                // Open Browser with scanned text as query (google_search or google_ai)
                Apps.browser.open();
                setTimeout(() => {
                    const browserWin = WindowManager.get('browser');
                    if (!browserWin) return;
                    const urlInput = browserWin.el.querySelector('.browser-url');
                    const goBtn = browserWin.el.querySelector('.browser-go');
                    if (urlInput && goBtn) {
                        urlInput.value = text;
                        const service = (target === 'google_ai')
                            ? { baseUrl: 'https://www.google.com/search?q=', extra: '&udm=50&igu=1' }
                            : { baseUrl: 'https://www.google.com/search?q=', extra: '&igu=1' };
                        const fullUrl = service.baseUrl + encodeURIComponent(text) + service.extra;
                        if (typeof Apps.browser._showFrameDirect === 'function') {
                            Apps.browser._showFrameDirect(fullUrl);
                        } else {
                            urlInput.value = fullUrl;
                            goBtn.click();
                        }
                        notify('Scan → ' + (target === 'google_ai' ? 'Google AI' : 'Google Search'));
                    }
                }, 600);
            }
        });

        LightToolsBridge.onOpenFeature((feature) => {
            console.log('Open feature:', feature);
            if (Apps[feature] && Apps[feature].open) {
                Apps[feature].open();
            }
        });
    }

    function setupTaskbarCloseButton() {
        const closeBtn = document.getElementById('taskbar-close-btn');
        if (!closeBtn) return;

        const updateVisibility = () => {
            const activeId = WindowManager.activeId();
            if (activeId) {
                closeBtn.classList.remove('hidden');
            } else {
                closeBtn.classList.add('hidden');
            }
        };

        // Show/hide based on window manager events
        WindowManager.on('focus', updateVisibility);
        WindowManager.on('close', updateVisibility);
        WindowManager.on('minimize', updateVisibility);

        // Click → close active window
        closeBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const activeId = WindowManager.activeId();
            if (activeId) {
                WindowManager.close(activeId);
            }
        });

        // Long-press → close ALL windows (bonus)
        let pressTimer = null;
        closeBtn.addEventListener('pointerdown', () => {
            pressTimer = setTimeout(() => {
                if (WindowManager.hasOpen()) {
                    if (confirm('Tutup semua jendela?')) {
                        WindowManager.closeAll();
                    }
                }
                pressTimer = null;
            }, 700);
        });
        closeBtn.addEventListener('pointerup', () => {
            if (pressTimer) {
                clearTimeout(pressTimer);
                pressTimer = null;
            }
        });
        closeBtn.addEventListener('pointerleave', () => {
            if (pressTimer) {
                clearTimeout(pressTimer);
                pressTimer = null;
            }
        });
    }

    function openApp(appId) {
        const app = window.AppRegistry[appId];
        if (!app) return;
        try {
            app.open();
        } catch (e) {
            console.error('Failed to open app', appId, e);
            notify('Gagal membuka ' + appId + ': ' + e.message);
        }
    }

    function toggleStartMenu() {
        const menu = document.getElementById('start-menu');
        const btn = document.getElementById('start-btn');
        if (menu.classList.contains('hidden')) {
            menu.classList.remove('hidden');
            btn.classList.add('active');
        } else {
            closeStartMenu();
        }
    }

    function closeStartMenu() {
        document.getElementById('start-menu').classList.add('hidden');
        document.getElementById('start-btn').classList.remove('active');
    }

    function updateClock() {
        const now = new Date();
        const time = now.toLocaleTimeString('id-ID', { hour: '2-digit', minute: '2-digit', hour12: false });
        const date = now.toLocaleDateString('id-ID', { day: '2-digit', month: '2-digit', year: 'numeric' });
        const tEl = document.getElementById('taskbar-time-text');
        const dEl = document.getElementById('taskbar-date-text');
        if (tEl) tEl.textContent = time;
        if (dEl) dEl.textContent = date;
    }

    // ---- Initialize when DOM is ready ----
    function init() {
        // Cordova: wait for deviceready; Browser: run immediately
        if (window.cordova) {
            document.addEventListener('deviceready', boot, false);
        } else {
            boot();
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
