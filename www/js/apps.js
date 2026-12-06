/* =====================================================
   Floating Zero 2 - Apps (Browser, Translate, Gallery, Calculator, Draw)
   ===================================================== */

const Apps = {};

/* ---------- Shared helpers ---------- */
function notify(message, duration = 2500) {
    const container = document.getElementById('notifications');
    const notif = document.createElement('div');
    notif.className = 'notification';
    notif.textContent = message;
    container.appendChild(notif);
    setTimeout(() => {
        notif.classList.add('fade-out');
        setTimeout(() => notif.remove(), 300);
    }, duration);
}

function el(tag, attrs = {}, ...children) {
    const e = document.createElement(tag);
    for (const k in attrs) {
        if (k === 'class') e.className = attrs[k];
        else if (k === 'html') e.innerHTML = attrs[k];
        else if (k === 'text') e.textContent = attrs[k];
        else if (k === 'style') e.style.cssText = attrs[k];
        else if (k.startsWith('on') && typeof attrs[k] === 'function') {
            e.addEventListener(k.slice(2).toLowerCase(), attrs[k]);
        } else if (attrs[k] !== null && attrs[k] !== undefined) {
            e.setAttribute(k, attrs[k]);
        }
    }
    // Flatten children (handle arrays passed as single arg)
    const flat = children.flat();
    flat.forEach(c => {
        if (c == null) return;
        if (typeof c === 'string') e.appendChild(document.createTextNode(c));
        else if (c instanceof Node) e.appendChild(c);
        // ignore non-Node, non-string values
    });
    return e;
}

/* =====================================================
   APP 1: BROWSER
   ===================================================== */
