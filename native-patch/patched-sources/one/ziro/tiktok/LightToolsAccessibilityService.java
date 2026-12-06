package floating.one.ziro.tiktok;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService$TakeScreenshotCallback;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

/* JADX INFO: loaded from: classes.dex */
public class LightToolsAccessibilityService extends AccessibilityService {
    public static final String EXTRA_FEATURE = "open_feature";
    public static final String EXTRA_TARGET = "target_browser";
    public static final String EXTRA_TEXT = "scanned_text";
    private static final String TAG = "LightToolsA11y";
    private static LightToolsAccessibilityService instance;
    public static Map<String, String> sScanModes = new ConcurrentHashMap();
    private BubbleManager bubbleManager;
    private Handler bubbleWatchdog;
    private FrameManager frameManager;
    private BroadcastReceiver scanModeReceiver;
    private BubbleConfig config = new BubbleConfig();
    private List<String> enabledFeatures = new ArrayList();
    private String pendingTarget = "google_search";

    public static class BubbleConfig {
        public int shape = 0;
        public float alpha = 0.4f;
        public float scale = 1.0f;
        public int edgeMargin = 16;
        public boolean autoHide = true;
        public int autoHideDelay = 2000;
        public int customColor = 0;
        public boolean showLabels = false;
        public int menuSize = 24;
        public int panelSize = 100;
        public int menuOpacity = 100;
        public int frameBorderOpacity = 100;
        public int panelOpacity = 100;
    }

    private static long nextDelay0() {
        return 5000L;
    }

    @Override // android.accessibilityservice.AccessibilityService
    public void onAccessibilityEvent(AccessibilityEvent accessibilityEvent) {
    }

