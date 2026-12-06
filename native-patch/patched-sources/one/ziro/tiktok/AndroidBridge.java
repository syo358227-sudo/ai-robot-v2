package floating.one.ziro.tiktok;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.webkit.JavascriptInterface;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class AndroidBridge {
    private static final String PREFS = "lighttools_prefs";
    private static final String TAG = "AndroidBridge";
    private final LightToolsPlugin plugin;

    public AndroidBridge(LightToolsPlugin lightToolsPlugin) {
        this.plugin = lightToolsPlugin;
    }

    @JavascriptInterface
    public String isAccessibilityEnabled() {
        try {
            Context context = this.plugin.webView.getContext();
            if (Settings.Secure.getInt(context.getContentResolver(), "accessibility_enabled") == 1) {
                String string = Settings.Secure.getString(context.getContentResolver(), "enabled_accessibility_services");
                StringBuilder sb = new StringBuilder();
                sb.append(context.getPackageName());
                sb.append("/floating.one.ziro.tiktok.LightToolsAccessibilityService");
                return (string == null || !string.contains(sb.toString())) ? "0" : "1";
            }
        } catch (Exception e) {
            Log.e(TAG, "isAccessibilityEnabled", e);
        }
        return "0";
    }

    @JavascriptInterface
    public void openAccessibilitySettings() {
        this.plugin.cordova.getActivity().runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.AndroidBridge$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m188xfab29206();
            }
        });
    }

    /* JADX INFO: renamed from: lambda$openAccessibilitySettings$0$floating-one-ziro-tiktok-AndroidBridge, reason: not valid java name */
    /* synthetic */ void m188xfab29206() {
        try {
            Intent intent = new Intent("android.settings.ACCESSIBILITY_SETTINGS");
            intent.addFlags(268435456);
            this.plugin.cordova.getActivity().startActivity(intent);
            Log.i(TAG, "Opened accessibility settings");
        } catch (Exception e) {
            Log.e(TAG, "openAccessibilitySettings", e);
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
                SharedPreferences sharedPreferences = this.plugin.cordova.getActivity().getSharedPreferences(PREFS, 0);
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
            Log.e(TAG, "triggerOverlayBubble", e);
            return "error: " + e.getMessage();
        }
    }

    @JavascriptInterface
    public String updateBubbleConfig(String str) {
        try {
            JSONObject jSONObject = new JSONObject(str);
            int i = 0;
            SharedPreferences sharedPreferences = this.plugin.cordova.getActivity().getSharedPreferences(PREFS, 0);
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
            if (jSONObject.has("keyboardOpacity")) {
                editorEdit.putInt("keyboardOpacity", jSONObject.optInt("keyboardOpacity"));
            }
            editorEdit.apply();
            if (jSONObject.has("galleryPhotoCount")) {
                int iOptInt = jSONObject.optInt("galleryPhotoCount", 12);
                if (iOptInt < 1) {
                    iOptInt = 1;
                }
                if (iOptInt > 100) {
                    iOptInt = 100;
                }
                try {
                    AppCompatActivity activity = this.plugin.cordova.getActivity();
                    File file = new File(activity.getFilesDir(), "gallery_settings.json");
                    JSONObject jSONObject2 = new JSONObject();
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
                            jSONObject2 = new JSONObject(new String(bArr, "UTF-8"));
                        } catch (Throwable unused) {
                        }
                    }
                    jSONObject2.put("gallery_photo_count", iOptInt);
                    jSONObject2.put("updated_at", System.currentTimeMillis());
                    File file2 = new File(activity.getFilesDir(), "gallery_settings.json.tmp");
                    FileOutputStream fileOutputStream = new FileOutputStream(file2);
                    fileOutputStream.write(jSONObject2.toString().getBytes("UTF-8"));
                    fileOutputStream.flush();
                    fileOutputStream.getFD().sync();
                    fileOutputStream.close();
                    file2.renameTo(file);
                    Log.i(TAG, "Gallery photo count saved to file: " + iOptInt);
                } catch (Throwable th) {
                    Log.w(TAG, "Gallery settings file write failed", th);
                }
            }
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService != null) {
                lightToolsAccessibilityService.updateConfig(loadConfig(sharedPreferences));
                return "ok";
            }
            return "ok";
        } catch (Exception e) {
            Log.e(TAG, "updateBubbleConfig", e);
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
            this.plugin.cordova.getActivity().getSharedPreferences(PREFS, 0).edit().putString("enabled_features", TextUtils.join(",", arrayList)).apply();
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
    public String minimizeApp() {
        try {
            this.plugin.cordova.getActivity().runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.AndroidBridge$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    this.f$0.m187lambda$minimizeApp$1$floatingonezirotiktokAndroidBridge();
                }
            });
            return "ok";
        } catch (Exception e) {
            return "error: " + e.getMessage();
        }
    }

    /* JADX INFO: renamed from: lambda$minimizeApp$1$floating-one-ziro-tiktok-AndroidBridge, reason: not valid java name */
    /* synthetic */ void m187lambda$minimizeApp$1$floatingonezirotiktokAndroidBridge() {
        this.plugin.cordova.getActivity().moveTaskToBack(true);
    }

    @JavascriptInterface
    public String isReady() {
        return "1";
    }

    private LightToolsAccessibilityService.BubbleConfig loadConfig(SharedPreferences sharedPreferences) {
        LightToolsAccessibilityService.BubbleConfig bubbleConfig = new LightToolsAccessibilityService.BubbleConfig();
        bubbleConfig.shape = sharedPreferences.getInt("shape", 0);
        bubbleConfig.alpha = sharedPreferences.getFloat("alpha", 0.6f);
        bubbleConfig.scale = sharedPreferences.getFloat("scale", 1.0f);
        bubbleConfig.edgeMargin = sharedPreferences.getInt("edgeMargin", 16);
        bubbleConfig.autoHide = sharedPreferences.getBoolean("autoHide", true);
        bubbleConfig.autoHideDelay = sharedPreferences.getInt("autoHideDelay", 2000);
        return bubbleConfig;
    }
}