Apps.browser = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><circle cx="12" cy="12" r="10" fill="#7C3AED"/><path d="M2 12h20M12 2a15 15 0 010 20M12 2a15 15 0 000 20" stroke="#22D3EE" stroke-width="1" fill="none"/></svg>',
    title: 'Browser',

    open() {
        const content = `
            <div class="app-content">
                <div class="browser-toolbar">
                    <button class="browser-btn" data-act="back" title="Kembali" disabled>
                        <svg viewBox="0 0 24 24" width="18" height="18"><path fill="currentColor" d="M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"/></svg>
                    </button>
                    <button class="browser-btn" data-act="forward" title="Maju" disabled>
                        <svg viewBox="0 0 24 24" width="18" height="18"><path fill="currentColor" d="M4 11h12.17l-5.59-5.59L12 4l8 8-8 8-1.42-1.41L16.17 13H4v-2z"/></svg>
                    </button>
                    <button class="browser-btn" data-act="reload" title="Muat ulang">
                        <svg viewBox="0 0 24 24" width="18" height="18"><path fill="currentColor" d="M17.65 6.35A7.958 7.958 0 0012 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08A5.99 5.99 0 0112 18c-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z"/></svg>
                    </button>
                    <button class="browser-btn" data-act="home" title="Beranda">
                        <svg viewBox="0 0 24 24" width="18" height="18"><path fill="currentColor" d="M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"/></svg>
                    </button>
                    <input type="text" class="browser-url" placeholder="Cari atau ketik URL" autocomplete="off">
                    <button class="browser-go">Buka</button>
                </div>
                <div class="browser-service-badge hidden"></div>
                <div class="browser-content">
                    <div class="browser-quick-links"></div>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'browser',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(420, window.innerWidth - 16),
            height: Math.min(560, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body),
        });
    },

    init(body) {
        const urlInput = body.querySelector('.browser-url');
        const goBtn = body.querySelector('.browser-go');
        const contentArea = body.querySelector('.browser-content');
        const backBtn = body.querySelector('[data-act="back"]');
        const fwdBtn = body.querySelector('[data-act="forward"]');
        const reloadBtn = body.querySelector('[data-act="reload"]');
        const homeBtn = body.querySelector('[data-act="home"]');
        const serviceBadge = body.querySelector('.browser-service-badge');

        const PROXY_URL = 'https://api.allorigins.win/raw?url=';
        // Sites known to send X-Frame-Options / CSP frame-ancestors
        const BLOCKING_DOMAINS = [
            'google.com', 'youtube.com', 'facebook.com', 'instagram.com',
            'twitter.com', 'x.com', 'github.com', 'gmail.com',
            'amazon.com', 'reddit.com', 'netflix.com',
            'openai.com', 'chatgpt.com', 'chat.z.ai',
        ];

        const history = [];
        let historyIndex = -1;
        let currentUrl = null;
        let currentLoadUrl = null;
        let loadingTimer = null;
        let activeSearchService = null; // Currently selected search service

        // Search services: clicking a bookmark focuses the URL bar;
        // user types their query, presses Enter, and we construct the URL.
        // - mode: 'iframe' → open in iframe inside floating window (Google, Google AI Mode)
        const quickLinks = [
            {
                name: 'Google Search',
                baseUrl: 'https://www.google.com/search?q=',
                extra: '&igu=1',
                color: '#4285F4',
                letter: '🔍',
                isSearch: true,
                mode: 'iframe',
                placeholder: 'Cari di Google...',
                queryHint: 'Ketik pencarian, lalu Enter',
            },
            {
                name: 'Google AI Mode',
                baseUrl: 'https://www.google.com/search?q=',
                extra: '&udm=50&igu=1',
                color: '#8B5CF6',
                letter: 'AI',
                isSearch: true,
                mode: 'iframe',
                placeholder: 'Tanya Google AI Mode...',
                queryHint: 'Ketik pertanyaan untuk AI, lalu Enter',
            },
        ];

        const shouldUseProxy = (url) => {
            try {
                const host = new URL(url).hostname;
                return BLOCKING_DOMAINS.some(d => host === d || host.endsWith('.' + d));
            } catch { return false; }
        };

        // Transform URL into something iframe-embeddable
        const getEmbeddableUrl = (url) => {
            // Google Search: add igu=1 (legacy bypass that still works)
            if (/^https?:\/\/(www\.|m\.)?google\.\w+\/search/.test(url)) {
                if (!/[?&]igu=1/.test(url)) {
                    url += (url.includes('?') ? '&' : '?') + 'igu=1';
                }
                return url;
            }
            // YouTube watch URL → embed URL (allowed by YouTube)
            const ytMatch = url.match(/^https?:\/\/(www\.|m\.)?youtube\.com\/watch\?v=([\w-]+)/);
            if (ytMatch) {
                return 'https://www.youtube.com/embed/' + ytMatch[2];
            }
            // YouTube short → embed
            const ytsMatch = url.match(/^https?:\/\/youtu\.be\/([\w-]+)/);
            if (ytsMatch) {
                return 'https://www.youtube.com/embed/' + ytsMatch[1];
            }
            // Known blocking sites → use proxy
            if (shouldUseProxy(url)) {
                return PROXY_URL + encodeURIComponent(url);
            }
            return url;
        };

        const normalizeUrl = (input) => {
            input = input.trim();
            if (!input) return null;
            const looksLikeUrl = /^[a-z]+:\/\//i.test(input) || (/\.[a-z]{2,}/i.test(input) && !/\s/.test(input));
            if (looksLikeUrl) {
                if (!/^[a-z]+:\/\//i.test(input)) {
                    return 'https://' + input;
                }
                return input;
            }
            return 'https://www.google.com/search?q=' + encodeURIComponent(input);
        };

        const getHost = (url) => {
            try {
                return new URL(url).hostname.replace(/^www\./, '');
            } catch { return url; }
        };

        const renderHome = () => {
            contentArea.innerHTML = '';
            const quick = el('div', { class: 'browser-quick-links' });

            if (history.length > 0) {
                const histTitle = el('div', { class: 'browser-quick-title', style: 'font-size:13px;margin-bottom:8px;' }, 'Baru Dikunjungi');
                const histList = el('div', { class: 'browser-history-list' });
                history.slice(-6).reverse().forEach(item => {
                    const row = el('div', { class: 'browser-history-item' });
                    const favicon = el('div', {
                        class: 'browser-history-favicon',
                        style: `background:${item.color || '#7C3AED'}`,
                    }, (item.label || item.url)[0].toUpperCase());
                    const info = el('div', { class: 'browser-history-info' });
                    info.appendChild(el('div', { class: 'browser-history-label' }, item.label || item.url));
                    info.appendChild(el('div', { class: 'browser-history-url' }, item.url.replace(/^https?:\/\//, '').split('/')[0]));
                    row.append(favicon, info);
                    row.addEventListener('click', () => navigate(item.url, false));
                    histList.appendChild(row);
                });
                quick.append(histTitle, histList);
            }

            const title = el('div', { class: 'browser-quick-title' }, 'Bookmarks');
            const grid = el('div', { class: 'browser-quick-grid' });
            quickLinks.forEach(link => {
                const item = el('div', { class: 'browser-quick-item' });
                const icon = el('div', {
                    class: 'browser-quick-icon',
                    style: `background:${link.color}`,
                }, link.letter);
                const name = el('div', { class: 'browser-quick-name' }, link.name);
                item.append(icon, name);
                item.addEventListener('click', () => {
                    if (link.isSearch) {
                        // Activate this search service: focus URL bar, user types query
                        setActiveSearchService(link);
                    } else {
                        clearActiveSearchService();
                        navigate(link.url);
                    }
                });
                grid.appendChild(item);
            });
            quick.append(title, grid);
            contentArea.appendChild(quick);
            urlInput.value = '';
            urlInput.placeholder = 'Cari atau ketik URL';
            clearActiveSearchService();
        };

        // Show a badge above content area indicating the active search service
        const setActiveSearchService = (service) => {
            activeSearchService = service;
            urlInput.value = '';
            urlInput.placeholder = service.placeholder;
            urlInput.focus();
            // Show badge
            serviceBadge.innerHTML = `
                <div class="service-badge-inner" style="background:${service.color}">
                    <span class="service-badge-letter">${service.letter}</span>
                    <span class="service-badge-name">${service.name}</span>
                    <button class="service-badge-close" title="Batal">×</button>
                </div>
                <div class="service-badge-hint">${service.queryHint}</div>
            `;
            serviceBadge.classList.remove('hidden');
            serviceBadge.querySelector('.service-badge-close').addEventListener('click', clearActiveSearchService);
        };

        const clearActiveSearchService = () => {
            activeSearchService = null;
            serviceBadge.classList.add('hidden');
            serviceBadge.innerHTML = '';
            urlInput.placeholder = 'Cari atau ketik URL';
        };

        // Open external service (ChatGPT, z.ai): try iframe, fallback to system browser
        // The URL contains ?q=QUERY so the service will auto-fill the message box
        const openExternalService = (url, serviceName, serviceColor, query) => {
            // Add to history
            history.splice(historyIndex + 1);
            history.push({
                url,
                label: serviceName + ': ' + (query.length > 30 ? query.substring(0, 30) + '...' : query),
                color: serviceColor,
            });
            historyIndex = history.length - 1;
            updateNavButtons();
            currentUrl = url;

            // Show "preparing" screen with auto-launch
            urlInput.value = url;
            contentArea.innerHTML = `
                <div class="browser-opening">
                    <div class="browser-opening-icon" style="background:${serviceColor};border-radius:50%;width:56px;height:56px;display:flex;align-items:center;justify-content:center;color:#fff;font-weight:600;font-size:22px;">
                        ${serviceName[0]}
                    </div>
                    <div class="browser-opening-title">Mempersiapkan ${serviceName}...</div>
                    <div class="browser-opening-url">${url}</div>
                    <div class="browser-opening-hint">
                        ${serviceName} memblokir tampilan di dalam app. Tombol di bawah akan membuka ${serviceName} di browser sistem — pesan Anda <b>"${query.length > 40 ? query.substring(0, 40) + '...' : query}"</b> sudah otomatis terisi di kolom chat.
                    </div>
                    <button class="btn btn-primary" id="browser-open-external">Buka ${serviceName} Sekarang</button>
                    <button class="btn" id="browser-back-home">Kembali ke Bookmarks</button>
                </div>
            `;
            const openBtn = contentArea.querySelector('#browser-open-external');
            const doOpen = () => {
                if (window.cordova && cordova.InAppBrowser) {
                    cordova.InAppBrowser.open(url, '_system');
                } else {
                    window.open(url, '_blank');
                }
            };
            openBtn.addEventListener('click', doOpen);
            contentArea.querySelector('#browser-back-home').addEventListener('click', renderHome);

            // Auto-launch after 1.2s so user has time to read
            setTimeout(() => {
                if (contentArea.querySelector('#browser-open-external')) {
                    doOpen();
                }
            }, 1200);
        };

        // Open URL in Chrome Custom Tab overlay (browser native dalam app).
        // Dipakai untuk ChatGPT & z.ai karena server mereka memblokir iframe.
        // Custom Tab muncul sebagai overlay fullscreen di atas Floating Zero 2 dengan:
        // - Toolbar warna match app (glass biru)
        // - Tombol X close untuk kembali ke app
        // - URL ?q=QUERY otomatis terisi di kolom chat service
        const openCustomTab = (url, service, query) => {
            // Add to history
            history.splice(historyIndex + 1);
            history.push({
                url,
                label: service.name + ': ' + (query.length > 30 ? query.substring(0, 30) + '...' : query),
                color: service.color,
            });
            historyIndex = history.length - 1;
            updateNavButtons();
            currentUrl = url;

            urlInput.value = url;

            // Show "preparing" screen with auto-launch
            const queryPreview = query.length > 50 ? query.substring(0, 50) + '...' : query;
            contentArea.innerHTML = `
                <div class="browser-opening">
                    <div class="browser-opening-icon" style="background:${service.color};border-radius:50%;width:56px;height:56px;display:flex;align-items:center;justify-content:center;color:#fff;font-weight:700;font-size:22px;">
                        ${service.letter}
                    </div>
                    <div class="browser-opening-title">Membuka ${service.name}...</div>
                    <div class="browser-opening-url">${url}</div>
                    <div class="browser-opening-hint">
                        ${service.name} akan terbuka sebagai overlay di atas app. Pesan Anda <b>"${queryPreview}"</b> sudah otomatis terisi di kolom chat ${service.name}. Tutup dengan tombol <b>×</b> untuk kembali ke sini.
                    </div>
                    <button class="btn btn-primary" id="browser-open-customtab">Buka ${service.name} Sekarang</button>
                    <button class="btn" id="browser-back-home">Kembali ke Bookmarks</button>
                </div>
            `;

            const doOpen = () => {
                if (window.cordova && cordova.InAppBrowser) {
                    // _blank = InAppBrowser overlay (Chrome Custom Tab di Android)
                    // Customize toolbar agar match tema glass biru app
                    const options = [
                        'location=no',           // hide URL bar
                        'hideurlbar=yes',
                        'hidenavigationbuttons=yes',
                        'toolbar=yes',           // show toolbar dengan tombol close
                        'toolbarcolor=#0a0e27',  // glass blue dark
                        'navigationbuttoncolor=#22D3EE',
                        'closebuttoncolor=#22D3EE',
                        'titlecolor=#F1F5F9',
                        'showtitle=yes',
                        'toolbartranslucent=yes',
                        'zoom=no',
                        'hardwareback=yes',
                        'clearcache=no',
                        'clearsessioncache=no',
                    ].join(',');
                    cordova.InAppBrowser.open(url, '_blank', options);
                } else {
                    // Browser preview fallback - buka tab baru
                    window.open(url, '_blank');
                }
            };

            contentArea.querySelector('#browser-open-customtab').addEventListener('click', doOpen);
            contentArea.querySelector('#browser-back-home').addEventListener('click', renderHome);

            // Auto-launch after 800ms (lebih cepat dari external karena ini overlay dalam app)
            setTimeout(() => {
                if (contentArea.querySelector('#browser-open-customtab')) {
                    doOpen();
                }
            }, 800);
        };

        const showLoading = (url) => {
            contentArea.innerHTML = `
                <div class="browser-loading">
                    <div class="browser-loading-spinner"></div>
                    <div class="browser-loading-text">Memuat ${getHost(url)}...</div>
                    <div class="browser-loading-hint">Tunggu sebentar</div>
                </div>
            `;
        };

        const showFrame = (url) => {
            const loadUrl = getEmbeddableUrl(url);
            currentUrl = url;
            currentLoadUrl = loadUrl;
            urlInput.value = url;

            showLoading(url);

            // Create iframe — wait, we need to keep loading overlay visible until iframe loads
            const loadingEl = contentArea.querySelector('.browser-loading');
            const frame = document.createElement('iframe');
            frame.className = 'browser-frame';
            frame.setAttribute('sandbox', 'allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox allow-modals');
            frame.setAttribute('referrerpolicy', 'no-referrer');
            frame.src = loadUrl;
            frame.style.display = 'none';
            contentArea.appendChild(frame);

            let loaded = false;
            const onLoad = () => {
                loaded = true;
                clearTimeout(loadingTimer);
                if (loadingEl && loadingEl.parentNode) {
                    loadingEl.remove();
                }
                frame.style.display = 'block';
            };
            frame.addEventListener('load', onLoad);

            // Timeout: if iframe hasn't fired load in 12s, show fallback
            clearTimeout(loadingTimer);
            loadingTimer = setTimeout(() => {
                if (!loaded) {
                    showFallback(url);
                }
            }, 12000);
        };

        const showFallback = (url) => {
            clearTimeout(loadingTimer);
            const usingProxy = shouldUseProxy(url);
            const isGoogleSearch = /^https?:\/\/(www\.|m\.)?google\.\w+\/search/.test(url);
            const isYoutube = /youtube\.com|youtu\.be/.test(url);

            let hint = '';
            if (isGoogleSearch) {
                hint = 'Google Search sedang lambat. Coba muat ulang atau cari via DuckDuckGo.';
            } else if (isYoutube) {
                hint = 'YouTube membatasi embed. Coba buka video spesifik atau via proxy.';
            } else if (usingProxy) {
                hint = 'Situs ini memblokir iframe dan proxy juga gagal.';
            } else {
                hint = 'Situs ini mungkin memblokir iframe. Coba via proxy.';
            }

            contentArea.innerHTML = `
                <div class="browser-blocked">
                    <div class="browser-blocked-icon">⏱</div>
                    <div>
                        <div style="font-size:15px;font-weight:500;margin-bottom:6px;">Halaman lambat / tidak bisa dimuat</div>
                        <div style="font-size:12px;opacity:0.7;word-break:break-all;margin-bottom:8px;">${url}</div>
                        <div style="font-size:11px;opacity:0.6;line-height:1.4;">${hint}</div>
                    </div>
                    <div class="browser-blocked-actions">
                        <button class="btn btn-primary" id="bf-retry">Coba Lagi</button>
                        ${!usingProxy ? '<button class="btn" id="bf-proxy">Pakai Proxy</button>' : ''}
                        <button class="btn" id="bf-system">Buka di Browser Sistem</button>
                    </div>
                </div>
            `;
            contentArea.querySelector('#bf-retry').addEventListener('click', () => showFrame(url));
            if (!usingProxy) {
                contentArea.querySelector('#bf-proxy')?.addEventListener('click', () => {
                    // Force proxy mode by temporarily marking URL as blocking
                    showFrameViaProxy(url);
                });
            }
            contentArea.querySelector('#bf-system').addEventListener('click', () => {
                if (window.cordova && cordova.InAppBrowser) {
                    cordova.InAppBrowser.open(url, '_system');
                } else {
                    window.open(url, '_blank');
                }
            });
        };

        const showFrameViaProxy = (url) => {
            const proxyUrl = PROXY_URL + encodeURIComponent(url);
            currentUrl = url;
            currentLoadUrl = proxyUrl;
            urlInput.value = url;
            showLoading(url);
            const loadingEl = contentArea.querySelector('.browser-loading');
            const frame = document.createElement('iframe');
            frame.className = 'browser-frame';
            frame.setAttribute('sandbox', 'allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox allow-modals');
            frame.src = proxyUrl;
            frame.style.display = 'none';
            contentArea.appendChild(frame);

            let loaded = false;
            frame.addEventListener('load', () => {
                loaded = true;
                clearTimeout(loadingTimer);
                if (loadingEl && loadingEl.parentNode) loadingEl.remove();
                frame.style.display = 'block';
            });

            clearTimeout(loadingTimer);
            loadingTimer = setTimeout(() => {
                if (!loaded) {
                    showFallback(url);
                }
            }, 15000);
        };

        const navigate = (rawUrl, pushHistory = true) => {
            const url = normalizeUrl(rawUrl);
            if (!url) return;
            if (pushHistory) {
                history.splice(historyIndex + 1);
                history.push({
                    url,
                    label: getHost(url),
                    color: '#7C3AED',
                });
                historyIndex = history.length - 1;
            }
            updateNavButtons();
            showFrame(url);
        };

        const updateNavButtons = () => {
            backBtn.disabled = historyIndex <= 0;
            fwdBtn.disabled = historyIndex >= history.length - 1;
        };

        const reload = () => {
            if (currentLoadUrl) {
                const frame = contentArea.querySelector('.browser-frame');
                if (frame) {
                    const src = frame.src;
                    frame.src = 'about:blank';
                    setTimeout(() => frame.src = src, 50);
                } else if (currentUrl) {
                    showFrame(currentUrl);
                }
            }
        };

        // Initial render
        renderHome();

        // Event handlers
        const onGo = () => {
            const rawInput = urlInput.value.trim();
            if (!rawInput) return;

            // If a search service is active, treat input as query for that service
            if (activeSearchService) {
                const service = activeSearchService;
                const query = rawInput;
                // Clear active service (we're navigating now)
                clearActiveSearchService();

                if (service.mode === 'customtab') {
                    const fullUrl = service.baseUrl + encodeURIComponent(query) + (service.extra || '');
                    openCustomTab(fullUrl, service, query);
                } else if (service.mode === 'external') {
                    const fullUrl = service.baseUrl + encodeURIComponent(query) + (service.extra || '');
                    openExternalService(fullUrl, service.name, service.color, query);
                } else {
                    // iframe mode
                    const fullUrl = service.baseUrl + encodeURIComponent(query) + (service.extra || '');
                    navigate(fullUrl);
                }
                return;
            }

            // Default behavior: treat as URL or Google search
            navigate(rawInput);
        };
        goBtn.addEventListener('click', onGo);
        urlInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') onGo();
        });
        // If user starts typing when no service is active, that's fine —
        // they're typing a URL or default Google search query.
        // If they click Home, clear active service.
        homeBtn.addEventListener('click', () => {
            clearActiveSearchService();
            renderHome();
        });
        backBtn.addEventListener('click', () => {
            if (historyIndex > 0) {
                historyIndex--;
                showFrame(history[historyIndex].url);
                updateNavButtons();
            }
        });
        fwdBtn.addEventListener('click', () => {
            if (historyIndex < history.length - 1) {
                historyIndex++;
                showFrame(history[historyIndex].url);
                updateNavButtons();
            }
        });
        reloadBtn.addEventListener('click', reload);

        // Expose internal showFrame for external callers (e.g. scanned text from Accessibility)
        this._showFrameDirect = (url) => {
            // Add to history
            history.splice(historyIndex + 1);
            history.push({
                url,
                label: getHost(url),
                color: '#7C3AED',
            });
            historyIndex = history.length - 1;
            updateNavButtons();
            showFrame(url);
        };
    },
};

/* =====================================================
   APP 2: TRANSLATE
   ===================================================== */
Apps.translate = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><path d="M12 2L2 7l10 5 10-5-10-5z" fill="#7C3AED"/><path d="M2 17l10 5 10-5M2 12l10 5 10-5" stroke="#22D3EE" stroke-width="1.5" fill="none"/></svg>',
    title: 'Translate',

    languages: [
        ['id', 'Indonesia'], ['en', 'English'], ['ja', 'Jepang'],
        ['ko', 'Korea'], ['zh', 'Cina'], ['ar', 'Arab'],
        ['fr', 'Prancis'], ['de', 'Jerman'], ['es', 'Spanyol'],
        ['ru', 'Rusia'], ['it', 'Italia'], ['pt', 'Portugis'],
        ['nl', 'Belanda'], ['th', 'Thai'], ['vi', 'Vietnam'],
        ['hi', 'Hindi'], ['tr', 'Turki'], ['pl', 'Polandia'],
    ],

    open() {
        const langOpts = this.languages.map(([code, name]) => `<option value="${code}">${name}</option>`).join('');
        const content = `
            <div class="app-content">
                <div class="translate-container">
                    <div class="translate-langs">
                        <select class="input" id="tr-src">${langOpts}</select>
                        <button class="translate-swap" id="tr-swap" title="Tukar bahasa">
                            <svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M6.99 11L3 15l3.99 4v-3H14v-2H6.99v-3zM21 9l-3.99-4v3H10v2h7.01v3L21 9z"/></svg>
                        </button>
                        <select class="input" id="tr-tgt">${langOpts}</select>
                    </div>
                    <div class="translate-textareas">
                        <div class="translate-field">
                            <div class="translate-field-label">
                                <span class="tr-src-label">Sumber</span>
                                <span class="translate-status" id="tr-status"></span>
                            </div>
                            <textarea id="tr-input" placeholder="Ketik teks untuk diterjemahkan..."></textarea>
                        </div>
                        <div class="translate-field output">
                            <div class="translate-field-label">
                                <span class="tr-tgt-label">Hasil</span>
                                <button class="translate-copy" id="tr-copy">Salin</button>
                            </div>
                            <textarea id="tr-output" placeholder="Terjemahan akan muncul di sini" readonly></textarea>
                        </div>
                    </div>
                    <div class="translate-actions">
                        <button class="btn" id="tr-clear">Bersihkan</button>
                        <button class="btn btn-primary" id="tr-go">Terjemahkan</button>
                    </div>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'translate',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(380, window.innerWidth - 16),
            height: Math.min(500, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body),
        });
    },

    init(body) {
        const srcSel = body.querySelector('#tr-src');
        const tgtSel = body.querySelector('#tr-tgt');
        const swapBtn = body.querySelector('#tr-swap');
        const input = body.querySelector('#tr-input');
        const output = body.querySelector('#tr-output');
        const goBtn = body.querySelector('#tr-go');
        const clearBtn = body.querySelector('#tr-clear');
        const status = body.querySelector('#tr-status');
        const copyBtn = body.querySelector('#tr-copy');
        const srcLabel = body.querySelector('.tr-src-label');
        const tgtLabel = body.querySelector('.tr-tgt-label');

        srcSel.value = 'id';
        tgtSel.value = 'en';

        const updateLabels = () => {
            srcLabel.textContent = this.languages.find(l => l[0] === srcSel.value)[1];
            tgtLabel.textContent = this.languages.find(l => l[0] === tgtSel.value)[1];
        };
        updateLabels();
        srcSel.addEventListener('change', updateLabels);
        tgtSel.addEventListener('change', updateLabels);

        let debounceTimer = null;
        const translate = async () => {
            const text = input.value.trim();
            if (!text) {
                output.value = '';
                status.textContent = '';
                return;
            }
            const src = srcSel.value;
            const tgt = tgtSel.value;
            if (src === tgt) {
                output.value = text;
                status.textContent = '';
                return;
            }
            status.textContent = 'Menerjemahkan...';
            try {
                const url = `https://api.mymemory.translated.net/get?q=${encodeURIComponent(text)}&langpair=${src}|${tgt}`;
                const resp = await fetch(url);
                const data = await resp.json();
                if (data && data.responseData && data.responseData.translatedText) {
                    output.value = data.responseData.translatedText;
                    status.textContent = '✓ Selesai';
                    setTimeout(() => status.textContent = '', 2000);
                } else {
                    status.textContent = '✗ Gagal';
                    output.value = '(Tidak dapat menerjemahkan)';
                }
            } catch (err) {
                status.textContent = '✗ Error jaringan';
                output.value = '(Periksa koneksi internet)';
            }
        };

        goBtn.addEventListener('click', translate);
        input.addEventListener('input', () => {
            clearTimeout(debounceTimer);
            status.textContent = 'Mengetik...';
            debounceTimer = setTimeout(translate, 800);
        });

        swapBtn.addEventListener('click', () => {
            const tmp = srcSel.value;
            srcSel.value = tgtSel.value;
            tgtSel.value = tmp;
            const tmpText = input.value;
            input.value = output.value;
            output.value = tmpText;
            updateLabels();
        });

        clearBtn.addEventListener('click', () => {
            input.value = '';
            output.value = '';
            status.textContent = '';
            input.focus();
        });

        copyBtn.addEventListener('click', () => {
            if (output.value) {
                if (navigator.clipboard) {
                    navigator.clipboard.writeText(output.value).then(() => notify('Tersalin ke clipboard'));
                } else {
                    output.select();
                    document.execCommand('copy');
                    notify('Tersalin');
                }
            }
        });
    },
};

