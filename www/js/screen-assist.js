/* =====================================================
   Asisten Layar (Screen Assist)
   - Memproses teks hasil scan secara otomatis: ringkasan AI dan/atau dibacakan suara.
   - Bisa dihentikan kapan saja (tombol Berhenti di jendela + pil melayang).
   - Tidak mengklik, tidak memilih jawaban, tidak mengirim apa pun ke situs/aplikasi lain.
   - Tidak mengubah main.js / bubble.js: hanya membungkus LightToolsBridge._fireScannedText.
   ===================================================== */
(function () {
    'use strict';

    const LS = {
        provider: 'sa_provider', key: 'sa_key', mode: 'sa_mode',
        idle: 'sa_idle_min', interval: 'sa_min_interval',
    };
    const MAX_CHARS = 3000;

    const st = {
        active: false,
        busy: false,
        lastHash: '',
        lastAt: 0,
        lastText: '',
        lastResult: '',
        status: 'Nonaktif',
        ctrl: null,          // AbortController untuk fetch yang sedang berjalan
        idleTimer: null,
        nativeTrigger: null, // fungsi pemicu scan native (opsional, lihat setNativeScanTrigger)
        triggerTimer: null,
        ui: null,
    };

    const get = (k, d) => { try { return localStorage.getItem(k) || d; } catch (e) { return d; } };
    const set = (k, v) => { try { localStorage.setItem(k, v); } catch (e) {} };
    const cfg = () => ({
        provider: get(LS.provider, get('qn_mobile_provider', 'openrouter')),
        key: get(LS.key, get('qn_mobile_key', '')),
        mode: get(LS.mode, 'both'), // summary | speak | both
        idleMin: Math.max(1, parseInt(get(LS.idle, '5'), 10) || 5),
        minInterval: Math.max(2, parseInt(get(LS.interval, '4'), 10) || 4),
    });

    function hash(s) {
        let h = 5381;
        for (let i = 0; i < s.length; i++) h = ((h << 5) + h + s.charCodeAt(i)) | 0;
        return String(h);
    }

    /* ---------- UI helpers ---------- */
    function setStatus(t) { st.status = t; render(); }

    function render() {
        const u = st.ui;
        if (u) {
            u.dot.style.background = st.active ? (st.busy ? '#FBBF24' : '#22C55E') : '#64748B';
            u.status.textContent = st.status;
            u.toggle.textContent = st.active ? '■ Berhenti' : '▶ Mulai';
            u.toggle.style.background = st.active ? '#EF4444' : '#10B981';
            u.result.textContent = st.lastResult || '(belum ada hasil)';
        }
        pill();
    }

    function pill() {
        let p = document.getElementById('sa-pill');
        if (!st.active) { if (p) p.remove(); return; }
        if (!p) {
            p = document.createElement('button');
            p.id = 'sa-pill';
            p.style.cssText = 'position:fixed;right:10px;bottom:64px;z-index:99999;padding:10px 14px;' +
                'border:none;border-radius:999px;background:#EF4444;color:#fff;font:600 13px sans-serif;' +
                'box-shadow:0 2px 10px rgba(0,0,0,.4);';
            p.addEventListener('click', () => stop('Dihentikan'));
            document.body.appendChild(p);
        }
        p.textContent = '● Asisten aktif — ■ Berhenti';
    }

    /* ---------- AI ---------- */
    function buildPrompt(text) {
        return 'Kamu asisten pembaca layar. Berikut teks yang terbaca dari layar pengguna. ' +
            'Ringkas dalam 1-2 kalimat bahasa Indonesia yang mudah didengar. ' +
            'Jika teks tampak berasal dari soal ujian/tes/CBT yang sedang berlangsung, jangan beri jawaban atau ' +
            'pilihan; cukup katakan bahwa kamu tidak membantu menjawab soal ujian. ' +
            'Jangan menyuruh pengguna melakukan klik atau tindakan apa pun.\n\nTeks layar:\n' + text;
    }

    async function askAI(prompt, signal) {
        const c = cfg();
        if (!c.key) throw new Error('API key belum diisi');
        let r, d;
        if (c.provider === 'gemini') {
            r = await fetch('https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=' + encodeURIComponent(c.key), {
                method: 'POST', signal, headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }], generationConfig: { maxOutputTokens: 300, temperature: 0.2 } })
            });
            d = await r.json();
            if (!r.ok) throw new Error((d.error && d.error.message) || 'Gemini ' + r.status);
            return ((d.candidates || [{}])[0].content || { parts: [] }).parts.map(p => p.text || '').join('\n').trim();
        }
        const url = c.provider === 'groq' ? 'https://api.groq.com/openai/v1/chat/completions' : 'https://openrouter.ai/api/v1/chat/completions';
        const model = c.provider === 'groq' ? 'llama-3.3-70b-versatile' : 'google/gemini-2.0-flash-exp:free';
        r = await fetch(url, {
            method: 'POST', signal,
            headers: { 'Authorization': 'Bearer ' + c.key, 'Content-Type': 'application/json' },
            body: JSON.stringify({ model, messages: [{ role: 'user', content: prompt }], max_tokens: 300, temperature: 0.2 })
        });
        d = await r.json();
        if (!r.ok) throw new Error((d.error && d.error.message) || 'Error ' + r.status);
        return (((d.choices || [{}])[0].message || {}).content || '').trim();
    }

    function speak(text) {
        if (!('speechSynthesis' in window) || !text) return;
        try {
            window.speechSynthesis.cancel();
            const u = new SpeechSynthesisUtterance(text);
            u.lang = 'id-ID';
            window.speechSynthesis.speak(u);
        } catch (e) { console.warn('[ScreenAssist] TTS gagal', e); }
    }

    /* ---------- Alur utama ---------- */
    function resetIdle() {
        clearTimeout(st.idleTimer);
        const m = cfg().idleMin;
        st.idleTimer = setTimeout(() => stop('Berhenti otomatis (tidak ada aktivitas ' + m + ' menit)'), m * 60000);
    }

    async function handle(raw) {
        const text = String(raw || '').replace(/\s+/g, ' ').trim().slice(0, MAX_CHARS);
        if (!text) return;
        const c = cfg();
        const h = hash(text), now = Date.now();
        if (h === st.lastHash) return;                           // teks sama: abaikan
        if (st.busy || now - st.lastAt < c.minInterval * 1000) return; // terlalu cepat / masih memproses
        st.lastHash = h; st.lastAt = now; st.lastText = text;
        resetIdle();

        if (c.mode === 'speak') {
            st.lastResult = text;
            setStatus('Membacakan teks layar');
            speak(text);
            return;
        }
        st.busy = true; st.ctrl = new AbortController();
        setStatus('Meminta ringkasan AI...');
        try {
            const out = await askAI(buildPrompt(text), st.ctrl.signal);
            if (!st.active) return; // dihentikan saat menunggu
            st.lastResult = out || '(AI tidak memberi jawaban)';
            if (c.mode === 'both') speak(st.lastResult);
            setStatus('Aktif — menunggu teks baru');
        } catch (e) {
            if (e.name === 'AbortError') return;
            st.lastResult = 'Gagal: ' + e.message;
            setStatus('Aktif — ada error, coba scan lagi');
        } finally {
            st.busy = false; st.ctrl = null; render();
        }
    }

    function start() {
        const c = cfg();
        if (c.mode !== 'speak' && !c.key) { setStatus('Isi API key dulu (atau pilih mode Suara saja)'); return false; }
        st.active = true; st.lastHash = '';
        resetIdle();
        if (st.nativeTrigger) {
            st.triggerTimer = setInterval(() => { try { st.nativeTrigger(); } catch (e) {} }, c.minInterval * 1000);
        }
        // Scan otomatis native (butuh APK dengan patch native-assist). Tanpa itu: scan manual lewat bubble.
        st.nativeAuto = false;
        try {
            if (window.AndroidBridge && AndroidBridge.startAutoScan) {
                const r = String(AndroidBridge.startAutoScan(String(c.minInterval)));
                if (r === 'ok') {
                    st.nativeAuto = true;
                    st.pollTimer = setInterval(pollNative, 1000);
                } else {
                    setStatus('Aktif (manual) — ' + r);
                    return true;
                }
            }
        } catch (e) { console.warn('[ScreenAssist] startAutoScan gagal', e); }
        setStatus(st.nativeAuto ? 'Aktif — scan layar otomatis' : 'Aktif — menunggu teks scan (manual)');
        return true;
    }

    function stop(reason) {
        st.active = false; st.busy = false;
        clearTimeout(st.idleTimer); clearInterval(st.triggerTimer); clearInterval(st.pollTimer);
        try { if (window.AndroidBridge && AndroidBridge.stopAutoScan) AndroidBridge.stopAutoScan(); } catch (e) {}
        st.nativeAuto = false;
        if (st.ctrl) { try { st.ctrl.abort(); } catch (e) {} st.ctrl = null; }
        try { window.speechSynthesis && window.speechSynthesis.cancel(); } catch (e) {}
        setStatus(reason || 'Nonaktif');
    }

    /* Ambil hasil scan otomatis dari native. Aksi lain dikembalikan ke handler aslinya. */
    function pollNative() {
        if (!st.active || !window.AndroidBridge || !AndroidBridge.getPendingAction) return;
        try {
            const raw = AndroidBridge.getPendingAction();
            if (!raw || raw === 'null') return;
            const a = JSON.parse(raw);
            if (a.type === 'scan') {
                if (window.LightToolsBridge) LightToolsBridge._fireScannedText(a.text, a.target);
            } else if (a.type === 'feature' && window.LightToolsBridge && LightToolsBridge._fireOpenFeature) {
                LightToolsBridge._fireOpenFeature(a.feature);
            }
        } catch (e) { console.warn('[ScreenAssist] poll error', e); }
    }

    /* ---------- Pembungkus event scan (tanpa mengubah main.js) ---------- */
    function install() {
        const B = window.LightToolsBridge;
        if (!B || B._saWrapped) return;
        const orig = B._fireScannedText;
        B._fireScannedText = function (text, target) {
            if (st.active) { handle(text); return; } // mode asisten aktif: jangan buka Browser/Translate
            if (target === 'assist') return;         // sisa hasil scan otomatis setelah asisten dihentikan: buang
            return orig.call(B, text, target);
        };
        B._saWrapped = true;
    }

    /* ---------- Jendela ---------- */
    const Assist = {
        iconHtml: '<svg viewBox="0 0 24 24" width="20" height="20"><circle cx="12" cy="12" r="9" fill="#10B981"/><path d="M8 12h8M12 8v8" stroke="#fff" stroke-width="2"/></svg>',
        title: 'Asisten Layar',
        open() {
            const c = cfg();
            const content = `
            <div class="app-content" style="padding:14px;overflow:auto;color:#E2E8F0;font-size:13px;">
              <div style="display:flex;align-items:center;gap:8px;margin-bottom:10px;">
                <span id="sa-dot" style="width:12px;height:12px;border-radius:50%;background:#64748B;display:inline-block"></span>
                <span id="sa-status" style="flex:1">Nonaktif</span>
              </div>
              <button id="sa-toggle" style="width:100%;padding:14px;border:none;border-radius:10px;color:#fff;font-size:16px;font-weight:700;background:#10B981">▶ Mulai</button>
              <div style="margin:14px 0 4px;font-weight:600">Hasil terakhir</div>
              <div id="sa-result" style="white-space:pre-wrap;background:rgba(0,0,0,.25);border-radius:8px;padding:10px;min-height:48px">(belum ada hasil)</div>
              <div style="margin:14px 0 4px;font-weight:600">Pengaturan</div>
              <label>Keluaran</label>
              <select id="sa-mode" style="width:100%;padding:8px;margin:4px 0 8px">
                <option value="both">Ringkasan AI + dibacakan</option>
                <option value="summary">Ringkasan AI saja</option>
                <option value="speak">Baca teks layar saja (tanpa AI)</option>
              </select>
              <label>Penyedia AI</label>
              <select id="sa-provider" style="width:100%;padding:8px;margin:4px 0 8px">
                <option value="openrouter">OpenRouter</option><option value="gemini">Gemini</option><option value="groq">Groq</option>
              </select>
              <label>API key (disimpan di perangkat ini)</label>
              <input id="sa-key" type="password" style="width:100%;padding:8px;margin:4px 0 8px" autocomplete="off">
              <label>Berhenti otomatis jika tidak ada teks baru (menit)</label>
              <input id="sa-idle" type="number" min="1" max="60" style="width:100%;padding:8px;margin:4px 0 8px">
              <label>Jeda minimum antar proses (detik)</label>
              <input id="sa-int" type="number" min="2" max="60" style="width:100%;padding:8px;margin:4px 0 8px">
              <div style="font-size:11px;color:#94A3B8;line-height:1.5;margin-top:6px">
                Teks yang di-scan dikirim ke penyedia AI pilihanmu. Hindari scan layar berisi chat pribadi, perbankan, atau OTP.
                Asisten ini hanya merangkum/membacakan: tidak mengklik apa pun dan tidak membantu menjawab soal ujian.
                Dengan APK yang sudah dipatch, layar discan otomatis (aplikasi perbankan, chat, dan ujian dikecualikan). Tanpa patch, scan tetap dipicu manual dari bubble.
              </div>
            </div>`;
            return WindowManager.create({
                id: 'assist', title: this.title, iconHtml: this.iconHtml,
                width: Math.min(420, window.innerWidth - 16),
                height: Math.min(560, window.innerHeight - 80),
                content,
                onReady: (body) => {
                    const q = s => body.querySelector(s);
                    st.ui = { dot: q('#sa-dot'), status: q('#sa-status'), toggle: q('#sa-toggle'), result: q('#sa-result') };
                    q('#sa-mode').value = c.mode; q('#sa-provider').value = c.provider;
                    q('#sa-key').value = c.key; q('#sa-idle').value = c.idleMin; q('#sa-int').value = c.minInterval;
                    const bind = (sel, key) => q(sel).addEventListener('change', e => set(key, e.target.value.trim()));
                    bind('#sa-mode', LS.mode); bind('#sa-provider', LS.provider); bind('#sa-key', LS.key);
                    bind('#sa-idle', LS.idle); bind('#sa-int', LS.interval);
                    q('#sa-toggle').addEventListener('click', () => { st.active ? stop('Dihentikan') : start(); });
                    render();
                },
            });
        },
    };

    window.ScreenAssist = {
        start, stop, isActive: () => st.active,
        /**
         * Hook opsional: daftarkan fungsi yang memicu scan native secara berkala selama asisten aktif.
         * Belum dipakai: method native untuk memicu scan belum terverifikasi (lihat docs/FORENSIC-NATIVE-MAP-ID.md).
         */
        setNativeScanTrigger(fn) { st.nativeTrigger = typeof fn === 'function' ? fn : null; },
    };
    if (typeof Apps !== 'undefined') Apps.assist = Assist;
    if (window.AppRegistry) window.AppRegistry.assist = Assist;
    install();
    // Hentikan suara & proses jika app ditutup/disembunyikan lama
    window.addEventListener('pagehide', () => stop('Dihentikan'));
})();
