/* =====================================================
   Floating Zero 2 - Window Manager
   Handles window creation, dragging, focus, minimize, maximize, close
   ===================================================== */

const WindowManager = (function() {
    const container = () => document.getElementById('windows-container');
    const taskbarApps = () => document.getElementById('taskbar-apps');

    const windows = new Map(); // id -> { el, title, icon, state, taskbarEl }
    let zIndex = 100;
    let activeId = null;
    let nextId = 1;

    // Event system for external listeners
    const listeners = {
        focus: [],
        close: [],
        open: [],
        minimize: [],
    };

    function emit(event, payload) {
        (listeners[event] || []).forEach(fn => {
            try { fn(payload); } catch (e) { console.error(e); }
        });
    }

    function on(event, fn) {
        if (!listeners[event]) listeners[event] = [];
        listeners[event].push(fn);
    }
    function createWindow(config) {
        const id = config.id || ('win-' + nextId++);

        // If app is single-instance and already open, just focus it
        if (config.singleInstance !== false && windows.has(id)) {
            const existing = windows.get(id);
            if (existing.state === 'minimized') {
                restoreWindow(id);
            }
            focusWindow(id);
            return id;
        }

        const tpl = document.getElementById('window-template');
        const frag = tpl.content.cloneNode(true);
        const winEl = frag.querySelector('.window');

        // Default size and position
        const width = config.width || Math.min(360, window.innerWidth - 32);
        const height = config.height || Math.min(520, window.innerHeight - 100);
        const offset = (windows.size % 6) * 24;
        const x = config.x !== undefined ? config.x : Math.max(8, (window.innerWidth - width) / 2 - 60 + offset);
        const y = config.y !== undefined ? config.y : Math.max(8, (window.innerHeight - height - 56) / 2 - 40 + offset);

        winEl.style.left = x + 'px';
        winEl.style.top = y + 'px';
        winEl.style.width = width + 'px';
        winEl.style.height = height + 'px';
        winEl.style.zIndex = ++zIndex;

        // Title bar
        const titleText = winEl.querySelector('.window-title-text');
        const titleIcon = winEl.querySelector('.window-icon');
        titleText.textContent = config.title || 'Window';
        if (config.iconHtml) {
            titleIcon.innerHTML = config.iconHtml;
        }

        // Body content
        const body = winEl.querySelector('.window-body');
        if (typeof config.content === 'string') {
            body.innerHTML = config.content;
        } else if (config.content instanceof HTMLElement) {
            body.appendChild(config.content);
        }

        // Window controls
        winEl.querySelector('.window-close').addEventListener('click', (e) => {
            e.stopPropagation();
            closeWindow(id);
        });
        winEl.querySelector('.window-minimize').addEventListener('click', (e) => {
            e.stopPropagation();
            minimizeWindow(id);
        });
        const maxBtn = winEl.querySelector('.window-maximize');
        maxBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleMaximize(id);
        });

        // Double-tap title bar to maximize
        const titlebar = winEl.querySelector('.window-titlebar');
        let lastTap = 0;
        titlebar.addEventListener('click', (e) => {
            const now = Date.now();
            if (now - lastTap < 300) {
                toggleMaximize(id);
            }
            lastTap = now;
        });

        // Focus on tap
        winEl.addEventListener('pointerdown', () => focusWindow(id), true);

        // Dragging
        makeDraggable(winEl, titlebar, id);

        // Resizing (handle at bottom-right corner)
        const resizeHandle = document.createElement('div');
        resizeHandle.className = 'window-resize-handle';
        winEl.appendChild(resizeHandle);
        makeResizable(winEl, resizeHandle, id);

        // Floating close button DIHAPUS

        container().appendChild(winEl);

        // Create taskbar entry
        const taskbarEl = document.createElement('div');
        taskbarEl.className = 'taskbar-app';
        taskbarEl.innerHTML = config.iconHtml || '';
        taskbarEl.addEventListener('click', () => {
            const w = windows.get(id);
            if (!w) return;
            if (w.state === 'minimized') {
                restoreWindow(id);
            } else if (activeId === id) {
                minimizeWindow(id);
            } else {
                focusWindow(id);
            }
        });
        taskbarApps().appendChild(taskbarEl);

        windows.set(id, {
            el: winEl,
            title: config.title,
            iconHtml: config.iconHtml,
            state: 'normal',
            taskbarEl: taskbarEl,
            prevRect: null,
            onReady: config.onReady,
        });

        focusWindow(id);

        // Call onReady after the element is in the DOM
        if (config.onReady) {
            requestAnimationFrame(() => {
                config.onReady(body, id);
            });
        }

        return id;
    }

    function makeDraggable(winEl, handle, id) {
        let startX, startY, startLeft, startTop;
        let dragging = false;
        let pointerId = null;
        let pendingFrame = null;
        let pendingX = 0, pendingY = 0;
        let winWidth = 0, winHeight = 0;

        function applyTransform() {
            pendingFrame = null;
            // Use translate3d for GPU-accelerated, no-layout-reflow movement
            winEl.style.transform = `translate3d(${pendingX}px, ${pendingY}px, 0)`;
        }

        function onPointerDown(e) {
            // Don't drag if clicking on a button
            if (e.target.closest('.window-btn')) return;
            // Don't drag if maximized
            if (winEl.classList.contains('maximized')) return;
            // Only primary button / touch
            if (e.button !== undefined && e.button !== 0) return;

            dragging = true;
            pointerId = e.pointerId;
            startX = e.clientX;
            startY = e.clientY;
            startLeft = parseInt(winEl.style.left, 10) || 0;
            startTop = parseInt(winEl.style.top, 10) || 0;
            winWidth = winEl.offsetWidth;
            winHeight = winEl.offsetHeight;
            pendingX = 0;
            pendingY = 0;

            focusWindow(id);
            winEl.classList.add('dragging');

            try { handle.setPointerCapture(e.pointerId); } catch(_) {}
            e.preventDefault();
        }

        function onPointerMove(e) {
            if (!dragging) return;
            // Coalesced events for smoother movement on high-refresh displays
            const events = (e.getCoalescedEvents && e.getCoalescedEvents().length > 0)
                ? e.getCoalescedEvents()
                : [e];
            const lastEvent = events[events.length - 1];

            const dx = lastEvent.clientX - startX;
            const dy = lastEvent.clientY - startY;
            let newX = startLeft + dx;
            let newY = startTop + dy;
            // Constrain to viewport
            const maxX = window.innerWidth - 40;
            const maxY = window.innerHeight - 100;
            newX = Math.max(-winWidth + 60, Math.min(maxX, newX));
            newY = Math.max(0, Math.min(maxY, newY));

            // Compute delta from startLeft/startTop (transform relative to original position)
            pendingX = newX - startLeft;
            pendingY = newY - startTop;

            // Throttle updates to animation frame for smoothness
            if (pendingFrame === null) {
                pendingFrame = requestAnimationFrame(applyTransform);
            }
        }

        function onPointerUp(e) {
            if (!dragging) return;
            dragging = false;

            // Cancel any pending frame
            if (pendingFrame !== null) {
                cancelAnimationFrame(pendingFrame);
                pendingFrame = null;
            }

            // Commit transform to actual left/top, then clear transform
            // so the window keeps its new position permanently
            const computedLeft = startLeft + pendingX;
            const computedTop = startTop + pendingY;
            winEl.style.left = computedLeft + 'px';
            winEl.style.top = computedTop + 'px';
            winEl.style.transform = '';
            winEl.classList.remove('dragging');

            try { handle.releasePointerCapture(pointerId); } catch(_) {}
            pointerId = null;
        }

        handle.addEventListener('pointerdown', onPointerDown);
        handle.addEventListener('pointermove', onPointerMove, { passive: false });
        handle.addEventListener('pointerup', onPointerUp);
        handle.addEventListener('pointercancel', onPointerUp);
    }

    function makeResizable(winEl, handle, id) {
        let startX, startY, startW, startH, startLeft, startTop;
        let resizing = false;
        let pointerId = null;
        let pendingFrame = null;
        let pendingW = 0, pendingH = 0;

        function applyResize() {
            pendingFrame = null;
            winEl.style.width = pendingW + 'px';
            winEl.style.height = pendingH + 'px';
        }

        function onPointerDown(e) {
            if (winEl.classList.contains('maximized')) return;
            if (e.button !== undefined && e.button !== 0) return;
            resizing = true;
            pointerId = e.pointerId;
            startX = e.clientX;
            startY = e.clientY;
            startW = winEl.offsetWidth;
            startH = winEl.offsetHeight;
            startLeft = parseInt(winEl.style.left, 10) || 0;
            startTop = parseInt(winEl.style.top, 10) || 0;
            pendingW = startW;
            pendingH = startH;
            focusWindow(id);
            winEl.classList.add('resizing');
            try { handle.setPointerCapture(e.pointerId); } catch(_) {}
            e.preventDefault();
            e.stopPropagation();
        }

        function onPointerMove(e) {
            if (!resizing) return;
            const events = (e.getCoalescedEvents && e.getCoalescedEvents().length > 0)
                ? e.getCoalescedEvents()
                : [e];
            const lastEvent = events[events.length - 1];
            const dx = lastEvent.clientX - startX;
            const dy = lastEvent.clientY - startY;
            const minW = 240;
            const minH = 180;
            const maxW = window.innerWidth - startLeft - 4;
            const maxH = window.innerHeight - 56 - startTop - 4;
            pendingW = Math.max(minW, Math.min(maxW, startW + dx));
            pendingH = Math.max(minH, Math.min(maxH, startH + dy));
            if (pendingFrame === null) {
                pendingFrame = requestAnimationFrame(applyResize);
            }
        }

        function onPointerUp(e) {
            if (!resizing) return;
            resizing = false;
            if (pendingFrame !== null) {
                cancelAnimationFrame(pendingFrame);
                pendingFrame = null;
                // Apply final size
                winEl.style.width = pendingW + 'px';
                winEl.style.height = pendingH + 'px';
            }
            winEl.classList.remove('resizing');
            try { handle.releasePointerCapture(pointerId); } catch(_) {}
            pointerId = null;
        }

        handle.addEventListener('pointerdown', onPointerDown);
        handle.addEventListener('pointermove', onPointerMove, { passive: false });
        handle.addEventListener('pointerup', onPointerUp);
        handle.addEventListener('pointercancel', onPointerUp);
    }

    // Show floating close button when window body is scrolled down,
    // hide when scrolled back to top.
    function attachScrollClose(winEl, body, floatingClose) {
        let hideTimer = null;
        const showClose = () => {
            floatingClose.classList.remove('hidden');
            floatingClose.classList.add('visible');
            clearTimeout(hideTimer);
            // Auto-hide after 2.5s of no scroll
            hideTimer = setTimeout(() => {
                floatingClose.classList.remove('visible');
                setTimeout(() => floatingClose.classList.add('hidden'), 200);
            }, 2500);
        };
        const hideClose = () => {
            clearTimeout(hideTimer);
            floatingClose.classList.remove('visible');
            setTimeout(() => floatingClose.classList.add('hidden'), 200);
        };

        // Listen for scroll events on body and any scrollable descendant
        // (including iframes via their wrapper containers)
        body.addEventListener('scroll', () => {
            if (body.scrollTop > 20) showClose();
            else hideClose();
        }, true);

        // Also detect scroll on internal scrollable elements (like browser-quick-links, draw-canvas-wrap, etc)
        const observer = new MutationObserver(() => {
            body.querySelectorAll('*').forEach(el => {
                if (el._scrollListenerAttached) return;
                if (el === body) return;
                try {
                    el.addEventListener('scroll', () => {
                        if (el.scrollTop > 20) showClose();
                        else hideClose();
                    }, { passive: true });
                    el._scrollListenerAttached = true;
                } catch(_) {}
            });
        });
        observer.observe(body, { childList: true, subtree: true });

        // Iframe load detection — iframes don't bubble scroll events,
        // but we can show the close button when iframe is present + window has been scrolled
        // We'll just show the close button on any pointer interaction inside the body when iframe exists
        body.addEventListener('pointerdown', () => {
            const iframe = body.querySelector('iframe');
            if (iframe) {
                // If there's an iframe, always show the floating close button briefly
                showClose();
            }
        }, true);

        // Hide when window is closed or minimized
        winEl.addEventListener('pointerdown', () => {
            // Bring close button to front when window is focused
            floatingClose.style.zIndex = '99999';
        });
    }

    function focusWindow(id) {
        if (activeId === id) return;
        activeId = id;
        windows.forEach((w, wid) => {
            if (wid === id) {
                w.el.style.zIndex = ++zIndex;
                w.taskbarEl.classList.add('active');
            } else {
                w.taskbarEl.classList.remove('active');
            }
        });
        emit('focus', id);
    }

    function closeWindow(id) {
        const w = windows.get(id);
        if (!w) return;
        w.el.classList.add('closing');
        setTimeout(() => {
            w.el.remove();
            w.taskbarEl.remove();
            windows.delete(id);
            if (activeId === id) {
                activeId = null;
                // Auto-focus the next topmost window (highest z-index)
                let nextId = null;
                let nextZ = -1;
                windows.forEach((w, wid) => {
                    if (w.state === 'minimized') return;
                    const z = parseInt(w.el.style.zIndex, 10) || 0;
                    if (z > nextZ) {
                        nextZ = z;
                        nextId = wid;
                    }
                });
                if (nextId) {
                    // Use direct assignment to avoid re-entering focusWindow's emit
                    // and set activeId, then emit properly
                    activeId = nextId;
                    windows.forEach((w2, wid2) => {
                        w2.taskbarEl.classList.toggle('active', wid2 === nextId);
                    });
                    emit('focus', nextId);
                } else {
                    emit('focus', null);
                }
            }
            emit('close', id);
        }, 150);
    }

    function minimizeWindow(id) {
        const w = windows.get(id);
        if (!w) return;
        w.state = 'minimized';
        w.el.classList.add('minimized');
        w.taskbarEl.classList.remove('active');
        if (activeId === id) {
            activeId = null;
            emit('focus', null);
        }
        emit('minimize', id);
    }

    function restoreWindow(id) {
        const w = windows.get(id);
        if (!w) return;
        w.state = w.el.classList.contains('maximized') ? 'maximized' : 'normal';
        w.el.classList.remove('minimized');
        focusWindow(id);
    }

    function toggleMaximize(id) {
        const w = windows.get(id);
        if (!w) return;
        if (w.el.classList.contains('maximized')) {
            // Restore
            w.el.classList.remove('maximized');
            if (w.prevRect) {
                w.el.style.left = w.prevRect.left + 'px';
                w.el.style.top = w.prevRect.top + 'px';
                w.el.style.width = w.prevRect.width + 'px';
                w.el.style.height = w.prevRect.height + 'px';
            }
            w.state = 'normal';
        } else {
            // Save current rect
            w.prevRect = {
                left: parseInt(w.el.style.left, 10) || 0,
                top: parseInt(w.el.style.top, 10) || 0,
                width: parseInt(w.el.style.width, 10) || 0,
                height: parseInt(w.el.style.height, 10) || 0,
            };
            w.el.classList.add('maximized');
            w.state = 'maximized';
        }
        focusWindow(id);
    }

    function getActiveWindow() {
        return activeId ? windows.get(activeId) : null;
    }

    function getWindow(id) {
        return windows.get(id);
    }

    function closeAll() {
        Array.from(windows.keys()).forEach(closeWindow);
    }

    function getActiveWindowId() {
        return activeId;
    }

    function hasOpenWindows() {
        return windows.size > 0;
    }

    return {
        create: createWindow,
        close: closeWindow,
        minimize: minimizeWindow,
        restore: restoreWindow,
        toggleMaximize,
        focus: focusWindow,
        get: getWindow,
        active: getActiveWindow,
        activeId: getActiveWindowId,
        hasOpen: hasOpenWindows,
        on,
        closeAll,
    };
})();