/* =====================================================
   APP 3: GALLERY
   ===================================================== */
Apps.gallery = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><rect x="3" y="3" width="18" height="18" rx="2" fill="#7C3AED"/><circle cx="9" cy="9" r="2" fill="#22D3EE"/><path d="M21 15l-5-5L5 21" stroke="#22D3EE" stroke-width="1.5" fill="none"/></svg>',
    title: 'Gallery',

    STORAGE_KEY: 'lighttools_gallery',
    maxImages: 30,
    maxImageSize: 800, // px, will be resized down

    getImages() {
        try {
            return JSON.parse(localStorage.getItem(this.STORAGE_KEY) || '[]');
        } catch { return []; }
    },
    saveImages(arr) {
        try {
            localStorage.setItem(this.STORAGE_KEY, JSON.stringify(arr));
            return true;
        } catch (e) {
            notify('Penyimpanan penuh. Hapus beberapa gambar.');
            return false;
        }
    },

    open() {
        const content = `
            <div class="app-content">
                <div class="gallery-container">
                    <div class="gallery-header">
                        <span class="gallery-count">0 gambar</span>
                        <button class="btn btn-primary" id="gal-add">+ Tambah Gambar</button>
                    </div>
                    <div class="gallery-grid"></div>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'gallery',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(400, window.innerWidth - 16),
            height: Math.min(540, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body),
        });
    },

    init(body) {
        const grid = body.querySelector('.gallery-grid');
        const addBtn = body.querySelector('#gal-add');
        const countLbl = body.querySelector('.gallery-count');
        const fileInput = document.createElement('input');
        fileInput.type = 'file';
        fileInput.accept = 'image/*';
        fileInput.multiple = true;

        const render = () => {
            const images = this.getImages();
            countLbl.textContent = images.length + ' gambar';
            grid.innerHTML = '';
            if (images.length === 0) {
                grid.innerHTML = `
                    <div class="gallery-empty" style="grid-column:1/-1;">
                        <div class="gallery-empty-icon">🖼</div>
                        <div>Belum ada gambar.<br>Ketuk "Tambah Gambar" untuk mulai.</div>
                    </div>
                `;
                return;
            }
            images.forEach((src, idx) => {
                const item = el('div', { class: 'gallery-item' });
                const img = el('img', { src });
                img.loading = 'lazy';
                const del = el('button', { class: 'gallery-item-delete', title: 'Hapus' }, '×');
                del.addEventListener('click', (e) => {
                    e.stopPropagation();
                    const arr = this.getImages();
                    arr.splice(idx, 1);
                    this.saveImages(arr);
                    render();
                    notify('Gambar dihapus');
                });
                item.append(img, del);
                item.addEventListener('click', () => this.preview(body, src, idx));
                grid.appendChild(item);
            });
        };

        addBtn.addEventListener('click', () => fileInput.click());

        fileInput.addEventListener('change', async () => {
            const files = Array.from(fileInput.files || []);
            if (!files.length) return;
            const images = this.getImages();
            for (const file of files) {
                if (images.length >= this.maxImages) {
                    notify(`Maksimal ${this.maxImages} gambar`);
                    break;
                }
                try {
                    const dataUrl = await this.resizeImage(file);
                    images.unshift(dataUrl);
                } catch (e) {
                    console.error(e);
                }
            }
            this.saveImages(images);
            fileInput.value = '';
            render();
        });

        render();
    },

    resizeImage(file) {
        return new Promise((resolve, reject) => {
            const reader = new FileReader();
            reader.onload = (e) => {
                const img = new Image();
                img.onload = () => {
                    let { width, height } = img;
                    const max = this.maxImageSize;
                    if (width > max || height > max) {
                        const ratio = Math.min(max / width, max / height);
                        width = Math.round(width * ratio);
                        height = Math.round(height * ratio);
                    }
                    const canvas = document.createElement('canvas');
                    canvas.width = width;
                    canvas.height = height;
                    const ctx = canvas.getContext('2d');
                    ctx.drawImage(img, 0, 0, width, height);
                    resolve(canvas.toDataURL('image/jpeg', 0.85));
                };
                img.onerror = reject;
                img.src = e.target.result;
            };
            reader.onerror = reject;
            reader.readAsDataURL(file);
        });
    },

    preview(body, src, idx) {
        const container = body.querySelector('.gallery-container');
        const existing = container.querySelector('.gallery-preview');
        if (existing) existing.remove();

        const allImages = this.getImages();
        let currentIdx = idx;

        const preview = el('div', { class: 'gallery-preview' });
        const header = el('div', { class: 'gallery-preview-header' });
        const title = el('span', { class: 'gallery-preview-title' }, `Gambar ${idx + 1} dari ${allImages.length}`);
        const headerRight = el('div', { class: 'gallery-preview-actions' });
        const resetBtn = el('button', { class: 'gallery-preview-tool', title: 'Reset zoom' });
        resetBtn.innerHTML = '<svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M12 5V1L7 6l5 5V7c3.31 0 6 2.69 6 6s-2.69 6-6 6-6-2.69-6-6H4c0 4.42 3.58 8 8 8s8-3.58 8-8-3.58-8-8-8z"/></svg>';
        const closeBtn = el('button', { class: 'gallery-preview-close', title: 'Tutup' }, '×');
        headerRight.append(resetBtn, closeBtn);
        header.append(title, headerRight);

        const imgWrap = el('div', { class: 'gallery-preview-img' });
        const img = el('img', { src, class: 'gallery-preview-image' });
        imgWrap.appendChild(img);
        preview.append(header, imgWrap);
        container.appendChild(preview);

        // ----- Zoom & Pan state -----
        let scale = 1;
        let translateX = 0;
        let translateY = 0;
        let minScale = 1;
        let maxScale = 5;

        // Single pointer (pan) state
        let isPanning = false;
        let panStartX = 0;
        let panStartY = 0;
        let panStartTranslateX = 0;
        let panStartTranslateY = 0;
        let panMoved = false;

        // Two pointers (pinch) state
        let isPinching = false;
        let initialDistance = 0;
        let initialScale = 1;
        let pinchCenterX = 0;
        let pinchCenterY = 0;
        let initialTranslateX = 0;
        let initialTranslateY = 0;

        // Swipe (single tap + drag when not zoomed)
        let swipeStartX = 0;
        let swipeStartY = 0;
        let swipeStartTime = 0;

        const applyTransform = () => {
            img.style.transform = `translate3d(${translateX}px, ${translateY}px, 0) scale(${scale})`;
        };

        const resetView = () => {
            scale = 1;
            translateX = 0;
            translateY = 0;
            img.style.transition = 'transform 0.3s ease';
            applyTransform();
            setTimeout(() => { img.style.transition = ''; }, 300);
        };
        resetBtn.addEventListener('click', resetView);
        closeBtn.addEventListener('click', () => {
            img.style.transition = 'opacity 0.2s';
            img.style.opacity = '0';
            setTimeout(() => preview.remove(), 200);
        });

        const loadImage = (newIdx) => {
            currentIdx = ((newIdx % allImages.length) + allImages.length) % allImages.length;
            const newSrc = allImages[currentIdx];
            img.style.transition = 'opacity 0.2s';
            img.style.opacity = '0';
            setTimeout(() => {
                img.src = newSrc;
                title.textContent = `Gambar ${currentIdx + 1} dari ${allImages.length}`;
                resetView();
                setTimeout(() => { img.style.opacity = '1'; }, 50);
            }, 200);
        };

        const getDistance = (t1, t2) => {
            const dx = t1.clientX - t2.clientX;
            const dy = t1.clientY - t2.clientY;
            return Math.sqrt(dx * dx + dy * dy);
        };

        imgWrap.addEventListener('pointerdown', (e) => {
            const pointers = imgWrap._pointers || (imgWrap._pointers = new Map());
            pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

            if (pointers.size === 2) {
                // Start pinch zoom
                isPinching = true;
                isPanning = false;
                const pts = Array.from(pointers.values());
                initialDistance = getDistance(
                    { clientX: pts[0].x, clientY: pts[0].y },
                    { clientX: pts[1].x, clientY: pts[1].y }
                );
                initialScale = scale;
                const rect = imgWrap.getBoundingClientRect();
                pinchCenterX = (pts[0].x + pts[1].x) / 2 - rect.left - rect.width / 2;
                pinchCenterY = (pts[0].y + pts[1].y) / 2 - rect.top - rect.height / 2;
                initialTranslateX = translateX;
                initialTranslateY = translateY;
                img.style.transition = '';
                try { imgWrap.setPointerCapture(e.pointerId); } catch (_) {}
            } else if (pointers.size === 1) {
                // Start pan or swipe
                swipeStartX = e.clientX;
                swipeStartY = e.clientY;
                swipeStartTime = Date.now();
                panStartX = e.clientX;
                panStartY = e.clientY;
                panStartTranslateX = translateX;
                panStartTranslateY = translateY;
                panMoved = false;
                if (scale > 1) {
                    isPanning = true;
                    img.style.transition = '';
                }
                try { imgWrap.setPointerCapture(e.pointerId); } catch (_) {}
            }
            e.preventDefault();
        });

        imgWrap.addEventListener('pointermove', (e) => {
            const pointers = imgWrap._pointers;
            if (!pointers || !pointers.has(e.pointerId)) return;
            pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

            if (isPinching && pointers.size === 2) {
                const pts = Array.from(pointers.values());
                const currentDist = getDistance(
                    { clientX: pts[0].x, clientY: pts[0].y },
                    { clientX: pts[1].x, clientY: pts[1].y }
                );
                if (initialDistance > 0) {
                    const scaleFactor = currentDist / initialDistance;
                    scale = Math.max(minScale, Math.min(maxScale, initialScale * scaleFactor));
                    // Adjust translate so zoom centers on pinch center
                    translateX = initialTranslateX - (pinchCenterX * (scale - initialScale));
                    translateY = initialTranslateY - (pinchCenterY * (scale - initialScale));
                    applyTransform();
                }
            } else if (isPanning && pointers.size === 1 && scale > 1) {
                const dx = e.clientX - panStartX;
                const dy = e.clientY - panStartY;
                if (Math.abs(dx) > 3 || Math.abs(dy) > 3) panMoved = true;
                translateX = panStartTranslateX + dx;
                translateY = panStartTranslateY + dy;
                applyTransform();
            }
            e.preventDefault();
        });

        const endPointer = (e) => {
            const pointers = imgWrap._pointers;
            if (!pointers || !pointers.has(e.pointerId)) return;
            pointers.delete(e.pointerId);
            try { imgWrap.releasePointerCapture(e.pointerId); } catch (_) {}

            if (isPinching) {
                if (pointers.size < 2) {
                    isPinching = false;
                    // Snap back to min scale if too small
                    if (scale < 1.05) {
                        resetView();
                    }
                }
                // If one pointer remains, switch to pan
                if (pointers.size === 1 && scale > 1) {
                    const remaining = Array.from(pointers.values())[0];
                    panStartX = remaining.x;
                    panStartY = remaining.y;
                    panStartTranslateX = translateX;
                    panStartTranslateY = translateY;
                    isPanning = true;
                }
                return;
            }

            if (isPanning) {
                isPanning = false;
                return;
            }

            // Detect swipe: short tap + horizontal drag when NOT zoomed
            if (!panMoved && scale <= 1.05) {
                const dx = e.clientX - swipeStartX;
                const dy = e.clientY - swipeStartY;
                const elapsed = Date.now() - swipeStartTime;
                const dist = Math.sqrt(dx * dx + dy * dy);

                if (dist > 50 && elapsed < 600 && Math.abs(dx) > Math.abs(dy)) {
                    // Swipe horizontally → next/prev image
                    if (dx < 0) {
                        loadImage(currentIdx + 1); // swipe left → next
                    } else {
                        loadImage(currentIdx - 1); // swipe right → prev
                    }
                }
            }
        };

        imgWrap.addEventListener('pointerup', endPointer);
        imgWrap.addEventListener('pointercancel', endPointer);

        // Double-tap to zoom in/out
        let lastTap = 0;
        imgWrap.addEventListener('click', (e) => {
            const now = Date.now();
            if (now - lastTap < 300) {
                // Double tap
                if (scale > 1.05) {
                    resetView();
                } else {
                    // Zoom to 2.5x at tap location
                    const rect = imgWrap.getBoundingClientRect();
                    const tapX = e.clientX - rect.left - rect.width / 2;
                    const tapY = e.clientY - rect.top - rect.height / 2;
                    scale = 2.5;
                    translateX = -tapX * (scale - 1);
                    translateY = -tapY * (scale - 1);
                    img.style.transition = 'transform 0.3s ease';
                    applyTransform();
                    setTimeout(() => { img.style.transition = ''; }, 300);
                }
            }
            lastTap = now;
        });

        // Mouse wheel zoom (for desktop/testing)
        imgWrap.addEventListener('wheel', (e) => {
            e.preventDefault();
            const delta = e.deltaY > 0 ? 0.9 : 1.1;
            const newScale = Math.max(minScale, Math.min(maxScale, scale * delta));
            const rect = imgWrap.getBoundingClientRect();
            const mouseX = e.clientX - rect.left - rect.width / 2;
            const mouseY = e.clientY - rect.top - rect.height / 2;
            translateX = translateX - mouseX * (newScale - scale) / scale * scale;
            translateY = translateY - mouseY * (newScale - scale) / scale * scale;
            scale = newScale;
            applyTransform();
        }, { passive: false });
    },
};


/* =====================================================
   APP 5: DRAW
   ===================================================== */
Apps.draw = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><path fill="#7C3AED" d="M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25z"/><path fill="#22D3EE" d="M20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34c-.39-.39-1.02-.39-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z"/></svg>',
    title: 'Draw',

    colors: [
        '#000000', '#FFFFFF', '#E53935', '#FB8C00',
        '#FDD835', '#43A047', '#00ACC1', '#1E88E5',
        '#5E35B1', '#D81B60', '#6D4C41', '#78909C',
    ],

    open() {
        const colorSwatches = this.colors.map(c => `<div class="draw-color" data-color="${c}" style="background:${c}"></div>`).join('');
        const content = `
            <div class="app-content">
                <div class="draw-container">
                    <div class="draw-toolbar">
                        <div class="draw-tool-group">
                            <button class="draw-tool-btn active" data-tool="pen" title="Pena">
                                <svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25z"/></svg>
                            </button>
                            <button class="draw-tool-btn" data-tool="eraser" title="Penghapus">
                                <svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M16.24 3.56l4.95 4.94c.78.79.78 2.05 0 2.84L12 20.53a4.008 4.008 0 01-5.66 0L2.81 17c-.78-.79-.78-2.05 0-2.84l10.6-10.6c.79-.78 2.05-.78 2.83 0M4.22 15.58l3.54 3.53c.78.79 2.04.79 2.83 0l3.53-3.53-4.95-4.95-4.95 4.95z"/></svg>
                            </button>
                        </div>
                        <div class="draw-colors">${colorSwatches}</div>
                        <input type="color" class="draw-color-picker" value="#7C3AED" title="Pilih warna lain">
                        <div class="draw-size">
                            <span>Ukuran</span>
                            <input type="range" min="1" max="40" value="4" id="draw-size">
                            <span id="draw-size-val">4</span>
                        </div>
                        <div class="draw-tool-group" style="margin-left:auto;">
                            <button class="draw-tool-btn" id="draw-clear" title="Bersihkan">
                                <svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"/></svg>
                            </button>
                            <button class="draw-tool-btn" id="draw-save" title="Simpan" style="background:rgba(79,195,247,0.3);">
                                <svg viewBox="0 0 24 24" width="16" height="16"><path fill="currentColor" d="M17 3H5c-1.11 0-2 .9-2 2v14c0 1.1.89 2 2 2h14c1.1 0 2-.9 2-2V7l-4-4zm-5 16c-1.66 0-3-1.34-3-3s1.34-3 3-3 3 1.34 3 3-1.34 3-3 3zm3-10H5V5h10v4z"/></svg>
                            </button>
                        </div>
                    </div>
                    <div class="draw-canvas-wrap">
                        <canvas class="draw-canvas" id="draw-canvas"></canvas>
                    </div>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'draw',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(420, window.innerWidth - 16),
            height: Math.min(560, window.innerHeight - 80),
            content,
            onReady: (body) => this.init(body),
        });
    },

    init(body) {
        const canvas = body.querySelector('#draw-canvas');
        const wrap = body.querySelector('.draw-canvas-wrap');
        const ctx = canvas.getContext('2d');
        const sizeInput = body.querySelector('#draw-size');
        const sizeVal = body.querySelector('#draw-size-val');
        const colorPicker = body.querySelector('.draw-color-picker');
        const colorSwatches = body.querySelectorAll('.draw-color');
        const toolBtns = body.querySelectorAll('.draw-tool-btn[data-tool]');
        const clearBtn = body.querySelector('#draw-clear');
        const saveBtn = body.querySelector('#draw-save');

        let drawing = false;
        let currentColor = '#7C3AED';
        let currentSize = 4;
        let currentTool = 'pen';
        let lastX = 0, lastY = 0;
        let snapshot = null; // for save-restore on resize

        const resizeCanvas = () => {
            const rect = wrap.getBoundingClientRect();
            const newW = Math.max(50, Math.floor(rect.width));
            const newH = Math.max(50, Math.floor(rect.height));
            // Save current image
            const tmp = document.createElement('canvas');
            tmp.width = canvas.width || newW;
            tmp.height = canvas.height || newH;
            if (canvas.width > 0 && canvas.height > 0) {
                tmp.getContext('2d').drawImage(canvas, 0, 0);
            }
            canvas.width = newW;
            canvas.height = newH;
            // Fill white background
            ctx.fillStyle = '#fff';
            ctx.fillRect(0, 0, newW, newH);
            // Restore
            if (tmp.width > 0) ctx.drawImage(tmp, 0, 0);
            ctx.lineCap = 'round';
            ctx.lineJoin = 'round';
        };

        // Wait for layout
        requestAnimationFrame(() => {
            resizeCanvas();
            // Initial white background
            ctx.fillStyle = '#fff';
            ctx.fillRect(0, 0, canvas.width, canvas.height);
        });

        // Resize observer for window resizing
        const ro = new ResizeObserver(() => resizeCanvas());
        ro.observe(wrap);

        const getPos = (e) => {
            const rect = canvas.getBoundingClientRect();
            return {
                x: e.clientX - rect.left,
                y: e.clientY - rect.top,
            };
        };

        const startDraw = (e) => {
            e.preventDefault();
            drawing = true;
            const p = getPos(e);
            lastX = p.x;
            lastY = p.y;
            // Draw a dot
            ctx.beginPath();
            ctx.arc(p.x, p.y, currentSize / 2, 0, Math.PI * 2);
            ctx.fillStyle = currentTool === 'eraser' ? '#fff' : currentColor;
            ctx.fill();
            try { canvas.setPointerCapture(e.pointerId); } catch(_) {}
        };

        const moveDraw = (e) => {
            if (!drawing) return;
            e.preventDefault();
            const p = getPos(e);
            ctx.strokeStyle = currentTool === 'eraser' ? '#fff' : currentColor;
            ctx.lineWidth = currentSize;
            ctx.beginPath();
            ctx.moveTo(lastX, lastY);
            ctx.lineTo(p.x, p.y);
            ctx.stroke();
            lastX = p.x;
            lastY = p.y;
        };

        const endDraw = (e) => {
            drawing = false;
            try { canvas.releasePointerCapture(e.pointerId); } catch(_) {}
        };

        canvas.addEventListener('pointerdown', startDraw);
        canvas.addEventListener('pointermove', moveDraw);
        canvas.addEventListener('pointerup', endDraw);
        canvas.addEventListener('pointercancel', endDraw);

        // Color swatch selection
        colorSwatches.forEach(sw => {
            sw.addEventListener('click', () => {
                currentColor = sw.dataset.color;
                colorSwatches.forEach(s => s.classList.remove('active'));
                sw.classList.add('active');
                colorPicker.value = currentColor;
                // Switch back to pen if eraser was selected
                if (currentTool === 'eraser') {
                    currentTool = 'pen';
                    toolBtns.forEach(b => b.classList.toggle('active', b.dataset.tool === 'pen'));
                }
            });
        });
        // Set first color (white) as not active by default; pick default
        const defaultSwatch = Array.from(colorSwatches).find(s => s.dataset.color === '#7C3AED');
        if (!defaultSwatch) colorSwatches[0].classList.add('active');

        colorPicker.addEventListener('input', () => {
            currentColor = colorPicker.value;
            colorSwatches.forEach(s => s.classList.remove('active'));
            if (currentTool === 'eraser') {
                currentTool = 'pen';
                toolBtns.forEach(b => b.classList.toggle('active', b.dataset.tool === 'pen'));
            }
        });

        // Tool buttons
        toolBtns.forEach(btn => {
            btn.addEventListener('click', () => {
                currentTool = btn.dataset.tool;
                toolBtns.forEach(b => b.classList.remove('active'));
                btn.classList.add('active');
            });
        });

        // Size
        sizeInput.addEventListener('input', () => {
            currentSize = parseInt(sizeInput.value, 10);
            sizeVal.textContent = currentSize;
        });

        // Clear
        clearBtn.addEventListener('click', () => {
            if (confirm('Bersihkan canvas?')) {
                ctx.fillStyle = '#fff';
                ctx.fillRect(0, 0, canvas.width, canvas.height);
            }
        });

        // Save
        saveBtn.addEventListener('click', () => {
            // Convert to PNG and try to save
            try {
                const dataUrl = canvas.toDataURL('image/png');
                // Add to gallery
                const gallery = Apps.gallery;
                const images = gallery.getImages();
                images.unshift(dataUrl);
                if (images.length > gallery.maxImages) images.length = gallery.maxImages;
                if (gallery.saveImages(images)) {
                    notify('Gambar disimpan ke Gallery');
                }
                // Also try to download (works in browser; in APK may be ignored)
                const a = document.createElement('a');
                a.href = dataUrl;
                a.download = 'lighttools-draw-' + Date.now() + '.png';
                document.body.appendChild(a);
                a.click();
                a.remove();
            } catch (e) {
                notify('Gagal menyimpan: ' + e.message);
            }
        });
    },
};

