/* =====================================================
   LightToolsBridge - Native ↔ JS communication
   ===================================================== */

window.LightToolsBridge = (function() {
    const listeners = {
        scannedText: [],
        openFeature: [],
    };

    return {
        onScannedText: function(cb) { listeners.scannedText.push(cb); },
        onOpenFeature: function(cb) { listeners.openFeature.push(cb); },

        // Called from MainActivity Java (native) via evaluateJavascript
        _fireScannedText: function(text, target) {
            listeners.scannedText.forEach(cb => {
                try { cb(text, target); } catch (e) { console.error(e); }
            });
        },

        _fireOpenFeature: function(feature) {
            listeners.openFeature.forEach(cb => {
                try { cb(feature); } catch (e) { console.error(e); }
            });
        },
    };
})();

/* =====================================================
   Apps.bubbleSettings - Settings window for bubble config
   ===================================================== */
Apps.bubbleSettings = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><circle cx="12" cy="12" r="9" fill="#22D3EE" opacity="0.9"/><circle cx="9" cy="9" r="2" fill="#fff" opacity="0.6"/></svg>',
    title: 'Pengaturan Bubble',

    STORAGE_KEY: 'lighttools_bubble_config',

    getConfig() {
        try {
            const c = JSON.parse(localStorage.getItem(this.STORAGE_KEY) || '{}');
            return Object.assign({
                shape: 0,
                alpha: 0.4,
                scale: 1.0,
                edgeMargin: 16,
                autoHide: true,
                autoHideDelay: 2000,
                customColor: 0,
                showLabels: false,
                menuSize: 24,
                menuOpacity: 100,
                frameBorderOpacity: 100,
                panelSize: 100,
                panelOpacity: 100,
                keyboardOpacity: 90,
                galleryPhotoCount: 12,
                enabledFeatures: ['google_search', 'google_ai', 'translate', 'gallery', 'camera'],
            }, c);
        } catch { return { shape: 0, alpha: 0.4, scale: 1.0, edgeMargin: 16, autoHide: true, autoHideDelay: 2000, customColor: 0, showLabels: false, menuSize: 24, menuOpacity: 100, frameBorderOpacity: 100, panelSize: 100, panelOpacity: 100, keyboardOpacity: 90, galleryPhotoCount: 12, enabledFeatures: ['google_search','google_ai','translate','gallery','camera'] }; }
    },

    saveConfig(c) {
        localStorage.setItem(this.STORAGE_KEY, JSON.stringify(c));
        // PENTING: Pastikan AndroidBridge tersedia, kalau tidak retry
        var sendToNative = function() {
            if (window.AndroidBridge && AndroidBridge.updateBubbleConfig) {
                console.log('[saveConfig] Sending to native:', JSON.stringify({scale: c.scale, alpha: c.alpha, edgeMargin: c.edgeMargin}));
                AndroidBridge.updateBubbleConfig(JSON.stringify({
                    shape: c.shape,
                    alpha: c.alpha,
                    scale: c.scale,
                    edgeMargin: c.edgeMargin,
                    autoHide: c.autoHide,
                    autoHideDelay: c.autoHideDelay,
                    customColor: c.customColor || 0,
                    showLabels: c.showLabels || false,
                    menuSize: c.menuSize || 24,
                    menuOpacity: c.menuOpacity != null ? c.menuOpacity : 100,
                    frameBorderOpacity: c.frameBorderOpacity != null ? c.frameBorderOpacity : 100,
                    panelSize: c.panelSize || 100,
                    panelOpacity: c.panelOpacity != null ? c.panelOpacity : 100,
                    keyboardOpacity: c.keyboardOpacity != null ? c.keyboardOpacity : 90,
                    galleryPhotoCount: c.galleryPhotoCount != null ? c.galleryPhotoCount : 12,
                }));
                return true;
            }
            return false;
        };
        if (!sendToNative()) {
            // Retry 3x setiap 300ms
            var retries = 0;
            var interval = setInterval(function() {
                if (sendToNative() || retries >= 10) {
                    clearInterval(interval);
                }
                retries++;
            }, 300);
        }
        if (window.AndroidBridge && AndroidBridge.setEnabledFeatures) {
            AndroidBridge.setEnabledFeatures(JSON.stringify(c.enabledFeatures || []));
        }
        // Sync feature flags individually (5 fitur: search, ai, translate, gallery, camera)
        if (window.AndroidBridge && AndroidBridge.setFeatureEnabled) {
            ['google_search', 'google_ai', 'translate', 'gallery', 'camera'].forEach(f => {
                const enabled = (c.enabledFeatures || []).includes(f);
                try { AndroidBridge.setFeatureEnabled(f, enabled ? '1' : '0'); } catch(e) {}
            });
        }
    },

    open() {
        const cfg = this.getConfig();
        const content = `
            <div class="app-content bubble-settings">
                <div class="bs-scroll">
                    <div class="bs-section">
                        <div class="bs-section-title">Status Accessibility</div>
                        <div class="bs-status-row">
                            <div id="bs-a11y-status">Memeriksa...</div>
                            <button class="btn btn-primary" id="bs-enable-btn">Aktifkan</button>
                        </div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Kontrol Bubble</div>
                        <div class="bs-control-row">
                            <button class="btn btn-primary" id="bs-show-btn" style="flex:1">Tampilkan Bubble</button>
                            <button class="btn" id="bs-hide-btn" style="flex:1">Sembunyikan</button>
                        </div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Bentuk Bubble</div>
                        <div class="bs-shapes">
                            <div class="bs-shape ${cfg.shape===0?'active':''}" data-shape="0">
                                <div class="bs-shape-preview bs-shape-circle"></div>
                                <div>Lingkaran</div>
                            </div>
                            <div class="bs-shape ${cfg.shape===1?'active':''}" data-shape="1">
                                <div class="bs-shape-preview bs-shape-square"></div>
                                <div>Kotak</div>
                            </div>
                            <div class="bs-shape ${cfg.shape===2?'active':''}" data-shape="2">
                                <div class="bs-shape-preview bs-shape-rounded"></div>
                                <div>Bulat</div>
                            </div>
                            <div class="bs-shape ${cfg.shape===3?'active':''}" data-shape="3">
                                <div class="bs-shape-preview bs-shape-triangle"></div>
                                <div>Segitiga</div>
                            </div>
                        </div>
                    </div>

                    <div class="bs-section bs-section-accent">
                        <div class="bs-section-title bs-section-title-accent">Sesuaikan Warna</div>
                        <div class="bs-color-row">
                            <div id="bs-color-swatch" class="bs-color-swatch-accent" style="background:${cfg.customColor ? '#'+(cfg.customColor & 0xFFFFFF).toString(16).padStart(6,'0') : 'linear-gradient(135deg,#4FC3F7,#0277BD)'};"></div>
                            <span class="bs-color-val" id="bs-color-val">${cfg.customColor ? '#' + (cfg.customColor & 0xFFFFFF).toString(16).padStart(6,'0').toUpperCase() : 'Biru (default)'}</span>
                            <button class="btn bs-color-reset-accent" id="bs-color-reset" style="padding:6px 12px;font-size:11px;">Reset</button>
                        </div>
                        <div class="bs-color-palette" id="bs-color-palette">
                            <div class="bs-color-chip" data-color="0" title="Biru (default)">
                                <div class="bs-chip-inner" style="background:linear-gradient(135deg,#4FC3F7,#0277BD);"></div>
                            </div>
                            <div class="bs-color-chip" data-color="#22D3EE" title="Cyan"><div class="bs-chip-inner" style="background:#22D3EE;"></div></div>
                            <div class="bs-color-chip" data-color="#7C3AED" title="Purple"><div class="bs-chip-inner" style="background:#7C3AED;"></div></div>
                            <div class="bs-color-chip" data-color="#EC4899" title="Pink"><div class="bs-chip-inner" style="background:#EC4899;"></div></div>
                            <div class="bs-color-chip" data-color="#10B981" title="Green"><div class="bs-chip-inner" style="background:#10B981;"></div></div>
                            <div class="bs-color-chip" data-color="#F59E0B" title="Amber"><div class="bs-chip-inner" style="background:#F59E0B;"></div></div>
                            <div class="bs-color-chip" data-color="#EF4444" title="Red"><div class="bs-chip-inner" style="background:#EF4444;"></div></div>
                            <div class="bs-color-chip" data-color="#FFFFFF" title="White"><div class="bs-chip-inner" style="background:#FFFFFF;"></div></div>
                            <div class="bs-color-chip" data-color="#000000" title="Black"><div class="bs-chip-inner" style="background:#000000;"></div></div>
                            <div class="bs-color-chip" data-color="#1E293B" title="Slate"><div class="bs-chip-inner" style="background:#1E293B;"></div></div>
                            <div class="bs-color-chip" data-color="#8B5CF6" title="Violet"><div class="bs-chip-inner" style="background:#8B5CF6;"></div></div>
                            <div class="bs-color-chip" data-color="#06B6D4" title="Sky"><div class="bs-chip-inner" style="background:#06B6D4;"></div></div>
                        </div>
                        <div class="bs-color-hsl-row">
                            <label class="bs-hsl-label">H</label>
                            <input type="range" min="0" max="360" value="0" id="bs-color-hue" class="bs-hsl-slider bs-hue-slider">
                        </div>
                        <div class="bs-color-hsl-row">
                            <label class="bs-hsl-label">S</label>
                            <input type="range" min="0" max="100" value="100" id="bs-color-sat" class="bs-hsl-slider bs-sat-slider">
                        </div>
                        <div class="bs-color-hsl-row">
                            <label class="bs-hsl-label">L</label>
                            <input type="range" min="0" max="100" value="50" id="bs-color-light" class="bs-hsl-slider bs-light-slider">
                        </div>
                        <div class="bs-hint">Pilih warna dari palet atau atur via slider HSL. Bubble default gradient biru (#4FC3F7 → #0277BD).</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Transparansi</div>
                        <div class="bs-slider-row">
                            <input type="range" min="0" max="100" value="${Math.round(cfg.alpha*100)}" id="bs-alpha" class="bs-slider">
                            <span class="bs-slider-val" id="bs-alpha-val">${Math.round(cfg.alpha*100)}%</span>
                        </div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Skala Ukuran</div>
                        <div class="bs-slider-row">
                            <input type="range" min="45" max="80" value="${Math.round(cfg.scale*100)}" id="bs-scale" class="bs-slider">
                            <span class="bs-slider-val" id="bs-scale-val">${Math.round(cfg.scale*100)}%</span>
                        </div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Ukuran Menu</div>
                        <div class="bs-slider-row">
                            <input type="range" min="10" max="30" value="${cfg.menuSize != null ? cfg.menuSize : 24}" id="bs-menu-size" class="bs-slider">
                            <span class="bs-slider-val" id="bs-menu-size-val">${cfg.menuSize != null ? cfg.menuSize : 24}dp</span>
                        </div>
                        <div class="bs-hint">Atur ukuran ikon menu (Search, AI, Translate, Gallery, Camera) di dock bubble (10-30dp)</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Transparansi Menu</div>
                        <div class="bs-slider-row">
                            <input type="range" min="0" max="100" value="${cfg.menuOpacity != null ? cfg.menuOpacity : 100}" id="bs-menu-opacity" class="bs-slider">
                            <span class="bs-slider-val" id="bs-menu-opacity-val">${cfg.menuOpacity != null ? cfg.menuOpacity : 100}%</span>
                        </div>
                        <div class="bs-hint">Atur transparansi SEMUA elemen menu dock (background + text) kecuali ikon. 0% = hanya ikon melayang, 100% = full opaque.</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Transparansi Bingkai</div>
                        <div class="bs-slider-row">
                            <input type="range" min="20" max="100" value="${cfg.frameBorderOpacity != null ? cfg.frameBorderOpacity : 100}" id="bs-frame-border-opacity" class="bs-slider">
                            <span class="bs-slider-val" id="bs-frame-border-opacity-val">${cfg.frameBorderOpacity != null ? cfg.frameBorderOpacity : 100}%</span>
                        </div>
                        <div class="bs-hint">Atur transparansi border biru + tombol ✓/✗ di bingkai scan (20-100%). Dalam bingkai selalu transparan.</div>
                    </div>

                    <!-- v13: Section "Tampilan Menu" (Tampilkan nama fitur di menu) DIHAPUS
                         sesuai permintaan user — menu bubble selalu ikon saja. -->
                    <div class="bs-section">
                        <div class="bs-section-title">Ukuran Panel</div>
                        <div class="bs-slider-row">
                            <input type="range" min="60" max="100" value="${cfg.panelSize}" id="bs-panel-size" class="bs-slider">
                            <span class="bs-slider-val" id="bs-panel-size-val">${cfg.panelSize}%</span>
                        </div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Transparansi Panel</div>
                        <div class="bs-slider-row">
                            <input type="range" min="20" max="100" value="${cfg.panelOpacity != null ? cfg.panelOpacity : 100}" id="bs-panel-opacity" class="bs-slider">
                            <span class="bs-slider-val" id="bs-panel-opacity-val">${cfg.panelOpacity != null ? cfg.panelOpacity : 100}%</span>
                        </div>
                        <div class="bs-hint">Atur transparansi panel dan konten Google di dalamnya (20-100%)</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Transparansi Keyboard</div>
                        <div class="bs-slider-row">
                            <input type="range" min="0" max="100" value="${cfg.keyboardOpacity != null ? cfg.keyboardOpacity : 90}" id="bs-kb-opacity" class="bs-slider">
                            <span class="bs-slider-val" id="bs-kb-opacity-val">${cfg.keyboardOpacity != null ? cfg.keyboardOpacity : 90}%</span>
                        </div>
                        <div class="bs-hint">Atur transparansi panel keyboard custom di fitur Google Search, Google AI, Google Translate, dan Camera (0-100%). 0% = keyboard tidak terlihat.</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Jarak Tepi (dp)</div>
                        <div class="bs-slider-row">
                            <input type="range" min="-20" max="0" value="${cfg.edgeMargin}" id="bs-margin" class="bs-slider">
                            <span class="bs-slider-val" id="bs-margin-val">${cfg.edgeMargin}</span>
                        </div>
                        <div class="bs-hint">Atur jarak bubble dari tepi layar (-20 sampai 0 dp). Nilai negatif = bubble keluar layar.</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Fitur di Menu Bubble</div>
                        <div class="bs-feature-toggles">
                            ${this.renderFeatureToggle('google_search', 'Google Search', cfg.enabledFeatures, this.featureIcons.google_search)}
                            ${this.renderFeatureToggle('google_ai', 'Google AI Mode', cfg.enabledFeatures, this.featureIcons.google_ai)}
                            ${this.renderFeatureToggle('translate', 'Translate', cfg.enabledFeatures, this.featureIcons.translate)}
                            ${this.renderFeatureToggle('gallery', 'Gallery', cfg.enabledFeatures, this.featureIcons.gallery)}
                            ${this.renderFeatureToggle('camera', 'Camera', cfg.enabledFeatures, this.featureIcons.camera)}
                        </div>
                        <div class="bs-hint">Centang fitur yang ingin tampil di menu bubble (5 fitur). Camera perlu izin Kamera di Pengaturan.</div>
                    </div>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'bubbleSettings',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(380, window.innerWidth - 16),
            height: Math.min(560, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body),
        });
    },

    // Ikon SVG untuk tiap fitur — match dengan vector drawable di accessibility
    // (ic_menu_search, ic_menu_ai, ic_menu_translate, ic_menu_gallery)
    featureIcons: {
        google_search: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#22D3EE" d="M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z"/></svg>',
        google_ai: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#7C3AED" d="M12,2l1.8,5.2L19,9l-5.2,1.8L12,16l-1.8,-5.2L5,9l5.2,-1.8L12,2zM18,14l0.9,2.6L21.5,17.5l-2.6,0.9L18,21l-0.9,-2.6L14.5,17.5l2.6,-0.9L18,14zM6,14l0.7,2L8.5,16.7l-1.8,0.7L6,19.2l-0.7,-1.8L3.5,16.7l1.8,-0.7L6,14z"/></svg>',
        translate: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#10B981" d="M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM18.92,8h-2.95c-0.32,-1.25 -0.78,-2.45 -1.38,-3.56 1.84,0.63 3.37,1.91 4.33,3.56zM12,4.04c0.83,1.2 1.48,2.53 1.91,3.96h-3.82c0.43,-1.43 1.08,-2.76 1.91,-3.96zM4.26,14C4.1,13.36 4,12.69 4,12s0.1,-1.36 0.26,-2h3.38c-0.08,0.66 -0.14,1.32 -0.14,2s0.06,1.34 0.14,2H4.26zM5.08,16h2.95c0.32,1.25 0.78,2.45 1.38,3.56 -1.84,-0.63 -3.37,-1.9 -4.33,-3.56zM8.03,8H5.08c0.96,-1.66 2.49,-2.93 4.33,-3.56C8.81,5.55 8.35,6.75 8.03,8zM12,19.96c-0.83,-1.2 -1.48,-2.53 -1.91,-3.96h3.82c-0.43,1.43 -1.08,2.76 -1.91,3.96zM14.34,14H9.66c-0.09,-0.66 -0.16,-1.32 -0.16,-2s0.07,-1.35 0.16,-2h4.68c0.09,0.65 0.16,1.32 0.16,2s-0.07,1.34 -0.16,2zM14.69,19.56c0.6,-1.11 1.06,-2.31 1.38,-3.56h2.95c-0.96,1.65 -2.49,2.93 -4.33,3.56zM16.36,14c0.08,-0.66 0.14,-1.32 0.14,-2s-0.06,-1.34 -0.14,-2h3.38c0.16,0.64 0.26,1.31 0.26,2s-0.1,1.36 -0.26,2h-3.38z"/></svg>',
        gallery: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#06B6D4" d="M21,19V5c0,-1.1 -0.9,-2 -2,-2H5c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2zM8.5,13.5l2.5,3.01L14.5,12l4.5,6H5l3.5,-4.5z"/></svg>',
        camera: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#F59E0B" d="M12,12m-3.2,0a3.2,3.2 0,1 1,6.4 0a3.2,3.2 0,1 1,-6.4 0"/><path fill="#F59E0B" d="M9,2L7.17,4L4,4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2L22,6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2L9,2zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z"/></svg>',
    },

    renderFeatureToggle(id, label, enabled, iconSvg) {
        const isOn = enabled.includes(id);
        const icon = iconSvg || '';
        return `
            <div class="bs-feature-toggle" data-feature="${id}">
                <span class="bs-feature-label">
                    <span class="bs-feature-icon">${icon}</span>
                    <span>${label}</span>
                </span>
                <label class="bs-toggle">
                    <input type="checkbox" data-feature-cb="${id}" ${isOn?'checked':''}>
                    <span class="bs-toggle-slider"></span>
                </label>
            </div>
        `;
    },

    init(body) {
        let cfg = this.getConfig();

        // Check accessibility status (with retry for deviceready)
        const statusEl = body.querySelector('#bs-a11y-status');
        const enableBtn = body.querySelector('#bs-enable-btn');

        const checkStatus = async function(retries) {
            retries = retries || 0;
            // Wait for window.LightTools to be available (deviceready)
            if (!window.LightTools) {
                if (retries < 15) {
                    statusEl.innerHTML = '<span style="color:#22D3EE">Memuat plugin... (' + retries + ')</span>';
                    setTimeout(function() { checkStatus(retries + 1); }, 300);
                    return;
                }
                statusEl.innerHTML = '<span style="color:#E81123">✗ Plugin tidak ter-load</span><br><small>Coba tutup dan buka app lagi</small>';
                enableBtn.disabled = true;
                return;
            }
            if (!LightTools.isReady()) {
                if (retries < 15) {
                    statusEl.innerHTML = '<span style="color:#22D3EE">Menunggu Cordova... (' + retries + ')</span>';
                    setTimeout(function() { checkStatus(retries + 1); }, 300);
                    return;
                }
                statusEl.innerHTML = '<span style="color:#E81123">✗ Cordova belum ready</span>';
                return;
            }
            try {
                statusEl.innerHTML = '<span style="color:#22D3EE">⏳ Memeriksa status...</span>';
                const enabled = await LightTools.isAccessibilityEnabled();
                if (enabled) {
                    statusEl.innerHTML = '<span style="color:#10B981">✓ Aktif</span>';
                    enableBtn.textContent = 'Buka Pengaturan';
                } else {
                    statusEl.innerHTML = '<span style="color:#F59E0B">⚠ Belum aktif</span>';
                    enableBtn.textContent = 'Aktifkan Sekarang';
                    // AUTO-OPEN settings kalau belum enabled (sesuai permintaan user)
                    // Hanya auto-open pertama kali, bukan tiap retry
                    if (retries === 0) {
                        setTimeout(function() {
                            try { LightTools.openAccessibilitySettings(); } catch (e) {}
                        }, 1000);
                    }
                }
            } catch (e) {
                statusEl.innerHTML = '<span style="color:#E81123">✗ Error: ' + e + '</span>';
            }
        }
        checkStatus();

        // Enable button → open accessibility settings
        body.querySelector('#bs-enable-btn').addEventListener('click', () => {
            if (window.LightTools) LightTools.openAccessibilitySettings();
            setTimeout(checkStatus, 1500);
        });

        // Show/Hide bubble
        body.querySelector('#bs-show-btn').addEventListener('click', async () => {
            if (!window.LightTools) { notify('Plugin belum siap'); return; }
            const showBtn = body.querySelector('#bs-show-btn');
            showBtn.textContent = 'Memuat...';
            showBtn.disabled = true;
            try {
                // Cek accessibility dulu
                const enabled = await LightTools.isAccessibilityEnabled();
                if (!enabled) {
                    notify('Accessibility belum aktif. Membuka settings...');
                    await LightTools.openAccessibilitySettings();
                    showBtn.textContent = 'Tampilkan Bubble';
                    showBtn.disabled = false;
                    return;
                }
                await LightTools.showBubble();
                notify('✓ Bubble ditampilkan! Tekan Home untuk lihat.');
                // JANGAN auto-minimize — biar settings tidak crash
                // User bisa tekan Home manual untuk lihat bubble di layar utama
            } catch (e) {
                notify('✗ Gagal: ' + e);
                console.error('showBubble error:', e);
            } finally {
                showBtn.textContent = 'Tampilkan Bubble';
                showBtn.disabled = false;
            }
        });
        body.querySelector('#bs-hide-btn').addEventListener('click', async () => {
            if (!window.LightTools) return;
            try { await LightTools.hideBubble(); notify('Bubble disembunyikan'); } catch (e) { notify('Gagal: ' + e); }
        });

        // Shape selection
        body.querySelectorAll('.bs-shape').forEach(el => {
            el.addEventListener('click', () => {
                body.querySelectorAll('.bs-shape').forEach(s => s.classList.remove('active'));
                el.classList.add('active');
                cfg.shape = parseInt(el.dataset.shape);
                this.saveConfig(cfg);
            });
        });

        // === v12.58: Custom color picker (own UI, NOT system <input type=color>) ===
        const colorSwatch = body.querySelector('#bs-color-swatch');
        const colorVal = body.querySelector('#bs-color-val');
        const colorReset = body.querySelector('#bs-color-reset');
        const colorPalette = body.querySelector('#bs-color-palette');
        const hueSlider = body.querySelector('#bs-color-hue');
        const satSlider = body.querySelector('#bs-color-sat');
        const lightSlider = body.querySelector('#bs-color-light');

        // Helpers: HSL <-> HEX
        const hslToHex = (h, s, l) => {
            s /= 100; l /= 100;
            const k = n => (n + h / 30) % 12;
            const a = s * Math.min(l, 1 - l);
            const f = n => l - a * Math.max(-1, Math.min(k(n) - 3, Math.min(9 - k(n), 1)));
            const toHex = x => Math.round(255 * x).toString(16).padStart(2, '0');
            return '#' + toHex(f(0)) + toHex(f(8)) + toHex(f(4));
        };
        const hexToHsl = (hex) => {
            const r = parseInt(hex.slice(1, 3), 16) / 255;
            const g = parseInt(hex.slice(3, 5), 16) / 255;
            const b = parseInt(hex.slice(5, 7), 16) / 255;
            const max = Math.max(r, g, b), min = Math.min(r, g, b);
            let h = 0, s = 0, l = (max + min) / 2;
            if (max !== min) {
                const d = max - min;
                s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
                if (max === r) h = ((g - b) / d + (g < b ? 6 : 0));
                else if (max === g) h = (b - r) / d + 2;
                else h = (r - g) / d + 4;
                h *= 60;
            }
            return [Math.round(h), Math.round(s * 100), Math.round(l * 100)];
        };

        const applyCustomColor = (hex) => {
            const rgb = parseInt(hex.substring(1), 16);
            cfg.customColor = 0xFF000000 | rgb;
            if (colorSwatch) colorSwatch.style.background = hex;
            if (colorVal) colorVal.textContent = hex.toUpperCase();
            // Sync HSL sliders to current hex
            const [h, s, l] = hexToHsl(hex);
            if (hueSlider) hueSlider.value = h;
            if (satSlider) satSlider.value = s;
            if (lightSlider) lightSlider.value = l;
            this.saveConfig(cfg);
        };

        const applyDefaultColor = () => {
            cfg.customColor = 0;
            if (colorSwatch) colorSwatch.style.background = 'linear-gradient(135deg,#4FC3F7,#0277BD)';
            if (colorVal) colorVal.textContent = 'Biru (default)';
            if (hueSlider) hueSlider.value = 200;
            if (satSlider) satSlider.value = 90;
            if (lightSlider) lightSlider.value = 50;
            this.saveConfig(cfg);
        };

        // Palette chips click → set custom color (or default if data-color="0")
        if (colorPalette) {
            colorPalette.querySelectorAll('.bs-color-chip').forEach(chip => {
                chip.addEventListener('click', () => {
                    const dc = chip.dataset.color;
                    if (dc === '0' || dc === '') {
                        applyDefaultColor();
                    } else {
                        applyCustomColor(dc);
                    }
                });
            });
        }

        // HSL sliders → live update custom color
        const onHslChange = () => {
            const h = parseInt(hueSlider.value);
            const s = parseInt(satSlider.value);
            const l = parseInt(lightSlider.value);
            const hex = hslToHex(h, s, l);
            applyCustomColor(hex);
        };
        if (hueSlider) hueSlider.addEventListener('input', onHslChange);
        if (satSlider) satSlider.addEventListener('input', onHslChange);
        if (lightSlider) lightSlider.addEventListener('input', onHslChange);

        // Init swatch + sliders with current value
        if (cfg.customColor) {
            const hex = '#' + (cfg.customColor & 0xFFFFFF).toString(16).padStart(6, '0');
            const [h, s, l] = hexToHsl(hex);
            if (hueSlider) hueSlider.value = h;
            if (satSlider) satSlider.value = s;
            if (lightSlider) lightSlider.value = l;
        } else {
            if (hueSlider) hueSlider.value = 200;
            if (satSlider) satSlider.value = 90;
            if (lightSlider) lightSlider.value = 50;
        }

        if (colorReset) {
            colorReset.addEventListener('click', () => {
                applyDefaultColor();
            });
        }

        // Sliders
        const bindSlider = (id, valId, key, fmt) => {
            const slider = body.querySelector(id);
            const val = body.querySelector(valId);
            slider.addEventListener('input', () => {
                const v = parseFloat(slider.value);
                cfg[key] = key === 'alpha' || key === 'scale' ? v / 100 : v;
                val.textContent = fmt(v);
                this.saveConfig(cfg);
            });
        };
        bindSlider('#bs-alpha', '#bs-alpha-val', 'alpha', v => v + '%');
        bindSlider('#bs-scale', '#bs-scale-val', 'scale', v => v + '%');
        bindSlider('#bs-margin', '#bs-margin-val', 'edgeMargin', v => v);
        bindSlider('#bs-menu-size', '#bs-menu-size-val', 'menuSize', v => v + 'dp');
        bindSlider('#bs-menu-opacity', '#bs-menu-opacity-val', 'menuOpacity', v => v + '%');
        bindSlider('#bs-frame-border-opacity', '#bs-frame-border-opacity-val', 'frameBorderOpacity', v => v + '%');
        bindSlider('#bs-panel-size', '#bs-panel-size-val', 'panelSize', v => v + '%');
        bindSlider('#bs-panel-opacity', '#bs-panel-opacity-val', 'panelOpacity', v => v + '%');
        bindSlider('#bs-kb-opacity', '#bs-kb-opacity-val', 'keyboardOpacity', v => v + '%');

        // v12.57: Gallery photo count slider dihapus dari Settings UI.
        // Panel Gallery sekarang load SEMUA foto di MediaStore (no limit).
        // Posisi gambar terakhir tetap diingat (persisted) saat panel ditutup.

        // v13: Handler toggle "Tampilkan nama fitur di menu" DIHAPUS —
        // setting tersebut sudah tidak ada di UI (menu selalu ikon saja).

        // Auto-hide DIHAPUS — tidak ada handler lagi

        // Feature toggles
        body.querySelectorAll('[data-feature-cb]').forEach(cb => {
            cb.addEventListener('change', () => {
                const f = cb.dataset.featureCb;
                if (cb.checked && !cfg.enabledFeatures.includes(f)) cfg.enabledFeatures.push(f);
                else if (!cb.checked) cfg.enabledFeatures = cfg.enabledFeatures.filter(x => x !== f);
                this.saveConfig(cfg);
            });
        });
    },
};

// Register bubbleSettings in AppRegistry so it can be opened from desktop icon & start menu
if (window.AppRegistry) {
    window.AppRegistry.bubbleSettings = Apps.bubbleSettings;
}

/* =====================================================
   Apps.scan - Scan icon: SETTING mode scan per-target
   Tiap target (Google Search / Google AI / Translate) punya mode sendiri.
   Hanya tempat setting. Frame scan di-trigger dari bubble menu.
   ===================================================== */
Apps.scan = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#10B981" d="M4,4h6v2H6v4H4V4M14,4h6v6h-2V6h-4V4M4,14h2v4h4v2H4V14M18,14h2v6h-6v-2h4V14M12,10a2,2 0 1,0 0,4a2,2 0 0,0 0,-4z"/></svg>',
    title: 'Scan Setting',

    open() {
        let modeSearch = 'text', modeAi = 'text', modeTranslate = 'text';
        if (window.AndroidBridge && AndroidBridge.getScanMode) {
            try {
                modeSearch = AndroidBridge.getScanMode('google_search') || 'text';
                modeAi = AndroidBridge.getScanMode('google_ai') || 'text';
                modeTranslate = AndroidBridge.getScanMode('translate') || 'text';
            } catch(e) {}
        }
        const content = `
            <div class="app-content scan-settings">
                <div class="bs-scroll">
                    <div class="bs-section">
                        <div class="bs-section-title">Mode Teks (OCR)</div>
                        <div class="bs-control-row">
                            <button class="btn btn-primary" data-scan-mode="text" data-scan-target="google_search" style="flex:1">Google Search</button>
                            <button class="btn btn-primary" data-scan-mode="text" data-scan-target="google_ai" style="flex:1">Google AI</button>
                            <button class="btn btn-primary" data-scan-mode="text" data-scan-target="translate" style="flex:1">Translate</button>
                        </div>
                        <div class="bs-hint" style="margin-top:16px;color:#FBBF24;font-size:11px;line-height:1.6;">⚠️ <strong>Mode Teks hanya membaca teks yang berupa tulisan asli di layar</strong> (teks yang bisa diseleksi/disalin langsung).<br><br>❌ Mode Teks <strong>TIDAK BISA</strong> menyalin teks yang ada di dalam <strong>foto/gambar</strong> (screenshot, gambar chat, meme, dsb.) dan <strong>PDF</strong>, karena teks di situ sudah menjadi bagian dari gambar, bukan tulisan asli.<br><br>📷 Untuk teks di dalam foto/gambar, gunakan <strong>Mode Gambar</strong> atau fitur Camera (Google Lens).</div>
                    </div>

                    <div class="bs-section">
                        <div class="bs-section-title">Mode Gambar (Screenshot)</div>
                        <div class="bs-control-row">
                            <button class="btn" data-scan-mode="image" data-scan-target="google_search" style="flex:1;background:#10B981;color:#fff;">Google Search</button>
                            <button class="btn" data-scan-mode="image" data-scan-target="google_ai" style="flex:1;background:#10B981;color:#fff;">Google AI</button>
                            <button class="btn" data-scan-mode="image" data-scan-target="translate" style="flex:1;background:#10B981;color:#fff;">Translate</button>
                        </div>
                        <div class="bs-hint" style="margin-top:16px;color:#60A5FA;font-size:11px;line-height:1.6;">📷 <strong>Cara kerja Mode Gambar:</strong> setelah kamu pilih salah satu tombol di atas dan tap ikon fitur di menu bubble, akan muncul <strong>bingkai scan</strong>. Sesuaikan bingkai sampai menutupi area yang ingin diambil, lalu tekan ✓. App akan <strong>memotret layar</strong> di dalam bingkai itu (screenshot), memotongnya persis sesuai area, dan mengirimnya sebagai <strong>gambar</strong> ke Google (Google Lens) di dalam panel — bukan sebagai teks.<br><br>✅ <strong>Kelebihan Mode Gambar:</strong> bisa membaca teks yang ada di dalam <strong>foto/gambar</strong> (screenshot chat, meme, poster, soal berupa gambar) dan <strong>PDF</strong> — hal yang tidak bisa dilakukan Mode Teks. Cocok juga untuk mencari barang dari fotonya, menerjemahkan tulisan di papan nama/menu, atau menanyakan gambar ke Google AI.<br><br>⚠️ <strong>Keterbatasan Mode Gambar:</strong><br>1. <strong>Tidak bisa dipakai di aplikasi ujian/CBT</strong> dan aplikasi perbankan, karena sistem keamanan <strong>FLAG_SECURE</strong> di aplikasi tersebut mencegah tangkap layar — hasilnya akan gagal/muncul error. Untuk keperluan ujian, gunakan <strong>Mode Teks</strong>.<br>2. Butuh <strong>Android 11 ke atas</strong> (fitur screenshot system baru tersedia di Android 11/API 30+).<br>3. Jangan scan terlalu cepat berturut-turut — sistem punya jeda minimum antar screenshot, kalau terlalu cepat akan muncul error "Terlalu cepat", tunggu sebentar lalu coba lagi.<br>4. Hasil pembacaan diproses oleh Google Lens, jadi <strong>akurasinya bergantung pada kualitas gambar</strong> — pastikan tulisan di dalam bingkai jelas, tidak blur, dan tidak terlalu kecil.<br><br>📚 <strong>Ringkasan:</strong> teks asli di layar → cukup pakai Mode Teks. Teks di dalam foto/gambar/PDF → pakai Mode Gambar (atau fitur Camera). Aplikasi ujian/CBT → wajib Mode Teks.</div>
                    </div>
                </div>

                <!-- === FIX v12.44: Tombol Simpan === -->
                <!-- User pilih mode dulu (highlight kuning), tap Simpan buat commit -->
                <!-- semua perubahan sekalian. Setelah Simpan, user bisa langsung test. -->
                <div style="padding:12px 16px;border-top:1px solid rgba(255,255,255,0.1);background:rgba(0,0,0,0.2);">
                    <button id="scan-save-btn" class="btn" style="width:100%;padding:12px;font-size:14px;font-weight:600;background:#3B82F6;color:#fff;border:none;border-radius:8px;cursor:pointer;">
                        💾 Simpan Perubahan
                    </button>
                    <div id="scan-status" style="margin-top:8px;font-size:11px;color:#94A3B8;text-align:center;">
                        Pilih mode di atas, lalu tap Simpan
                    </div>
                </div>
            </div>
        `;
        const modes = { google_search: modeSearch, google_ai: modeAi, translate: modeTranslate };
        // pendingModes: perubahan yang BELUM di-save. User pilih mode dulu,
        // baru tap Simpan buat commit semua. Outline KUNING = saved, BIRU = pending.
        const pendingModes = {};
        return WindowManager.create({
            id: 'scan',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(420, window.innerWidth - 16),
            height: Math.min(520, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body, modes, pendingModes),
        });
    },

    init(body, modes, pendingModes) {
        // Highlight button yang sesuai mode aktif per-target (KUNING = saved)
        body.querySelectorAll('[data-scan-mode]').forEach(btn => {
            const target = btn.dataset.scanTarget;
            const mode = btn.dataset.scanMode;
            if (modes[target] === mode) {
                btn.style.outline = '3px solid #F59E0B';
                btn.style.outlineOffset = '2px';
            }
            btn.addEventListener('click', () => {
                this.selectMode(btn.dataset.scanMode, btn.dataset.scanTarget, body, modes, pendingModes);
            });
        });

        // Wire up tombol Simpan
        const saveBtn = body.querySelector('#scan-save-btn');
        if (saveBtn) {
            saveBtn.addEventListener('click', () => {
                this.saveAll(body, modes, pendingModes, saveBtn);
            });
        }
    },

    // === FIX v12.44: selectMode (preview, belum save) ===
    // User tap tombol mode → update pendingModes + visual highlight BIRU.
    // Belum commit ke native. User harus tap Simpan buat commit.
    selectMode(mode, target, body, modes, pendingModes) {
        // Cek apakah user pilih mode yang sama dengan yang sudah saved
        const savedMode = modes[target];
        if (mode === savedMode) {
            // Batal pending kalau ada (user balik ke mode saved)
            delete pendingModes[target];
        } else {
            pendingModes[target] = mode;
        }

        // Update visual: KUNING = saved mode, BIRU = pending mode
        body.querySelectorAll('[data-scan-target="' + target + '"]').forEach(b => {
            b.style.outline = '';
            b.style.outlineOffset = '';
            const bMode = b.dataset.scanMode;
            if (bMode === mode) {
                if (pendingModes[target]) {
                    // Pending (belum save) → BIRU
                    b.style.outline = '3px solid #3B82F6';
                } else {
                    // Saved → KUNING
                    b.style.outline = '3px solid #F59E0B';
                }
                b.style.outlineOffset = '2px';
            }
        });

        // Update status text + tombol Simpan
        const pendingCount = Object.keys(pendingModes).length;
        const statusEl = body.querySelector('#scan-status');
        const saveBtn = body.querySelector('#scan-save-btn');
        if (statusEl) {
            if (pendingCount === 0) {
                statusEl.textContent = 'Pilih mode di atas, lalu tap Simpan';
                statusEl.style.color = '#94A3B8';
            } else {
                const labels = [];
                for (const t in pendingModes) {
                    const lbl = t === 'google_search' ? 'Google Search' : (t === 'google_ai' ? 'Google AI' : 'Translate');
                    labels.push(lbl + ' → ' + (pendingModes[t] === 'image' ? 'Gambar' : 'Teks'));
                }
                statusEl.textContent = 'Pending: ' + labels.join(', ');
                statusEl.style.color = '#3B82F6';
            }
        }
        if (saveBtn) {
            saveBtn.disabled = pendingCount === 0;
            saveBtn.style.opacity = pendingCount === 0 ? '0.5' : '1';
            saveBtn.style.cursor = pendingCount === 0 ? 'not-allowed' : 'pointer';
        }
    },

    // === FIX v12.44: saveAll (commit semua pendingModes ke native) ===
    saveAll(body, modes, pendingModes, saveBtn) {
        if (!window.AndroidBridge || !AndroidBridge.setScanMode) {
            notify('Bridge belum siap');
            return;
        }
        const pendingCount = Object.keys(pendingModes).length;
        if (pendingCount === 0) {
            notify('Tidak ada perubahan untuk disimpan');
            return;
        }

        // Loading state di tombol Simpan
        const originalText = saveBtn.textContent;
        const originalDisabled = saveBtn.disabled;
        saveBtn.disabled = true;
        saveBtn.textContent = '⏳ Menyimpan...';
        saveBtn.style.opacity = '0.7';

        setTimeout(() => {
            let successCount = 0;
            let failedTarget = null;
            try {
                // Commit semua pendingModes ke native (file + prefs + broadcast)
                for (const target in pendingModes) {
                    const mode = pendingModes[target];
                    const result = AndroidBridge.setScanMode(target, mode);
                    if (result && result.startsWith('error')) {
                        failedTarget = target;
                        break;
                    }
                    modes[target] = mode;
                    successCount++;
                }

                if (failedTarget) {
                    notify('Gagal simpan: ' + failedTarget);
                } else {
                    // Clear pendingModes
                    Object.keys(pendingModes).forEach(k => delete pendingModes[k]);

                    // Update visual: semua jadi KUNING (saved)
                    body.querySelectorAll('[data-scan-mode]').forEach(b => {
                        b.style.outline = '';
                        b.style.outlineOffset = '';
                        const bTarget = b.dataset.scanTarget;
                        const bMode = b.dataset.scanMode;
                        if (modes[bTarget] === bMode) {
                            b.style.outline = '3px solid #F59E0B';
                            b.style.outlineOffset = '2px';
                        }
                    });

                    // Update status text
                    const statusEl = body.querySelector('#scan-status');
                    if (statusEl) {
                        statusEl.textContent = '✓ Tersimpan! ' + successCount + ' perubahan. Bisa langsung test scan.';
                        statusEl.style.color = '#10B981';
                    }

                    notify('✓ Tersimpan! ' + successCount + ' mode diubah. Langsung bisa di-test.');
                }
            } catch (e) {
                notify('Gagal: ' + e);
            } finally {
                // Restore tombol Simpan ALWAYS
                saveBtn.disabled = originalDisabled;
                saveBtn.textContent = originalText;
                saveBtn.style.opacity = '1';
            }
        }, 100);
    },
};

if (window.AppRegistry) {
    window.AppRegistry.scan = Apps.scan;
}
