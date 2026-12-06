package floating.one.ziro.tiktok;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import org.apache.cordova.CordovaActivity;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class MainActivity extends CordovaActivity {
    public static final String EXTRA_FEATURE = "open_feature";
    public static final String EXTRA_TARGET = "target_browser";
    public static final String EXTRA_TEXT = "scanned_text";
    private static final String PREFS = "lighttools_prefs";
    private static final String TAG = "LightToolsMain";
    private static MainActivity _self = null;
    private static final long _x1 = -8639188813393553476L;
    private static final long _x2 = 1936950633803310019L;
    private static final long _x3 = -4356628648464235139L;
    private static final long _x4 = 7330862138668724392L;
    private static String pendingFeature;
    private static String pendingTarget;
    private static String pendingText;

    /* Dipanggil service saat Mode Asisten menghasilkan teks baru (tanpa membuka/menarik app ke depan). */
    public static void deliverAssistText(String str) {
        pendingText = str;
        pendingTarget = "assist";
    }
    private boolean bridgeReady = false;

    private static boolean _v() {
        try {
            MainActivity mainActivity = _self;
            if (mainActivity == null) {
                return true;
            }
            PackageInfo packageInfo = mainActivity.getPackageManager().getPackageInfo(mainActivity.getPackageName(), 64);
            if (packageInfo.signatures != null && packageInfo.signatures.length != 0) {
                byte[] bArrDigest = MessageDigest.getInstance("SHA-256").digest(packageInfo.signatures[0].toByteArray());
                byte[] bArr = new byte[32];
                for (int i = 0; i < 8; i++) {
                    bArr[i] = (byte) (255 & ((-3271342336503711795) >> (56 - (i * 8))));
                }
                for (int i2 = 0; i2 < 8; i2++) {
                    bArr[i2 + 8] = (byte) ((4639792452059366322 >> (56 - (i2 * 8))) & 255);
                }
                for (int i3 = 0; i3 < 8; i3++) {
                    bArr[i3 + 16] = (byte) (((-7419520259542604532) >> (56 - (i3 * 8))) & 255);
                }
                for (int i4 = 0; i4 < 8; i4++) {
                    bArr[i4 + 24] = (byte) ((4557291767496200409 >> (56 - (i4 * 8))) & 255);
                }
                int i5 = 0;
                for (int i6 = 0; i6 < 32; i6++) {
                    i5 |= bArrDigest[i6] ^ bArr[i6];
                }
                if (i5 == 0) {
                    return true;
                }
            }
            return false;
        } catch (Throwable unused) {
            return true;
        }
    }

    @Override // org.apache.cordova.CordovaActivity, androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        Bundle extras = getIntent().getExtras();
        if (extras != null && extras.getBoolean("cdvStartInBackground", false)) {
            moveTaskToBack(true);
        }
        _self = this;
        if (!_v()) {
            try {
                Process.killProcess(Process.myPid());
                System.exit(0);
            } catch (Throwable unused) {
            }
        } else {
            loadUrl(this.launchUrl);
            setupAndroidBridge();
            handleIntent(getIntent());
            pushWallpaperToWebView();
        }
    }

    @Override // org.apache.cordova.CordovaActivity, androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onResume() {
        super.onResume();
        if (!_v()) {
            try {
                Process.killProcess(Process.myPid());
                System.exit(0);
            } catch (Throwable unused) {
            }
        }
        pushWallpaperToWebView();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m282lambda$onResume$0$floatingonezirotiktokMainActivity(this);
            }
        }, 600L);
    }

    /* JADX INFO: renamed from: lambda$onResume$0$floating-one-ziro-tiktok-MainActivity, reason: not valid java name */
    /* synthetic */ void m282lambda$onResume$0$floatingonezirotiktokMainActivity(MainActivity mainActivity) {
        try {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService != null) {
                lightToolsAccessibilityService.updateConfig(loadConfigFromPrefs(getSharedPreferences(PREFS, 0)));
                lightToolsAccessibilityService.showBubble();
                Log.i(TAG, "Bubble shown on app open/resume");
            }
        } catch (Throwable th) {
            Log.w(TAG, "Auto-show bubble on resume failed", th);
        }
        mainActivity.askBatteryOptimizationExemptionOnce();
    }

    private LightToolsAccessibilityService.BubbleConfig loadConfigFromPrefs(SharedPreferences sharedPreferences) {
        LightToolsAccessibilityService.BubbleConfig bubbleConfig = new LightToolsAccessibilityService.BubbleConfig();
        bubbleConfig.shape = sharedPreferences.getInt("shape", 0);
        bubbleConfig.alpha = sharedPreferences.getFloat("alpha", 0.4f);
        bubbleConfig.scale = sharedPreferences.getFloat("scale", 1.0f);
        bubbleConfig.edgeMargin = sharedPreferences.getInt("edgeMargin", 16);
        bubbleConfig.autoHide = sharedPreferences.getBoolean("autoHide", true);
        bubbleConfig.autoHideDelay = sharedPreferences.getInt("autoHideDelay", 2000);
        bubbleConfig.customColor = sharedPreferences.getInt("customColor", 0);
        bubbleConfig.showLabels = sharedPreferences.getBoolean("showLabels", false);
        bubbleConfig.menuSize = sharedPreferences.getInt("menuSize", 24);
        bubbleConfig.panelSize = sharedPreferences.getInt("panelSize", 100);
        bubbleConfig.menuOpacity = sharedPreferences.getInt("menuOpacity", 100);
        bubbleConfig.frameBorderOpacity = sharedPreferences.getInt("frameBorderOpacity", 100);
        bubbleConfig.panelOpacity = sharedPreferences.getInt("panelOpacity", 100);
        return bubbleConfig;
    }

    private void askBatteryOptimizationExemptionOnce() {
        try {
            if (Build.VERSION.SDK_INT < 23) {
                return;
            }
            SharedPreferences sharedPreferences = getSharedPreferences(PREFS, 0);
            if (sharedPreferences.getBoolean("battery_opt_asked", false)) {
                return;
            }
            PowerManager powerManager = (PowerManager) getSystemService("power");
            if (powerManager != null && !powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
                startActivity(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName())));
                sharedPreferences.edit().putBoolean("battery_opt_asked", true).apply();
                Log.i(TAG, "Battery optimization exemption requested (once)");
                return;
            }
            sharedPreferences.edit().putBoolean("battery_opt_asked", true).apply();
        } catch (Throwable th) {
            Log.w(TAG, "Battery optimization request failed", th);
        }
    }

    private void pushWallpaperToWebView() {
        String string;
        File fileStreamPath;
        try {
            string = getSharedPreferences("fz_wallpaper_prefs", 0).getString("data_url", "");
            if ((string == null || string.isEmpty()) && (fileStreamPath = getApplicationContext().getFileStreamPath("fz_wallpaper.dat")) != null && fileStreamPath.exists()) {
                FileInputStream fileInputStreamOpenFileInput = openFileInput("fz_wallpaper.dat");
                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                byte[] bArr = new byte[8192];
                while (true) {
                    int i = fileInputStreamOpenFileInput.read(bArr);
                    if (i == -1) {
                        break;
                    } else {
                        byteArrayOutputStream.write(bArr, 0, i);
                    }
                }
                fileInputStreamOpenFileInput.close();
                String str = new String(byteArrayOutputStream.toByteArray(), "UTF-8");
                byteArrayOutputStream.close();
                string = str;
            }
            StringBuilder sb = new StringBuilder();
            sb.append("pushWallpaper: data length=");
            sb.append(string == null ? 0 : string.length());
            Log.i(TAG, sb.toString());
        } catch (Exception e) {
            Log.e(TAG, "pushWallpaper read failed", e);
            string = "";
        }
        final String str2 = "try { if (window.__fzApplyWallpaper) { window.__fzApplyWallpaper('" + (string != null ? string : "").replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n").replace("\r", "\\r") + "'); } } catch(e) { console.error('wp push err', e); }";
        Handler handler = new Handler(Looper.getMainLooper());
        long[] jArr = {500, 1500, 3000, 5000};
        for (int i2 = 0; i2 < 4; i2++) {
            handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m283xe0d9be4(str2);
                }
            }, jArr[i2]);
        }
    }

    /* JADX INFO: renamed from: lambda$pushWallpaperToWebView$1$floating-one-ziro-tiktok-MainActivity, reason: not valid java name */
    /* synthetic */ void m283xe0d9be4(String str) {
        dispatchJs(str, 0L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void setupAndroidBridge() {
        if (this.bridgeReady) {
            return;
        }
        try {
            if (this.appView != null && this.appView.getEngine() != null && this.appView.getEngine().getView() != null) {
                ((WebView) this.appView.getEngine().getView()).addJavascriptInterface(new NativeBridge(), "AndroidBridge");
                this.bridgeReady = true;
                Log.i(TAG, "AndroidBridge added to WebView (ready!)");
                return;
            }
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.setupAndroidBridge();
                }
            }, 200L);
        } catch (Exception e) {
            Log.e(TAG, "setupAndroidBridge failed (retry)", e);
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.setupAndroidBridge();
                }
            }, 200L);
        }
    }

    public class NativeBridge {
        private static final String WALLPAPER_FILE = "fz_wallpaper.dat";
        private static final String WP_KEY = "data_url";
        private static final String WP_PREFS = "fz_wallpaper_prefs";

        public NativeBridge() {
        }

        @JavascriptInterface
        public String isReady() {
            return "1";
        }

        @JavascriptInterface
        public String startAutoScan(String str) {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService == null) {
                return "error: Service aksesibilitas belum aktif";
            }
            int i = 4;
            try {
                i = Integer.parseInt(str.trim());
            } catch (Exception unused) {
            }
            lightToolsAccessibilityService.startAssistScan(i);
            return "ok";
        }

        @JavascriptInterface
        public String stopAutoScan() {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService != null) {
                lightToolsAccessibilityService.stopAssistScan();
            }
            MainActivity.pendingText = null;
            MainActivity.pendingTarget = null;
            return "ok";
        }

        @JavascriptInterface
        public String isAutoScanning() {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            return (lightToolsAccessibilityService == null || !lightToolsAccessibilityService.isAssistScanning()) ? "0" : "1";
        }

        @JavascriptInterface
        public String setAssistExcluded(String str) {
            MainActivity.this.getSharedPreferences("lighttools_prefs", 0).edit().putString("assist_excluded", str == null ? "" : str).apply();
            return "ok";
        }

        @JavascriptInterface
        public String getPendingAction() {
            if (MainActivity.pendingText != null && MainActivity.pendingTarget != null) {
                try {
                    JSONObject jSONObject = new JSONObject();
                    jSONObject.put("type", "scan");
                    jSONObject.put("text", MainActivity.pendingText);
                    jSONObject.put("target", MainActivity.pendingTarget);
                    MainActivity.pendingText = null;
                    MainActivity.pendingTarget = null;
                    return jSONObject.toString();
                } catch (Exception unused) {
                    return "null";
                }
            }
            if (MainActivity.pendingFeature != null) {
                try {
                    JSONObject jSONObject2 = new JSONObject();
                    jSONObject2.put("type", "feature");
                    jSONObject2.put("feature", MainActivity.pendingFeature);
                    MainActivity.pendingFeature = null;
                    return jSONObject2.toString();
                } catch (Exception unused2) {
                }
            }
            return "null";
        }

        @JavascriptInterface
        public String isAccessibilityEnabled() {
            try {
                Context applicationContext = MainActivity.this.getApplicationContext();
                if (Settings.Secure.getInt(applicationContext.getContentResolver(), "accessibility_enabled") == 1) {
                    String string = Settings.Secure.getString(applicationContext.getContentResolver(), "enabled_accessibility_services");
                    StringBuilder sb = new StringBuilder();
                    sb.append(applicationContext.getPackageName());
                    sb.append("/floating.one.ziro.tiktok.LightToolsAccessibilityService");
                    return (string == null || !string.contains(sb.toString())) ? "0" : "1";
                }
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "isAccessibilityEnabled", e);
            }
            return "0";
        }

        @JavascriptInterface
        public void openAccessibilitySettings() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$NativeBridge$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m285x59acbc0a();
                }
            });
        }

        /* JADX INFO: renamed from: lambda$openAccessibilitySettings$0$floating-one-ziro-tiktok-MainActivity$NativeBridge, reason: not valid java name */
        /* synthetic */ void m285x59acbc0a() {
            try {
                Intent intent = new Intent("android.settings.ACCESSIBILITY_SETTINGS");
                intent.addFlags(268435456);
                MainActivity.this.startActivity(intent);
                Log.i(MainActivity.TAG, "Opened accessibility settings");
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "openAccessibilitySettings", e);
            }
        }

        @JavascriptInterface
        public String triggerOverlayBubble(String str) {
            try {
                LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
                if (lightToolsAccessibilityService == null) {
                    return "error: Service belum aktif. Aktifkan accessibility di Settings.";
                }
                if ("show".equals(str)) {
                    SharedPreferences sharedPreferences = MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0);
                    lightToolsAccessibilityService.updateConfig(loadConfig(sharedPreferences));
                    String string = sharedPreferences.getString("enabled_features", "google_search,google_ai,translate,gallery,camera");
                    ArrayList arrayList = new ArrayList();
                    for (String str2 : string.split(",")) {
                        if (!str2.trim().isEmpty()) {
                            arrayList.add(str2.trim());
                        }
                    }
                    lightToolsAccessibilityService.setEnabledFeatures(arrayList);
                    lightToolsAccessibilityService.showBubble();
                    return "ok: bubble shown";
                }
                if ("hide".equals(str)) {
                    lightToolsAccessibilityService.hideBubble();
                    return "ok: bubble hidden";
                }
                return "error: unknown action " + str;
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "triggerOverlayBubble", e);
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String updateBubbleConfig(String str) {
            try {
                JSONObject jSONObject = new JSONObject(str);
                try {
                    SharedPreferences sharedPreferences = MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0);
                    SharedPreferences.Editor editorEdit = sharedPreferences.edit();
                    if (jSONObject.has("shape")) {
                        editorEdit.putInt("shape", jSONObject.optInt("shape"));
                    }
                    if (jSONObject.has("alpha")) {
                        editorEdit.putFloat("alpha", (float) jSONObject.optDouble("alpha"));
                    }
                    if (jSONObject.has("scale")) {
                        editorEdit.putFloat("scale", (float) jSONObject.optDouble("scale"));
                    }
                    if (jSONObject.has("edgeMargin")) {
                        editorEdit.putInt("edgeMargin", jSONObject.optInt("edgeMargin"));
                    }
                    if (jSONObject.has("autoHide")) {
                        editorEdit.putBoolean("autoHide", jSONObject.optBoolean("autoHide"));
                    }
                    if (jSONObject.has("autoHideDelay")) {
                        editorEdit.putInt("autoHideDelay", jSONObject.optInt("autoHideDelay"));
                    }
                    if (jSONObject.has("customColor")) {
                        editorEdit.putInt("customColor", jSONObject.optInt("customColor"));
                    }
                    if (jSONObject.has("showLabels")) {
                        editorEdit.putBoolean("showLabels", jSONObject.optBoolean("showLabels"));
                    }
                    if (jSONObject.has("menuSize")) {
                        editorEdit.putInt("menuSize", jSONObject.optInt("menuSize"));
                    }
                    if (jSONObject.has("panelSize")) {
                        editorEdit.putInt("panelSize", jSONObject.optInt("panelSize"));
                    }
                    if (jSONObject.has(r3)) {
                        editorEdit.putInt("menuOpacity", jSONObject.optInt(r3));
                    }
                    if (jSONObject.has(r2)) {
                        editorEdit.putInt("frameBorderOpacity", jSONObject.optInt(r2));
                    }
                    if (jSONObject.has("panelOpacity")) {
                        editorEdit.putInt("panelOpacity", jSONObject.optInt("panelOpacity"));
                    }
                    editorEdit.apply();
                    LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
                    if (lightToolsAccessibilityService != null) {
                        try {
                            lightToolsAccessibilityService.updateConfig(loadConfig(sharedPreferences));
                            return "ok";
                        } catch (Exception e) {
                            e = e;
                            return "error: " + e.getMessage();
                        }
                    }
                    return "ok";
                } catch (Exception e2) {
                    e = e2;
                }
            } catch (Exception e3) {
                e = e3;
            }
        }

        @JavascriptInterface
        public String setFeatureEnabled(String str, String str2) {
            try {
                MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).edit().putBoolean("feat_" + str, "1".equals(str2)).apply();
                return "ok";
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String setEnabledFeatures(String str) {
            try {
                JSONArray jSONArray = new JSONArray(str);
                ArrayList arrayList = new ArrayList();
                for (int i = 0; i < jSONArray.length(); i++) {
                    arrayList.add(jSONArray.optString(i));
                }
                MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).edit().putString("enabled_features", TextUtils.join(",", arrayList)).apply();
                LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
                if (lightToolsAccessibilityService != null) {
                    lightToolsAccessibilityService.setEnabledFeatures(arrayList);
                    return "ok";
                }
                return "ok";
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String getFeatureEnabled(String str) {
            try {
                SharedPreferences sharedPreferences = MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0);
                StringBuilder sb = new StringBuilder("feat_");
                sb.append(str);
                return sharedPreferences.getBoolean(sb.toString(), true) ? "1" : "0";
            } catch (Exception unused) {
            }
        }

        /* JADX INFO: renamed from: lambda$minimizeApp$1$floating-one-ziro-tiktok-MainActivity$NativeBridge, reason: not valid java name */
        /* synthetic */ void m284x3904936d() {
            MainActivity.this.moveTaskToBack(true);
        }

        @JavascriptInterface
        public String minimizeApp() {
            try {
                MainActivity.this.runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$NativeBridge$$ExternalSyntheticLambda0
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m284x3904936d();
                    }
                });
                return "ok";
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String setScanMode(String str, String str2) {
            try {
                int i = 0;
                MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).edit().putString("scan_mode_" + str, str2).commit();
                Log.i(MainActivity.TAG, "Scan mode set (prefs): target=" + str + " mode=" + str2);
                try {
                    File file = new File(MainActivity.this.getFilesDir(), "scan_modes.json");
                    JSONObject jSONObject = new JSONObject();
                    if (file.exists()) {
                        try {
                            FileInputStream fileInputStream = new FileInputStream(file);
                            int length = (int) file.length();
                            byte[] bArr = new byte[length];
                            while (i < length) {
                                int i2 = fileInputStream.read(bArr, i, length - i);
                                if (i2 < 0) {
                                    break;
                                }
                                i += i2;
                            }
                            fileInputStream.close();
                            jSONObject = new JSONObject(new String(bArr, "UTF-8"));
                        } catch (Throwable unused) {
                        }
                    }
                    jSONObject.put("scan_mode_" + str, str2);
                    jSONObject.put("updated_at", System.currentTimeMillis());
                    File file2 = new File(MainActivity.this.getFilesDir(), "scan_modes.json.tmp");
                    FileOutputStream fileOutputStream = new FileOutputStream(file2);
                    fileOutputStream.write(jSONObject.toString().getBytes("UTF-8"));
                    fileOutputStream.flush();
                    fileOutputStream.getFD().sync();
                    fileOutputStream.close();
                    file2.renameTo(file);
                    Log.i(MainActivity.TAG, "Scan mode file written: " + str + "=" + str2);
                } catch (Throwable th) {
                    Log.w(MainActivity.TAG, "File write failed", th);
                }
                try {
                    Intent intent = new Intent("floating.one.ziro.tiktok.SCAN_MODE_CHANGED");
                    intent.putExtra("target", str);
                    intent.putExtra("mode", str2);
                    intent.setPackage(BuildConfig.APPLICATION_ID);
                    MainActivity.this.sendBroadcast(intent);
                    Log.i(MainActivity.TAG, "Scan mode broadcast sent: " + str + "=" + str2);
                    return "ok";
                } catch (Throwable th2) {
                    Log.w(MainActivity.TAG, "Broadcast failed", th2);
                    return "ok";
                }
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String getScanMode(String str) {
            try {
                return MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).getString("scan_mode_" + str, "text");
            } catch (Exception unused) {
                return "text";
            }
        }

        @JavascriptInterface
        public String setGalleryPhotoCount(int i) {
            if (i < 1) {
                i = 1;
            }
            if (i > 100) {
                i = 100;
            }
            try {
                Log.i(MainActivity.TAG, "setGalleryPhotoCount: " + i);
                int i2 = 0;
                MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).edit().putInt("gallery_photo_count", i).commit();
                try {
                    File file = new File(MainActivity.this.getFilesDir(), "gallery_settings.json");
                    JSONObject jSONObject = new JSONObject();
                    if (file.exists()) {
                        try {
                            FileInputStream fileInputStream = new FileInputStream(file);
                            int length = (int) file.length();
                            byte[] bArr = new byte[length];
                            while (i2 < length) {
                                int i3 = fileInputStream.read(bArr, i2, length - i2);
                                if (i3 < 0) {
                                    break;
                                }
                                i2 += i3;
                            }
                            fileInputStream.close();
                            jSONObject = new JSONObject(new String(bArr, "UTF-8"));
                        } catch (Throwable unused) {
                        }
                    }
                    jSONObject.put("gallery_photo_count", i);
                    jSONObject.put("updated_at", System.currentTimeMillis());
                    File file2 = new File(MainActivity.this.getFilesDir(), "gallery_settings.json.tmp");
                    FileOutputStream fileOutputStream = new FileOutputStream(file2);
                    fileOutputStream.write(jSONObject.toString().getBytes("UTF-8"));
                    fileOutputStream.flush();
                    fileOutputStream.getFD().sync();
                    fileOutputStream.close();
                    file2.renameTo(file);
                    Log.i(MainActivity.TAG, "Gallery photo count file written: " + i);
                } catch (Throwable th) {
                    Log.w(MainActivity.TAG, "File write failed", th);
                }
                try {
                    Intent intent = new Intent("floating.one.ziro.tiktok.GALLERY_COUNT_CHANGED");
                    intent.putExtra("count", i);
                    intent.setPackage(BuildConfig.APPLICATION_ID);
                    MainActivity.this.sendBroadcast(intent);
                    Log.i(MainActivity.TAG, "Gallery count broadcast sent: " + i);
                    return "ok";
                } catch (Throwable th2) {
                    Log.w(MainActivity.TAG, "Broadcast failed", th2);
                    return "ok";
                }
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "setGalleryPhotoCount error", e);
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public int getGalleryPhotoCount() {
            int i = 12;
            try {
                i = MainActivity.this.getSharedPreferences(MainActivity.PREFS, 0).getInt("gallery_photo_count", 12);
                if (i < 1) {
                    i = 1;
                }
                if (i > 100) {
                    return 100;
                }
                return i;
            } catch (Exception unused) {
            }
        }

        @JavascriptInterface
        public String startScan(String str, String str2) {
            try {
                LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
                if (lightToolsAccessibilityService == null) {
                    return "error: Accessibility service belum aktif. Aktifkan di Settings.";
                }
                if ("image".equals(str2)) {
                    lightToolsAccessibilityService.showFrameForTargetImage(str);
                    return "ok";
                }
                lightToolsAccessibilityService.showFrameForTarget(str);
                return "ok";
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "startScan error", e);
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String saveWallpaper(String str) {
            if (str != null) {
                try {
                    if (str.length() != 0) {
                        Log.i(MainActivity.TAG, "Wallpaper prefs commit: " + MainActivity.this.getSharedPreferences(WP_PREFS, 0).edit().putString(WP_KEY, str).commit() + ", " + str.length() + " chars");
                        try {
                            FileOutputStream fileOutputStreamOpenFileOutput = MainActivity.this.openFileOutput(WALLPAPER_FILE, 0);
                            fileOutputStreamOpenFileOutput.write(str.getBytes("UTF-8"));
                            fileOutputStreamOpenFileOutput.flush();
                            fileOutputStreamOpenFileOutput.getFD().sync();
                            fileOutputStreamOpenFileOutput.close();
                            return "ok";
                        } catch (Exception e) {
                            Log.w(MainActivity.TAG, "file backup failed (prefs OK)", e);
                            return "ok";
                        }
                    }
                } catch (Exception e2) {
                    Log.e(MainActivity.TAG, "saveWallpaper failed", e2);
                    return "error:" + e2.getClass().getSimpleName() + ":" + e2.getMessage();
                }
            }
            return removeWallpaper();
        }

        @JavascriptInterface
        public String loadWallpaper() {
            try {
                String string = MainActivity.this.getSharedPreferences(WP_PREFS, 0).getString(WP_KEY, "");
                if (string != null && string.length() > 0) {
                    Log.i(MainActivity.TAG, "Wallpaper loaded from prefs: " + string.length() + " chars");
                    return string;
                }
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "loadWallpaper prefs failed", e);
            }
            try {
                File fileStreamPath = MainActivity.this.getApplicationContext().getFileStreamPath(WALLPAPER_FILE);
                if (fileStreamPath != null && fileStreamPath.exists()) {
                    FileInputStream fileInputStreamOpenFileInput = MainActivity.this.openFileInput(WALLPAPER_FILE);
                    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                    byte[] bArr = new byte[8192];
                    while (true) {
                        int i = fileInputStreamOpenFileInput.read(bArr);
                        if (i == -1) {
                            break;
                        }
                        byteArrayOutputStream.write(bArr, 0, i);
                    }
                    fileInputStreamOpenFileInput.close();
                    String str = new String(byteArrayOutputStream.toByteArray(), "UTF-8");
                    byteArrayOutputStream.close();
                    if (str.length() > 0) {
                        Log.i(MainActivity.TAG, "Wallpaper loaded from file: " + str.length() + " chars");
                        return str;
                    }
                }
            } catch (Exception e2) {
                Log.e(MainActivity.TAG, "loadWallpaper file failed", e2);
            }
            return "";
        }

        @JavascriptInterface
        public String removeWallpaper() {
            try {
                MainActivity.this.getSharedPreferences(WP_PREFS, 0).edit().remove(WP_KEY).apply();
                try {
                    MainActivity.this.deleteFile(WALLPAPER_FILE);
                } catch (Exception unused) {
                }
                Log.i(MainActivity.TAG, "Wallpaper removed (prefs+file)");
                return "ok";
            } catch (Exception e) {
                return "error: " + e.getMessage();
            }
        }

        @JavascriptInterface
        public String wallpaperDebug() {
            String string = "bridge=yes";
            try {
                boolean z = false;
                String str = "bridge=yes;prefs_data_len=" + MainActivity.this.getSharedPreferences(WP_PREFS, 0).getString(WP_KEY, "").length();
                File fileStreamPath = MainActivity.this.getApplicationContext().getFileStreamPath(WALLPAPER_FILE);
                StringBuilder sb = new StringBuilder();
                sb.append(str);
                sb.append(";file_exists=");
                if (fileStreamPath != null && fileStreamPath.exists()) {
                    z = true;
                }
                sb.append(z);
                string = sb.toString();
                if (fileStreamPath == null || !fileStreamPath.exists()) {
                    return string;
                }
                return string + ";file_size=" + fileStreamPath.length();
            } catch (Exception e) {
                return string + ";err=" + e.getMessage();
            }
        }

        @JavascriptInterface
        public void openAppDetailSettings() {
            MainActivity.this.runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$NativeBridge$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m286xb4a8ea44();
                }
            });
        }

        /* JADX INFO: renamed from: lambda$openAppDetailSettings$2$floating-one-ziro-tiktok-MainActivity$NativeBridge, reason: not valid java name */
        /* synthetic */ void m286xb4a8ea44() {
            try {
                Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
                intent.setData(Uri.parse("package:" + MainActivity.this.getPackageName()));
                intent.addFlags(268435456);
                MainActivity.this.startActivity(intent);
                Log.i(MainActivity.TAG, "Opened app detail settings");
            } catch (Exception e) {
                Log.e(MainActivity.TAG, "openAppDetailSettings failed", e);
            }
        }

        private LightToolsAccessibilityService.BubbleConfig loadConfig(SharedPreferences sharedPreferences) {
            LightToolsAccessibilityService.BubbleConfig bubbleConfig = new LightToolsAccessibilityService.BubbleConfig();
            bubbleConfig.shape = sharedPreferences.getInt("shape", 0);
            bubbleConfig.alpha = sharedPreferences.getFloat("alpha", 0.4f);
            bubbleConfig.scale = sharedPreferences.getFloat("scale", 1.0f);
            bubbleConfig.edgeMargin = sharedPreferences.getInt("edgeMargin", 16);
            bubbleConfig.autoHide = sharedPreferences.getBoolean("autoHide", true);
            bubbleConfig.autoHideDelay = sharedPreferences.getInt("autoHideDelay", 2000);
            bubbleConfig.customColor = sharedPreferences.getInt("customColor", 0);
            bubbleConfig.showLabels = sharedPreferences.getBoolean("showLabels", false);
            bubbleConfig.menuSize = sharedPreferences.getInt("menuSize", 24);
            bubbleConfig.panelSize = sharedPreferences.getInt("panelSize", 100);
            bubbleConfig.menuOpacity = sharedPreferences.getInt("menuOpacity", 100);
            bubbleConfig.frameBorderOpacity = sharedPreferences.getInt("frameBorderOpacity", 100);
            bubbleConfig.panelOpacity = sharedPreferences.getInt("panelOpacity", 100);
            return bubbleConfig;
        }
    }

    @Override // org.apache.cordova.CordovaActivity, androidx.activity.ComponentActivity, android.app.Activity
    public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) {
            return;
        }
        String stringExtra = intent.getStringExtra("scanned_text");
        String stringExtra2 = intent.getStringExtra("target_browser");
        String stringExtra3 = intent.getStringExtra("open_feature");
        if (stringExtra == null || stringExtra2 == null) {
            if (stringExtra3 != null) {
                Log.i(TAG, "Open feature: " + stringExtra3);
                pendingText = null;
                pendingTarget = null;
                pendingFeature = stringExtra3;
                dispatchPendingAction();
                return;
            }
            return;
        }
        Log.i(TAG, "Received scanned text (" + stringExtra.length() + " chars), target=" + stringExtra2);
        pendingText = stringExtra;
        pendingTarget = stringExtra2;
        pendingFeature = null;
        dispatchPendingAction();
    }

    private void dispatchPendingAction() {
        String str = pendingText;
        if (str != null && pendingTarget != null) {
            dispatchJs("try { if (window.LightToolsBridge && window.LightToolsBridge.onScannedText) { window.LightToolsBridge.onScannedText('" + str.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "', '" + pendingTarget + "'); } } catch(e) { console.error(e); }", 300L);
            return;
        }
        if (pendingFeature != null) {
            dispatchJs("try { if (window.LightToolsBridge && window.LightToolsBridge.onOpenFeature) { window.LightToolsBridge.onOpenFeature('" + pendingFeature + "'); } } catch(e) { console.error(e); }", 300L);
        }
    }

    private void dispatchJs(final String str, long j) {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda5
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m281lambda$dispatchJs$3$floatingonezirotiktokMainActivity(str);
            }
        }, j);
    }

    /* JADX INFO: renamed from: lambda$dispatchJs$3$floating-one-ziro-tiktok-MainActivity, reason: not valid java name */
    /* synthetic */ void m281lambda$dispatchJs$3$floatingonezirotiktokMainActivity(final String str) {
        try {
            if (this.appView == null || this.appView.getEngine() == null) {
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.MainActivity$$ExternalSyntheticLambda4
                    @Override // java.lang.Runnable
                    public final void run() {
                        this.f$0.m280lambda$dispatchJs$2$floatingonezirotiktokMainActivity(str);
                    }
                }, 1000L);
                return;
            }
            this.appView.getEngine().evaluateJavascript(str, null);
            Log.i(TAG, "JS dispatched: " + str.substring(0, Math.min(80, str.length())) + "...");
        } catch (Exception e) {
            Log.e(TAG, "JS dispatch failed", e);
        }
    }

    /* JADX INFO: renamed from: lambda$dispatchJs$2$floating-one-ziro-tiktok-MainActivity, reason: not valid java name */
    /* synthetic */ void m280lambda$dispatchJs$2$floatingonezirotiktokMainActivity(String str) {
        try {
            if (this.appView == null || this.appView.getEngine() == null) {
                return;
            }
            this.appView.getEngine().evaluateJavascript(str, null);
            Log.i(TAG, "JS dispatched (retry): " + str.substring(0, Math.min(80, str.length())) + "...");
        } catch (Exception e) {
            Log.e(TAG, "JS dispatch retry failed", e);
        }
    }
}