/* =====================================================
   APP 6: TIKTOK — quick launcher to zeroname008's TikTok
   ===================================================== */
Apps.tiktok = {
    // TikTok music-note glyph di atas gradient hitam dengan border cyan→pink
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20" xmlns="http://www.w3.org/2000/svg">' +
        '<defs><linearGradient id="ttG" x1="0" y1="0" x2="1" y2="1">' +
        '<stop offset="0%" stop-color="#25F4EE"/>' +
        '<stop offset="100%" stop-color="#FE2C55"/>' +
        '</linearGradient></defs>' +
        '<rect x="1.5" y="1.5" width="21" height="21" rx="5" fill="#000000"/>' +
        '<rect x="1.5" y="1.5" width="21" height="21" rx="5" fill="none" stroke="url(#ttG)" stroke-width="1.6"/>' +
        '<path fill="#FFFFFF" d="M14.5 5.2c.4 1.05 1.3 1.85 2.4 2.05v2.4c-.85 0-1.65-.25-2.4-.7v4.45c0 1.95-1.55 3.5-3.5 3.5s-3.5-1.55-3.5-3.5 1.55-3.5 3.5-3.5c.35 0 .7.05 1 .15v2.45c-.3-.15-.65-.25-1-.25-.95 0-1.7.8-1.7 1.75s.75 1.75 1.7 1.75 1.7-.8 1.7-1.75V5.2h2.3z"/>' +
        '</svg>',
    title: 'TikTok',
    url: 'https://www.tiktok.com/@zeroname008?_r=1&_t=ZS-9AakAzhHnU0',

    open() {
        // Notif loading
        if (typeof notify === 'function') notify('Membuka TikTok...', 1500);

        // Open via InAppBrowser (cordova-plugin-inappbrowser).
        // _system = open in device default browser (Chrome / Samsung Internet / etc.)
        // _blank = open in InAppBrowser modal (in-app).
        // TikTok blocks iframe embed, so we MUST use InAppBrowser, not iframe.
        const target = (typeof cordova !== 'undefined' && cordova.InAppBrowser)
            ? '_system'   // system browser — best compatibility with TikTok
            : '_blank';
        const opts = 'location=yes,hidden=no,hardwareback=yes,clearcache=no,clearsessioncache=no';

        try {
            if (typeof cordova !== 'undefined' && cordova.InAppBrowser) {
                cordova.InAppBrowser.open(this.url, target, opts);
            } else if (typeof window !== 'undefined' && window.open) {
                window.open(this.url, '_blank');
            } else {
                // Last-resort fallback
                const a = document.createElement('a');
                a.href = this.url;
                a.target = '_blank';
                a.rel = 'noopener';
                document.body.appendChild(a);
                a.click();
                a.remove();
            }
        } catch (e) {
            console.error('TikTok open failed:', e);
            if (typeof notify === 'function') notify('Gagal buka TikTok: ' + e.message, 3000);
        }

        // Don't create a Floating Zero 2 window — just launch the external browser.
        // Return null so WindowManager.create isn't called.
        return null;
    }
};