    @Override // android.accessibilityservice.AccessibilityService
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "Service connected");
        instance = this;
        AccessibilityServiceInfo serviceInfo = getServiceInfo();
        if (serviceInfo != null) {
            serviceInfo.flags = 81;
            serviceInfo.eventTypes = -1;
            serviceInfo.feedbackType = 16;
            serviceInfo.notificationTimeout = 100L;
            setServiceInfo(serviceInfo);
        }
        try {
            SharedPreferences sharedPreferences = getSharedPreferences("lighttools_prefs", 0);
            sScanModes.put("google_search", sharedPreferences.getString("scan_mode_google_search", "text"));
            sScanModes.put("google_ai", sharedPreferences.getString("scan_mode_google_ai", "text"));
            sScanModes.put("translate", sharedPreferences.getString("scan_mode_translate", "text"));
            Log.i(TAG, "Loaded scan modes: " + sScanModes);
        } catch (Throwable th) {
            Log.w(TAG, "Failed to load scan modes", th);
        }
        try {
            this.scanModeReceiver = new BroadcastReceiver() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService.1
                @Override // android.content.BroadcastReceiver
                public void onReceive(Context context, Intent intent) {
                    String stringExtra = intent.getStringExtra("target");
                    String stringExtra2 = intent.getStringExtra("mode");
                    if (stringExtra == null || stringExtra2 == null) {
                        return;
                    }
                    LightToolsAccessibilityService.sScanModes.put(stringExtra, stringExtra2);
                    Log.i(LightToolsAccessibilityService.TAG, "Scan mode updated via broadcast: " + stringExtra + "=" + stringExtra2);
                }
            };
            IntentFilter intentFilter = new IntentFilter("floating.one.ziro.tiktok.SCAN_MODE_CHANGED");
            if (Build.VERSION.SDK_INT >= 26) {
                registerReceiver(this.scanModeReceiver, intentFilter, 4);
            } else {
                registerReceiver(this.scanModeReceiver, intentFilter);
            }
            Log.i(TAG, "Scan mode broadcast receiver registered");
        } catch (Throwable th2) {
            Log.w(TAG, "Failed to register scan mode receiver", th2);
        }
        this.bubbleManager = new BubbleManager(this, this.config);
        this.frameManager = new FrameManager(this);
        try {
            SharedPreferences sharedPreferences2 = getSharedPreferences("lighttools_prefs", 0);
            BubbleConfig bubbleConfig = new BubbleConfig();
            bubbleConfig.shape = sharedPreferences2.getInt("shape", 0);
            bubbleConfig.alpha = sharedPreferences2.getFloat("alpha", 0.4f);
            bubbleConfig.scale = sharedPreferences2.getFloat("scale", 1.0f);
            bubbleConfig.edgeMargin = sharedPreferences2.getInt("edgeMargin", 16);
            bubbleConfig.autoHide = sharedPreferences2.getBoolean("autoHide", true);
            bubbleConfig.autoHideDelay = sharedPreferences2.getInt("autoHideDelay", 2000);
            bubbleConfig.customColor = sharedPreferences2.getInt("customColor", 0);
            bubbleConfig.showLabels = sharedPreferences2.getBoolean("showLabels", false);
            bubbleConfig.menuSize = sharedPreferences2.getInt("menuSize", 24);
            bubbleConfig.panelSize = sharedPreferences2.getInt("panelSize", 100);
            bubbleConfig.menuOpacity = sharedPreferences2.getInt("menuOpacity", 100);
            bubbleConfig.frameBorderOpacity = sharedPreferences2.getInt("frameBorderOpacity", 100);
            bubbleConfig.panelOpacity = sharedPreferences2.getInt("panelOpacity", 100);
            this.config = bubbleConfig;
            this.bubbleManager.updateConfig(bubbleConfig);
            String string = sharedPreferences2.getString("enabled_features", "google_search,google_ai,translate,gallery,camera");
            ArrayList arrayList = new ArrayList();
            for (String str : string.split(",")) {
                if (!str.trim().isEmpty()) {
                    arrayList.add(str.trim());
                }
            }
            setEnabledFeatures(arrayList);
        } catch (Throwable th3) {
            Log.w(TAG, "Failed to restore config on connect", th3);
        }
        if (getSharedPreferences("lighttools_prefs", 0).getBoolean("user_hid_bubble", false)) {
            Log.i(TAG, "Bubble not auto-shown (user hid it)");
        } else {
            this.bubbleManager.show();
            Log.i(TAG, "Auto-show bubble on service connect");
        }
        startBubbleWatchdog();
        BubbleReviveReceiver.scheduleNext(getApplicationContext(), 300000L);
    }

    public void reviveBubbleIfAllowed() {
        try {
            if (getSharedPreferences("lighttools_prefs", 0).getBoolean("user_hid_bubble", false)) {
                Log.i(TAG, "Revive skipped (user hid bubble)");
                return;
            }
            if (this.bubbleManager == null) {
                this.bubbleManager = new BubbleManager(this, this.config);
            }
            if (this.bubbleManager.isBubbleShown()) {
                return;
            }
            this.bubbleManager.show();
            Log.i(TAG, "Bubble revived by alarm");
        } catch (Throwable th) {
            Log.w(TAG, "reviveBubbleIfAllowed failed", th);
        }
    }

    @Override // android.app.Service
    public void onTaskRemoved(Intent intent) {
        super.onTaskRemoved(intent);
        Log.w(TAG, "Task removed from recents — reviving bubble");
        try {
            if (!getSharedPreferences("lighttools_prefs", 0).getBoolean("user_hid_bubble", false)) {
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda10
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m257xbffc3eb3();
                    }
                }, 1500L);
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda4
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m258xe59047b4();
                    }
                }, 4000L);
            }
            BubbleReviveReceiver.scheduleNext(getApplicationContext(), 60000L);
        } catch (Throwable th) {
            Log.w(TAG, "onTaskRemoved revive failed", th);
        }
    }

    /* JADX INFO: renamed from: lambda$onTaskRemoved$0$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m257xbffc3eb3() {
        try {
            if (instance != null) {
                reviveBubbleIfAllowed();
            }
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: renamed from: lambda$onTaskRemoved$1$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m258xe59047b4() {
        try {
            if (instance != null) {
                reviveBubbleIfAllowed();
            }
        } catch (Throwable unused) {
        }
    }

    private void startBubbleWatchdog() {
        stopBubbleWatchdog();
        final Handler handler = new Handler(Looper.getMainLooper());
        this.bubbleWatchdog = handler;
        handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService.2
            long nextDelay = 5000;

            @Override // java.lang.Runnable
            public void run() {
                try {
                    if (LightToolsAccessibilityService.this.bubbleManager == null) {
                        return;
                    }
                    if (!LightToolsAccessibilityService.this.getSharedPreferences("lighttools_prefs", 0).getBoolean("user_hid_bubble", false) && !LightToolsAccessibilityService.this.bubbleManager.isBubbleShown()) {
                        Log.w(LightToolsAccessibilityService.TAG, "Watchdog: bubble missing — re-showing");
                        LightToolsAccessibilityService.this.bubbleManager.show();
                    }
                } catch (Throwable th) {
                    Log.w(LightToolsAccessibilityService.TAG, "Watchdog error", th);
                }
                long j = this.nextDelay;
                if (j < 30000) {
                    this.nextDelay = j == 5000 ? 15000L : 30000L;
                }
                handler.postDelayed(this, this.nextDelay);
            }
        }, nextDelay0());
    }

    private void stopBubbleWatchdog() {
        Handler handler = this.bubbleWatchdog;
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
            this.bubbleWatchdog = null;
        }
    }

    @Override // android.accessibilityservice.AccessibilityService
    public void onInterrupt() {
        Log.w(TAG, "interrupted");
    }

    @Override // android.app.Service
    public void onDestroy() {
        super.onDestroy();
        stopAssistScanInternal();
        stopBubbleWatchdog();
        BubbleManager bubbleManager = this.bubbleManager;
        if (bubbleManager != null) {
            bubbleManager.hide();
        }
        FrameManager frameManager = this.frameManager;
        if (frameManager != null) {
            frameManager.hide();
        }
        BroadcastReceiver broadcastReceiver = this.scanModeReceiver;
        if (broadcastReceiver != null) {
            try {
                unregisterReceiver(broadcastReceiver);
            } catch (Throwable unused) {
            }
            this.scanModeReceiver = null;
        }
        instance = null;
        try {
            BubbleReviveReceiver.scheduleNext(getApplicationContext(), 15000L);
        } catch (Throwable unused2) {
        }
    }

    // ===== Mode Asisten: scan layar berkala. Dimulai & dihentikan oleh pengguna. =====
    private Handler assistHandler;
    private Runnable assistTick;
    private boolean assistOn = false;
    private int assistLastHash = 0;
    private long assistIntervalMs = 4000L;
    private long assistLastChangeAt = 0L;
    private static final long ASSIST_IDLE_STOP_MS = 300000L;
    private static final int ASSIST_MAX_CHARS = 6000;
    // Paket yang TIDAK PERNAH discan (pencocokan substring, huruf kecil). Pengguna bisa menambah lewat setAssistExcluded().
    private static final String[] ASSIST_DEFAULT_BLOCK = {
        "systemui", "bank", "dana", "ovo", "gopay", "shopeepay", "wallet", "authenticator", "otp", "password",
        "whatsapp", "telegram", "messaging", "messenger", "signal",
        "exam", "cbt", "ujian", "safeexam", "ch.ethz.seb"
    };

    public boolean isAssistScanning() {
        return assistOn;
    }

    public void startAssistScan(int i) {
        if (i < 2) {
            i = 2;
        }
        if (i > 60) {
            i = 60;
        }
        stopAssistScanInternal();
        this.assistIntervalMs = i * 1000L;
        this.assistOn = true;
        this.assistLastHash = 0;
        this.assistLastChangeAt = System.currentTimeMillis();
        this.assistHandler = new Handler(Looper.getMainLooper());
        this.assistTick = new Runnable() {
            @Override
            public void run() {
                LightToolsAccessibilityService.this.assistTickRun();
            }
        };
        this.assistHandler.postDelayed(this.assistTick, 800L);
        Toast.makeText(this, "Asisten scan layar AKTIF", 0).show();
        Log.i(TAG, "Assist scan started, interval=" + this.assistIntervalMs);
    }

    public void stopAssistScan() {
        boolean z = this.assistOn;
        stopAssistScanInternal();
        if (z) {
            Toast.makeText(this, "Asisten scan layar berhenti", 0).show();
        }
    }

    private void stopAssistScanInternal() {
        this.assistOn = false;
        Handler handler = this.assistHandler;
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
            this.assistHandler = null;
        }
        this.assistTick = null;
    }

    private void assistTickRun() {
        if (!this.assistOn) {
            return;
        }
        try {
            String strCollectAssistText = collectAssistText();
            long jCurrentTimeMillis = System.currentTimeMillis();
            if (strCollectAssistText.length() > 0 && strCollectAssistText.hashCode() != this.assistLastHash) {
                this.assistLastHash = strCollectAssistText.hashCode();
                this.assistLastChangeAt = jCurrentTimeMillis;
                MainActivity.deliverAssistText(strCollectAssistText);
            } else if (jCurrentTimeMillis - this.assistLastChangeAt > ASSIST_IDLE_STOP_MS) {
                stopAssistScan();
                return;
            }
        } catch (Throwable th) {
            Log.w(TAG, "assistTick error", th);
        }
        Handler handler = this.assistHandler;
        if (handler == null || !this.assistOn) {
            return;
        }
        handler.postDelayed(this.assistTick, this.assistIntervalMs);
    }

    private boolean isAssistBlocked(CharSequence charSequence) {
        if (charSequence == null) {
            return true;
        }
        String lowerCase = charSequence.toString().toLowerCase();
        if (lowerCase.equals(getPackageName().toLowerCase())) {
            return true;
        }
        for (String str : ASSIST_DEFAULT_BLOCK) {
            if (lowerCase.contains(str)) {
                return true;
            }
        }
        String string = getSharedPreferences("lighttools_prefs", 0).getString("assist_excluded", "");
        if (string != null) {
            for (String str2 : string.split(",")) {
                String strTrim = str2.trim().toLowerCase();
                if (!strTrim.isEmpty() && lowerCase.contains(strTrim)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String collectAssistText() {
        StringBuilder sb = new StringBuilder();
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null) {
            return "";
        }
        for (AccessibilityWindowInfo accessibilityWindowInfo : windows) {
            if (accessibilityWindowInfo != null && accessibilityWindowInfo.getType() != 4) {
                AccessibilityNodeInfo root = accessibilityWindowInfo.getRoot();
                if (root != null) {
                    if (!isAssistBlocked(root.getPackageName())) {
                        collectAssistNode(root, sb, 0, new int[]{0});
                    }
                    root.recycle();
                }
            }
            if (sb.length() >= ASSIST_MAX_CHARS) {
                break;
            }
        }
        String strTrim = sb.toString().trim();
        return strTrim.length() > ASSIST_MAX_CHARS ? strTrim.substring(0, ASSIST_MAX_CHARS) : strTrim;
    }

    private void collectAssistNode(AccessibilityNodeInfo accessibilityNodeInfo, StringBuilder sb, int i, int[] iArr) {
        if (accessibilityNodeInfo == null || i > 40 || iArr[0] > 1500 || sb.length() >= ASSIST_MAX_CHARS) {
            return;
        }
        iArr[0] = iArr[0] + 1;
        if (!accessibilityNodeInfo.isVisibleToUser()) {
            return;
        }
        if (!accessibilityNodeInfo.isPassword()) {
            CharSequence text = accessibilityNodeInfo.getText();
            if (text != null && text.length() > 0) {
                sb.append(text).append('\n');
            }
        }
        int childCount = accessibilityNodeInfo.getChildCount();
        for (int i2 = 0; i2 < childCount; i2++) {
            AccessibilityNodeInfo child = accessibilityNodeInfo.getChild(i2);
            if (child != null) {
                collectAssistNode(child, sb, i + 1, iArr);
                child.recycle();
            }
        }
    }

    public static boolean isEnabled() {
        return instance != null;
    }

    public static LightToolsAccessibilityService getInstance() {
        return instance;
    }

    public void updateConfig(BubbleConfig bubbleConfig) {
        this.config = bubbleConfig;
        BubbleManager bubbleManager = this.bubbleManager;
        if (bubbleManager != null) {
            bubbleManager.updateConfig(bubbleConfig);
        }
    }

    public void setEnabledFeatures(List<String> list) {
        this.enabledFeatures = list;
        BubbleManager bubbleManager = this.bubbleManager;
        if (bubbleManager != null) {
            bubbleManager.setEnabledFeatures(list);
        }
    }

    public void showBubble() {
        BubbleManager bubbleManager = this.bubbleManager;
        if (bubbleManager != null) {
            bubbleManager.show();
        }
        try {
            getSharedPreferences("lighttools_prefs", 0).edit().putBoolean("user_hid_bubble", false).apply();
        } catch (Throwable unused) {
        }
    }

    public void hideBubble() {
        BubbleManager bubbleManager = this.bubbleManager;
        if (bubbleManager != null) {
            bubbleManager.hide();
        }
        try {
            getSharedPreferences("lighttools_prefs", 0).edit().putBoolean("user_hid_bubble", true).apply();
        } catch (Throwable unused) {
        }
    }

    public boolean isBubbleVisible() {
        BubbleManager bubbleManager = this.bubbleManager;
        return bubbleManager != null && bubbleManager.isBubbleShown();
    }

    public void showFrameForTarget(String str) {
        this.pendingTarget = str;
        Log.i(TAG, "Showing frame for target: " + str);
        FrameManager frameManager = this.frameManager;
        if (frameManager != null) {
            frameManager.show(new AnonymousClass3());
        }
    }

    /* JADX INFO: renamed from: floating.one.ziro.tiktok.LightToolsAccessibilityService$3, reason: invalid class name */
    class AnonymousClass3 implements FrameManager.OnScanListener {
        AnonymousClass3() {
        }

        @Override // floating.one.ziro.tiktok.FrameManager.OnScanListener
        public void onScanConfirmed(int i, int i2, int i3, int i4) {
            String str;
            Log.i(LightToolsAccessibilityService.TAG, "Scan confirmed, bounds: (" + i + "," + i2 + "," + i3 + "," + i4 + ")");
            try {
                Thread.sleep(200L);
            } catch (InterruptedException unused) {
            }
            LightToolsAccessibilityService.this.frameManager.hide();
            try {
                Thread.sleep(100L);
            } catch (InterruptedException unused2) {
            }
            final String strScanTextInBounds = LightToolsAccessibilityService.this.scanTextInBounds(i, i2, i3, i4);
            StringBuilder sb = new StringBuilder("Scanned text: ");
            if (strScanTextInBounds.length() > 100) {
                str = strScanTextInBounds.substring(0, 100) + "...";
            } else {
                str = strScanTextInBounds;
            }
            sb.append(str);
            Log.i(LightToolsAccessibilityService.TAG, sb.toString());
            new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$3$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m263xd0584349(strScanTextInBounds);
                }
            });
        }

        /* JADX INFO: renamed from: lambda$onScanConfirmed$0$floating-one-ziro-tiktok-LightToolsAccessibilityService$3, reason: not valid java name */
        /* synthetic */ void m263xd0584349(String str) {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.this;
            FeatureOverlayManager.show(lightToolsAccessibilityService, lightToolsAccessibilityService.pendingTarget, str);
        }

        @Override // floating.one.ziro.tiktok.FrameManager.OnScanListener
        public void onCancel() {
            LightToolsAccessibilityService.this.frameManager.hide();
        }
    }

    public void showFrameForTargetImage(String str) {
        this.pendingTarget = str;
        Log.i(TAG, "Showing frame for IMAGE scan, target: " + str);
        if (Build.VERSION.SDK_INT < 30) {
            Log.e(TAG, "Image scan requires Android 11+ (API 30). Current: " + Build.VERSION.SDK_INT);
            new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda5
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m259x1c1d434a();
                }
            });
            return;
        }
        FrameManager frameManager = this.frameManager;
        if (frameManager != null) {
            frameManager.show(new AnonymousClass4(str));
        }
    }

    /* JADX INFO: renamed from: lambda$showFrameForTargetImage$2$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m259x1c1d434a() {
        try {
            Toast.makeText(this, "Scan gambar butuh Android 11+ (R). Device ini: " + Build.VERSION.SDK_INT, 1).show();
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: renamed from: floating.one.ziro.tiktok.LightToolsAccessibilityService$4, reason: invalid class name */
    class AnonymousClass4 implements FrameManager.OnScanListener {
        final /* synthetic */ String val$target;

        AnonymousClass4(String str) {
            this.val$target = str;
        }

        @Override // floating.one.ziro.tiktok.FrameManager.OnScanListener
        public void onScanConfirmed(final int i, final int i2, final int i3, final int i4) {
            Log.i(LightToolsAccessibilityService.TAG, "Image scan confirmed, bounds: (" + i + "," + i2 + "," + i3 + "," + i4 + ")");
            final String str = this.val$target;
            LightToolsAccessibilityService.this.frameManager.hide();
            Log.i(LightToolsAccessibilityService.TAG, "Frame hidden, waiting 250ms before screenshot...");
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$4$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m264xd058434a(i, i2, i3, i4, str);
                }
            }, 250L);
        }

        /* JADX INFO: renamed from: lambda$onScanConfirmed$0$floating-one-ziro-tiktok-LightToolsAccessibilityService$4, reason: not valid java name */
        /* synthetic */ void m264xd058434a(int i, int i2, int i3, int i4, String str) {
            Log.i(LightToolsAccessibilityService.TAG, "Taking screenshot now (frame should be gone)");
            LightToolsAccessibilityService.this.takeScreenshotForImageScan(i, i2, i3, i4, str);
        }

        @Override // floating.one.ziro.tiktok.FrameManager.OnScanListener
        public void onCancel() {
            LightToolsAccessibilityService.this.frameManager.hide();
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void takeScreenshotForImageScan(int i, int i2, int i3, int i4, String str) {
        takeScreenshotForImageScan(i, i2, i3, i4, str, 0);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void takeScreenshotForImageScan(final int i, final int i2, final int i3, final int i4, final String str, final int i5) {
        if (Build.VERSION.SDK_INT < 30) {
            Log.e(TAG, "takeScreenshot requires API 30+");
            showImageScanError("Scan gambar butuh Android 11+ (R).");
            return;
        }
        Log.i(TAG, "takeScreenshot area: (" + i + "," + i2 + ") to (" + i3 + "," + i4 + ") attempt=" + i5);
        final boolean[] zArr = {false};
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda6
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m262xb044531(zArr, i5, i, i2, i3, i4, str);
            }
        }, 6000L);
        try {
            Executor executor = new Executor() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda7
                @Override // java.util.concurrent.Executor
                public final void execute(Runnable runnable) {
                    new Handler(Looper.getMainLooper()).post(runnable);
                }
            };
            Log.i(TAG, "Calling takeScreenshot() attempt=" + i5);
            takeScreenshot(0, executor, new AnonymousClass5(zArr, i5, i, i2, i3, i4, str));
        } catch (Exception e) {
            Log.e(TAG, "takeScreenshot exception", e);
            showImageScanError("Exception: " + e.getMessage());
        }
    }

    /* JADX INFO: renamed from: lambda$takeScreenshotForImageScan$4$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m262xb044531(boolean[] zArr, final int i, final int i2, final int i3, final int i4, final int i5, final String str) {
        if (zArr[0]) {
            return;
        }
        Log.e(TAG, "takeScreenshot TIMEOUT attempt=" + i);
        if (i >= 2) {
            showImageScanError("Screenshot timeout. Coba lagi.");
            return;
        }
        Log.i(TAG, "Retrying takeScreenshot (attempt " + (i + 1) + ") after timeout...");
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda9
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m261xe5703c30(i2, i3, i4, i5, str, i);
            }
        }, 400L);
    }

    /* JADX INFO: renamed from: lambda$takeScreenshotForImageScan$3$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m261xe5703c30(int i, int i2, int i3, int i4, String str, int i5) {
        takeScreenshotForImageScan(i, i2, i3, i4, str, i5 + 1);
    }

    /* JADX INFO: renamed from: floating.one.ziro.tiktok.LightToolsAccessibilityService$5, reason: invalid class name */
    class AnonymousClass5 implements AccessibilityService$TakeScreenshotCallback {
        final /* synthetic */ int val$attempt;
        final /* synthetic */ int val$bottom;
        final /* synthetic */ boolean[] val$callbackFired;
        final /* synthetic */ int val$left;
        final /* synthetic */ int val$right;
        final /* synthetic */ String val$target;
        final /* synthetic */ int val$top;

        AnonymousClass5(boolean[] zArr, int i, int i2, int i3, int i4, int i5, String str) {
            this.val$callbackFired = zArr;
            this.val$attempt = i;
            this.val$left = i2;
            this.val$top = i3;
            this.val$right = i4;
            this.val$bottom = i5;
            this.val$target = str;
        }

        public void onSuccess(AccessibilityService.ScreenshotResult screenshotResult) {
            Throwable th;
            Bitmap bitmap;
            final Bitmap bitmap2;
            String str;
            this.val$callbackFired[0] = true;
            Log.i(LightToolsAccessibilityService.TAG, "takeScreenshot onSuccess attempt=" + this.val$attempt);
            HardwareBuffer hardwareBuffer = null;
            bitmapCopy = null;
            bitmapCopy = null;
            Bitmap bitmapCopy = null;
            try {
                HardwareBuffer hardwareBuffer2 = screenshotResult.getHardwareBuffer();
                try {
                    StringBuilder sb = new StringBuilder("HardwareBuffer: ");
                    String str2 = "null";
                    if (hardwareBuffer2 != null) {
                        str = hardwareBuffer2.getWidth() + "x" + hardwareBuffer2.getHeight() + " format=" + hardwareBuffer2.getFormat();
                    } else {
                        str = "null";
                    }
                    sb.append(str);
                    Log.i(LightToolsAccessibilityService.TAG, sb.toString());
                    if (hardwareBuffer2 != null) {
                        Bitmap bitmapWrapHardwareBuffer = Bitmap.wrapHardwareBuffer(hardwareBuffer2, screenshotResult.getColorSpace());
                        StringBuilder sb2 = new StringBuilder("wrapHardwareBuffer: ");
                        if (bitmapWrapHardwareBuffer != null) {
                            str2 = bitmapWrapHardwareBuffer.getWidth() + "x" + bitmapWrapHardwareBuffer.getHeight() + " config=" + bitmapWrapHardwareBuffer.getConfig();
                        }
                        sb2.append(str2);
                        Log.i(LightToolsAccessibilityService.TAG, sb2.toString());
                        if (bitmapWrapHardwareBuffer != null) {
                            bitmapCopy = bitmapWrapHardwareBuffer.copy(Bitmap.Config.ARGB_8888, false);
                            if (bitmapCopy == null) {
                                Log.w(LightToolsAccessibilityService.TAG, "ARGB_8888 copy failed, trying RGBA_F16");
                                bitmapCopy = bitmapWrapHardwareBuffer.copy(Bitmap.Config.RGBA_F16, false);
                            }
                            if (bitmapCopy == null) {
                                Log.w(LightToolsAccessibilityService.TAG, "RGBA_F16 copy failed, trying HARDWARE passthrough");
                                bitmapCopy = bitmapWrapHardwareBuffer;
                            } else {
                                try {
                                    bitmapWrapHardwareBuffer.recycle();
                                } catch (Throwable unused) {
                                }
                            }
                        }
                    }
                    if (hardwareBuffer2 != null) {
                        try {
                            hardwareBuffer2.close();
                        } catch (Throwable unused2) {
                        }
                    }
                    bitmap2 = bitmapCopy;
                } catch (Throwable th2) {
                    th = th2;
                    bitmap = bitmapCopy;
                    hardwareBuffer = hardwareBuffer2;
                    try {
                        Log.e(LightToolsAccessibilityService.TAG, "HardwareBuffer consumption failed", th);
                        if (hardwareBuffer != null) {
                            try {
                                hardwareBuffer.close();
                            } catch (Throwable unused3) {
                            }
                        }
                        bitmap2 = bitmap;
                    } catch (Throwable th3) {
                        if (hardwareBuffer == null) {
                            throw th3;
                        }
                        try {
                            hardwareBuffer.close();
                            throw th3;
                        } catch (Throwable unused4) {
                            throw th3;
                        }
                    }
                }
            } catch (Throwable th4) {
                th = th4;
                bitmap = null;
            }
            if (bitmap2 != null) {
                Log.i(LightToolsAccessibilityService.TAG, "Screenshot safe: " + bitmap2.getWidth() + "x" + bitmap2.getHeight() + " config=" + bitmap2.getConfig());
                final int i = this.val$left;
                final int i2 = this.val$top;
                final int i3 = this.val$right;
                final int i4 = this.val$bottom;
                final String str3 = this.val$target;
                new Thread(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$5$$ExternalSyntheticLambda8
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m268x5e3366ee(i, i2, i3, bitmap2, i4, str3);
                    }
                }).start();
                return;
            }
            if (this.val$attempt >= 2) {
                LightToolsAccessibilityService.this.showImageScanError("Screenshot bitmap null (coba buka ulang app)");
                return;
            }
            Log.w(LightToolsAccessibilityService.TAG, "Bitmap null on attempt " + this.val$attempt + ", retrying...");
            Handler handler = new Handler(Looper.getMainLooper());
            final int i5 = this.val$left;
            final int i6 = this.val$top;
            final int i7 = this.val$right;
            final int i8 = this.val$bottom;
            final String str4 = this.val$target;
            final int i9 = this.val$attempt;
            handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$5$$ExternalSyntheticLambda11
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m266x3cc7cd6c(i5, i6, i7, i8, str4, i9);
                }
            }, 400L);
        }

        /* JADX INFO: renamed from: lambda$onSuccess$0$floating-one-ziro-tiktok-LightToolsAccessibilityService$5, reason: not valid java name */
        /* synthetic */ void m266x3cc7cd6c(int i, int i2, int i3, int i4, String str, int i5) {
            LightToolsAccessibilityService.this.takeScreenshotForImageScan(i, i2, i3, i4, str, i5 + 1);
        }

        /* JADX INFO: renamed from: lambda$onSuccess$2$floating-one-ziro-tiktok-LightToolsAccessibilityService$5, reason: not valid java name */
        /* synthetic */ void m268x5e3366ee(int i, int i2, int i3, Bitmap bitmap, int i4, final String str) {
            try {
                int iMax = Math.max(0, i);
                int iMax2 = Math.max(0, i2);
                int iMin = Math.min(i3 - i, bitmap.getWidth() - iMax);
                int iMin2 = Math.min(i4 - i2, bitmap.getHeight() - iMax2);
                if (iMin > 0 && iMin2 > 0) {
                    Bitmap bitmapCreateBitmap = Bitmap.createBitmap(bitmap, iMax, iMax2, iMin, iMin2);
                    bitmap.recycle();
                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                    bitmapCreateBitmap.compress(Bitmap.CompressFormat.JPEG, 70, byteArrayOutputStream);
                    byte[] byteArray = byteArrayOutputStream.toByteArray();
                    byteArrayOutputStream.close();
                    bitmapCreateBitmap.recycle();
                    final String str2 = "data:image/jpeg;base64," + Base64.encodeToString(byteArray, 2);
                    Log.i(LightToolsAccessibilityService.TAG, "Image base64: " + str2.length() + " chars");
                    new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$5$$ExternalSyntheticLambda9
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m267x4d7d9a2d(str, str2);
                        }
                    });
                    return;
                }
                bitmap.recycle();
                LightToolsAccessibilityService.this.showImageScanError("Crop invalid");
            } catch (Throwable th) {
                Log.e(LightToolsAccessibilityService.TAG, "Screenshot processing failed", th);
                LightToolsAccessibilityService.this.showImageScanError("Error: " + th.getMessage());
            }
        }

        /* JADX INFO: renamed from: lambda$onSuccess$1$floating-one-ziro-tiktok-LightToolsAccessibilityService$5, reason: not valid java name */
        /* synthetic */ void m267x4d7d9a2d(String str, String str2) {
            FeatureOverlayManager.showWithImage(LightToolsAccessibilityService.this, str, str2);
        }

        public void onFailure(int i) {
            String str;
            this.val$callbackFired[0] = true;
            Log.e(LightToolsAccessibilityService.TAG, "takeScreenshot FAILED: " + i + " attempt=" + this.val$attempt);
            if (this.val$attempt < 2 && (i == 3 || i == 1)) {
                Log.i(LightToolsAccessibilityService.TAG, "Retrying after failure code " + i + "...");
                Handler handler = new Handler(Looper.getMainLooper());
                final int i2 = this.val$left;
                final int i3 = this.val$top;
                final int i4 = this.val$right;
                final int i5 = this.val$bottom;
                final String str2 = this.val$target;
                final int i6 = this.val$attempt;
                handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$5$$ExternalSyntheticLambda10
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m265xb09048b6(i2, i3, i4, i5, str2, i6);
                    }
                }, 500L);
                return;
            }
            if (i == 1) {
                str = "Internal error";
            } else if (i == 2) {
                str = "Akses ditolak";
            } else if (i == 3) {
                str = "Terlalu cepat";
            } else if (i == 4) {
                str = "Display invalid";
            } else if (i == 6) {
                str = "Window secure";
            } else {
                str = "Code " + i;
            }
            LightToolsAccessibilityService.this.showImageScanError("Screenshot gagal: " + str);
        }

        /* JADX INFO: renamed from: lambda$onFailure$3$floating-one-ziro-tiktok-LightToolsAccessibilityService$5, reason: not valid java name */
        /* synthetic */ void m265xb09048b6(int i, int i2, int i3, int i4, String str, int i5) {
            LightToolsAccessibilityService.this.takeScreenshotForImageScan(i, i2, i3, i4, str, i5 + 1);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showImageScanError(final String str) {
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsAccessibilityService$$ExternalSyntheticLambda8
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m260xb454a624(str);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$showImageScanError$6$floating-one-ziro-tiktok-LightToolsAccessibilityService, reason: not valid java name */
    /* synthetic */ void m260xb454a624(String str) {
        try {
            Toast.makeText(this, "⚠ " + str, 1).show();
            Log.e(TAG, "Image scan error shown: " + str);
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String scanTextInBounds(int i, int i2, int i3, int i4) {
        int i5;
        int i6;
        int i7;
        int i8;
        int i9;
        int i10;
        int i11;
        int i12;
        int i13;
        StringBuilder sb = new StringBuilder();
        Log.i(TAG, "Scanning bounds: (" + i + "," + i2 + ") to (" + i3 + "," + i4 + ")");
        List<AccessibilityWindowInfo> windows = getWindows();
        if (windows == null || windows.isEmpty()) {
            i5 = i;
            i6 = i2;
            i7 = i3;
            i8 = i4;
            i9 = 0;
        } else {
            i9 = 0;
            for (AccessibilityWindowInfo accessibilityWindowInfo : windows) {
                if (accessibilityWindowInfo != null && accessibilityWindowInfo.getType() != 4) {
                    AccessibilityNodeInfo root = accessibilityWindowInfo.getRoot();
                    if (root != null) {
                        int length = sb.length();
                        i10 = i;
                        i11 = i2;
                        i12 = i3;
                        i13 = i4;
                        collectTextInBounds(root, i10, i11, i12, i13, sb);
                        if (sb.length() > length) {
                            i9++;
                        }
                        root.recycle();
                    } else {
                        i10 = i;
                        i11 = i2;
                        i12 = i3;
                        i13 = i4;
                    }
                    i = i10;
                    i2 = i11;
                    i3 = i12;
                    i4 = i13;
                }
            }
            i5 = i;
            i6 = i2;
            i7 = i3;
            i8 = i4;
        }
        if (sb.length() == 0) {
            Log.i(TAG, "No text from getWindows(), trying getRootInActiveWindow()");
            AccessibilityNodeInfo rootInActiveWindow = getRootInActiveWindow();
            if (rootInActiveWindow != null) {
                collectTextInBounds(rootInActiveWindow, i5, i6, i7, i8, sb);
                rootInActiveWindow.recycle();
            }
        }
        String strTrim = sb.toString().trim();
        Log.i(TAG, "Scan complete: " + strTrim.length() + " chars from " + i9 + " windows");
        return strTrim;
    }

    private void collectTextInBounds(AccessibilityNodeInfo accessibilityNodeInfo, int i, int i2, int i3, int i4, StringBuilder sb) {
        int i5;
        int i6;
        int i7;
        int i8;
        StringBuilder sb2;
        CharSequence tooltipText;
        CharSequence hintText;
        if (accessibilityNodeInfo == null) {
            return;
        }
        Rect rect = new Rect();
        accessibilityNodeInfo.getBoundsInScreen(rect);
        if (rect.intersect(i, i2, i3, i4)) {
            CharSequence text = accessibilityNodeInfo.getText();
            if (text != null && text.length() > 0) {
                String strTrim = text.toString().trim();
                if (!strTrim.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(strTrim);
                }
            }
            CharSequence contentDescription = accessibilityNodeInfo.getContentDescription();
            if (contentDescription != null && contentDescription.length() > 0) {
                String strTrim2 = contentDescription.toString().trim();
                if (!strTrim2.isEmpty() && (text == null || !strTrim2.contentEquals(text))) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(strTrim2);
                }
            }
            if (Build.VERSION.SDK_INT >= 26 && (hintText = accessibilityNodeInfo.getHintText()) != null && hintText.length() > 0) {
                String strTrim3 = hintText.toString().trim();
                if (!strTrim3.isEmpty() && (text == null || !strTrim3.contentEquals(text))) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(strTrim3);
                }
            }
            if (Build.VERSION.SDK_INT >= 28 && (tooltipText = accessibilityNodeInfo.getTooltipText()) != null && tooltipText.length() > 0) {
                String strTrim4 = tooltipText.toString().trim();
                if (!strTrim4.isEmpty() && ((text == null || !strTrim4.contentEquals(text)) && (contentDescription == null || !strTrim4.contentEquals(contentDescription)))) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(strTrim4);
                }
            }
            AccessibilityNodeInfo labelFor = accessibilityNodeInfo.getLabelFor();
            if (labelFor != null) {
                CharSequence text2 = labelFor.getText();
                if (text2 != null && text2.length() > 0) {
                    String strTrim5 = text2.toString().trim();
                    if (!strTrim5.isEmpty()) {
                        if (sb.length() > 0) {
                            sb.append('\n');
                        }
                        sb.append(strTrim5);
                    }
                }
                labelFor.recycle();
            }
            accessibilityNodeInfo.isMultiLine();
        }
        int childCount = accessibilityNodeInfo.getChildCount();
        int i9 = 0;
        while (i9 < childCount) {
            AccessibilityNodeInfo child = accessibilityNodeInfo.getChild(i9);
            if (child != null) {
                i5 = i;
                i6 = i2;
                i7 = i3;
                i8 = i4;
                sb2 = sb;
                collectTextInBounds(child, i5, i6, i7, i8, sb2);
                child.recycle();
            } else {
                i5 = i;
                i6 = i2;
                i7 = i3;
                i8 = i4;
                sb2 = sb;
            }
            i9++;
            i = i5;
            i2 = i6;
            i3 = i7;
            i4 = i8;
            sb = sb2;
        }
    }

    private void sendTextToApp(String str, String str2) {
        if (str == null) {
            str = "";
        }
        Log.i(TAG, "Sending scanned text (" + str.length() + " chars) to app, target=" + str2);
        Intent intent = new Intent();
        intent.setClassName(BuildConfig.APPLICATION_ID, "floating.one.ziro.tiktok.MainActivity");
        intent.addFlags(872415232);
        intent.putExtra("scanned_text", str);
        intent.putExtra("target_browser", str2);
        try {
            startActivity(intent);
            Log.i(TAG, "MainActivity launched with scanned text");
        } catch (Exception e) {
            Log.e(TAG, "Failed to launch MainActivity", e);
        }
    }
}