/* =====================================================
   APP: WALLPAPER — klik ikon → langsung buka file picker
   ----------------------------------------------------
   - TIDAK ada jendela "Wallpaper Desktop" lagi.
   - Klik ikon wallpaper → langsung buka gallery/file picker HP.
   - Pilih foto → otomatis jadi background desktop + tersimpan permanen.
   - Long-press ikon wallpaper → hapus wallpaper (balik ke default).
   ----------------------------------------------------
   PENYIMPANAN PERMANEN:
   - Native file: /data/data/floating.one.ziro.tiktok/files/fz_wallpaper.txt
   - MainActivity.pushWallpaperToWebView() baca file & inject ke WebView
     via evaluateJavascript setelah halaman load → PASTI muncul walau
     app di-kill/reboot. Native push menghindari timing race JS bridge.
   - JS handler: window.__fzApplyWallpaper(dataUrl)
   ===================================================== */
const WallpaperStorage = {
    _data: '',              // data URL wallpaper (compressed, ~200KB)

    _native() {
        return (typeof window.AndroidBridge !== 'undefined') &&
               window.AndroidBridge &&
               window.AndroidBridge.saveWallpaper;
    },

    load() {
        return this._data || '';
    },

    /** Dipanggil oleh native push — set data URL, simpan ke localStorage & apply */
    setFromNative(dataUrl) {
        this._data = dataUrl || '';
        // Juga simpan ke localStorage supaya persist di web storage
        if (dataUrl && dataUrl.length > 0) {
            try { localStorage.setItem('fz_wp_data', dataUrl); } catch (e) {}
        }
        if (window.Apps && window.Apps.wallpaper && typeof window.Apps.wallpaper.applyToDesktop === 'function') {
            Apps.wallpaper.applyToDesktop();
        }
    },

    /** Simpan wallpaper: native SharedPreferences + localStorage backup + debug notif */
    save(dataUrl) {
        this._data = dataUrl || '';
        let nativeOk = false;
        let nativeErr = '';
        let lsOk = false;
        // 1. Native SharedPreferences (primary)
        if (this._native()) {
            try {
                const r = AndroidBridge.saveWallpaper(dataUrl);
                nativeOk = (typeof r === 'string' && r === 'ok');
                if (!nativeOk) nativeErr = r;
                console.log('[WP] saveWallpaper native result:', r);
            } catch (e) {
                nativeErr = 'JS:' + e;
                console.warn('[WP] saveWallpaper native failed', e);
            }
        }
        // 2. localStorage backup (web storage)
        try {
            localStorage.setItem('fz_wp_data', dataUrl);
            lsOk = true;
        } catch (e) {
            console.warn('[WP] localStorage save failed', e);
        }
        // 3. Debug notification — show save status + error detail
        const bridgeStatus = this._native() ? 'ready' : 'OFF';
        let msg = 'WP saved: bridge=' + bridgeStatus + ' native=' + (nativeOk?'OK':'FAIL') + ' ls=' + (lsOk?'OK':'FAIL') + ' ' + Math.round(dataUrl.length/1024) + 'KB';
        if (!nativeOk && nativeErr) msg += ' ERR:' + nativeErr.substring(0, 40);
        notify(msg);
    },

    /** Load dari localStorage DULU (pasti persist), fallback ke native */
    loadFromStorage() {
        // 1. localStorage FIRST — di Android WebView, localStorage persist & reliable
        //    untuk data kecil (~200KB). User's diagnostic konfirmasi ls=38KB ada.
        try {
            const d = localStorage.getItem('fz_wp_data');
            if (d && d.length > 0) {
                console.log('[WP] loadFromStorage: localStorage has', d.length, 'chars');
                return d;
            }
        } catch (e) { console.warn('[WP] localStorage load failed', e); }
        // 2. Native SharedPreferences backup
        if (this._native()) {
            try {
                const d = AndroidBridge.loadWallpaper();
                if (d && d.length > 0) {
                    console.log('[WP] loadFromStorage: native has', d.length, 'chars');
                    return d;
                }
            } catch (e) { console.warn('[WP] native load failed', e); }
        }
        console.log('[WP] loadFromStorage: both empty');
        return '';
    },

    remove() {
        this._data = '';
        if (this._native()) {
            try { AndroidBridge.removeWallpaper(); } catch (e) {}
        }
        try { localStorage.removeItem('fz_wp_data'); } catch (e) {}
    },
};

window.__fzApplyWallpaper = function(dataUrl) {
    try {
        console.log('[WP] __fzApplyWallpaper called, data length:', dataUrl ? dataUrl.length : 0);
        WallpaperStorage.setFromNative(dataUrl || '');
    } catch (e) { console.error('[WP] __fzApplyWallpaper error', e); }
};

window.__fzApplyWallpaperPath = function(path) {
    if (path && path.length > 0) {
        window.__fzApplyWallpaper(path);
    }
};

Apps.wallpaper = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><rect x="3" y="3" width="18" height="18" rx="3" fill="none" stroke="#fff" stroke-width="1.5" opacity="0.9"/><circle cx="9" cy="9" r="2" fill="#fff" opacity="0.9"/><path d="M21 15l-5-5L5 21" stroke="#fff" stroke-width="1.5" fill="none" opacity="0.8"/></svg>',
    title: 'Wallpaper',

    /** Klik ikon wallpaper → LANGSUNG buka file picker (tanpa jendela). */
    open() {
        // Cari hidden file input global (didefinisikan di index.html)
        let fileInput = document.getElementById('global-wallpaper-file');
        if (!fileInput) {
            // Fallback: bikin sendiri kalau belum ada
            fileInput = document.createElement('input');
            fileInput.type = 'file';
            fileInput.id = 'global-wallpaper-file';
            fileInput.accept = 'image/*';
            fileInput.style.display = 'none';
            document.body.appendChild(fileInput);
            this._wireFileInput(fileInput);
        } else if (!fileInput.__fzWired) {
            this._wireFileInput(fileInput);
        }
        // Reset value biar change event tetap fire kalau pilih file sama
        fileInput.value = '';
        fileInput.click();
        notify('Pilih foto dari gallery...');
    },

    /** Wire change event ke file input (sekali saja) */
    _wireFileInput(fileInput) {
        fileInput.__fzWired = true;
        fileInput.addEventListener('change', (e) => {
            const file = e.target.files && e.target.files[0];
            if (!file) return;
            if (!file.type.startsWith('image/')) {
                notify('File harus gambar');
                return;
            }
            const reader = new FileReader();
            reader.onload = (ev) => {
                try {
                    const dataUrl = ev.target.result;
                    // SELALU kompres ke 1000px JPEG 0.7 (~200KB) supaya:
                    // - SharedPreferences muat (kecil)
                    // - evaluateJavascript muat (kecil)
                    // - WebView render cepat
                    // - Ganti wallpaper = data URL beda → gak cache
                    this._compressAndSave(dataUrl);
                } catch (err) {
                    console.error('Wallpaper save error', err);
                    notify('Gagal simpan wallpaper: ' + err.message);
                }
            };
            reader.readAsDataURL(file);
        });
    },

    /** Hapus wallpaper — dipanggil via long-press ikon wallpaper */
    removeWallpaper() {
        WallpaperStorage.remove();
        this.applyToDesktop();
        notify('Wallpaper dihapus');
    },

    /** Compress gambar ke 1000px + JPEG 0.7 (~200KB data URL) */
    _compressAndSave(dataUrl) {
        const img = new Image();
        img.onload = () => {
            const canvas = document.createElement('canvas');
            const maxDim = 1000;
            let width = img.width, height = img.height;
            if (width > maxDim || height > maxDim) {
                const ratio = Math.min(maxDim / width, maxDim / height);
                width = Math.floor(width * ratio);
                height = Math.floor(height * ratio);
            }
            canvas.width = width;
            canvas.height = height;
            canvas.getContext('2d').drawImage(img, 0, 0, width, height);
            const compressed = canvas.toDataURL('image/jpeg', 0.7);
            console.log('[WP] compressed:', dataUrl.length, '→', compressed.length, 'chars');
            WallpaperStorage.save(compressed);
            this.applyToDesktop();
            notify('Wallpaper dipasang!');
        };
        img.src = dataUrl;
    },

    /** Apply wallpaper ke #desktop (dipanggil saat app boot + native push).
     *  Saat wallpaper custom dipasang → sembunyikan default watermark.
     *  Saat wallpaper custom dihapus → tampilkan default watermark lagi. */
    applyToDesktop() {
        const desktop = document.getElementById('desktop');
        if (!desktop) return;
        const watermark = document.getElementById('desktop-default-watermark');
        const wp = WallpaperStorage.load();
        if (wp) {
            desktop.style.backgroundImage = `url(${wp})`;
            desktop.style.backgroundSize = 'cover';
            desktop.style.backgroundPosition = 'center';
            desktop.style.backgroundRepeat = 'no-repeat';
            if (watermark) watermark.classList.add('hidden');
        } else {
            desktop.style.backgroundImage = '';
            desktop.style.backgroundBlendMode = '';
            if (watermark) watermark.classList.remove('hidden');
        }
    },
};

/* =====================================================
   APP: TENTANG — info aplikasi + lisensi bebas jual-beli
   ===================================================== */
Apps.tentang = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><circle cx="12" cy="12" r="10" fill="#0a0e27" stroke="#fff" stroke-width="1.5"/><circle cx="12" cy="8" r="1.5" fill="#fff"/><path d="M11 11h2v7h-2z" fill="#fff"/></svg>',
    title: 'Tentang',

    open() {
        const content = `
            <div class="app-content" style="padding:24px 20px;color:#E3F2FD;font-size:13px;line-height:1.6;overflow-y:auto;">
                <div style="text-align:center;margin-bottom:20px;">
                    <div style="width:64px;height:64px;margin:0 auto 12px;border-radius:14px;background:linear-gradient(135deg,#22D3EE,#7C3AED);display:flex;align-items:center;justify-content:center;font-size:32px;">⚡</div>
                    <h2 style="margin:0 0 4px;font-size:22px;color:#22D3EE;text-shadow:0 0 12px rgba(34,211,238,0.4);">Floating Zero 2</h2>
                    <div style="opacity:0.75;font-size:11px;">Versi: 3.3.3</div>
                </div>

                <div style="margin-top:20px;padding:14px;background:rgba(34,211,238,0.08);border:1.5px solid #22D3EE;border-radius:8px;">
                    <div style="font-weight:bold;color:#22D3EE;margin-bottom:10px;font-size:13px;text-align:center;">📋 Informasi Lisensi</div>
                    <div style="color:#B3E5FC;font-size:12px;line-height:1.8;">
                        Aplikasi ini berbayar, dijual oleh Admin (TikTok @zeroname008).<br><br>
                        Lisensi pemakaian:<br>
                        • 1 pembelian = 1 akun pemakai pribadi<br>
                        • Tidak diperjualbelikan ulang<br>
                        • Tidak dibagikan ke pihak ketiga<br>
                        • Tidak untuk penggunaan komersial
                    </div>
                </div>

                <div style="margin-top:16px;padding:14px;background:rgba(96,165,250,0.08);border:1.5px solid #60A5FA;border-radius:8px;">
                    <div style="font-weight:bold;color:#60A5FA;margin-bottom:8px;font-size:13px;text-align:center;">💬 Butuh Bantuan?</div>
                    <div style="color:#B3D7FF;font-size:12px;line-height:1.7;text-align:center;margin-bottom:12px;">
                        Jika menemukan masalah atau bug, silakan hubungi admin melalui WhatsApp.
                    </div>
                    <button id="waContactBtn" style="display:block;width:100%;padding:12px;background:#25D366;color:white;border:none;border-radius:8px;font-size:14px;font-weight:bold;cursor:pointer;">
                        <span style="font-size:18px;">📱</span> Chat Admin via WhatsApp
                    </button>
                </div>

                <div style="text-align:center;margin-top:18px;opacity:0.5;font-size:11px;">
                    © 2026 Floating Zero 2<br>
                    Made with ❤ for zeroname008
                </div>
            </div>
        `;
        const win = WindowManager.create({
            id: 'tentang',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(380, window.innerWidth - 16),
            height: Math.min(560, window.innerHeight - 80),
            content,
            onReady: (body) => {
                const waBtn = body.querySelector('#waContactBtn');
                if (waBtn) {
                    waBtn.addEventListener('click', () => {
                        if (confirm('Anda akan diarahkan ke WhatsApp untuk chat admin. Lanjutkan?')) {
                            // Format nomor: 083175603654 → 6283175603654 (format WA internasional)
                            const waNumber = '6283175603654';
                            const waUrl = 'https://wa.me/' + waNumber;
                            window.open(waUrl, '_blank');
                        }
                    });
                }
            },
        });
        return win;
    },
};

/* =====================================================
   APP: CARA PASANG — video tutorial instalasi
   ===================================================== */
Apps.carapasang = {
    iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><rect x="2" y="5" width="20" height="14" rx="3" fill="#0a0e27" stroke="#fff" stroke-width="1.5"/><path d="M10 9l6 3-6 3z" fill="#fff"/></svg>',
    title: 'Cara Pasang',

    open() {
        const content = `
            <div class="app-content" style="padding:16px;color:#E3F2FD;display:flex;flex-direction:column;height:100%;">
                <h2 style="margin:0 0 8px;font-size:18px;color:#22D3EE;text-align:center;">Video Tutorial Cara Pasang</h2>
                <p style="margin:0 0 14px;font-size:12px;opacity:0.8;text-align:center;">
                    Tonton video di bawah untuk panduan instalasi & setup aplikasi Floating Zero 2.
                </p>
                <div style="background:#000;border-radius:10px;overflow:hidden;box-shadow:0 4px 20px rgba(34,211,238,0.25);margin-bottom:14px;flex:1;display:flex;align-items:center;justify-content:center;min-height:280px;">
                    <video src="tutorials/cara-pasang.mp4"
                           controls
                           playsinline
                           preload="metadata"
                           poster=""
                           style="width:100%;height:100%;object-fit:contain;display:block;background:#000;"
                           controlslist="nodownload nofullscreen noremoteplayback"></video>
                </div>
            </div>
        `;
        return WindowManager.create({
            id: 'carapasang',
            title: this.title,
            iconHtml: this.iconHtml,
            width: Math.min(400, window.innerWidth - 16),
            height: Math.min(480, window.innerHeight - 80),
            content,
        });
    },
};


/* =====================================================
   APP: QUIZ NINJA STUDY ASSISTANT (manual practice only)
   ===================================================== */
Apps.quizninja = {
    iconHtml: '<span style="font-size:18px">🥷</span>',
    title: 'Quiz Ninja - Asisten Belajar',
    open() {
        const content = `
            <div class="app-content" style="height:100%;padding:0;background:#10111b;">
                <iframe title="Quiz Ninja Study Assistant" src="quiz-ninja/index.html"
                    style="width:100%;height:100%;border:0;display:block;background:#10111b;"
                    referrerpolicy="no-referrer"></iframe>
            </div>`;
        return WindowManager.create({
            id: 'quizninja', title: this.title, iconHtml: this.iconHtml,
            width: Math.min(560, window.innerWidth - 16),
            height: Math.min(720, window.innerHeight - 80), content,
        });
    },
};

/* =====================================================
   APP REGISTRY
   ===================================================== */
window.AppRegistry = {
    tiktok: Apps.tiktok,
    tentang: Apps.tentang,
    carapasang: Apps.carapasang,
    quizninja: Apps.quizninja,
};
