package floating.one.ziro.tiktok;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class LightToolsPlugin extends CordovaPlugin {
    private static final String PREFS = "lighttools_prefs";
    private static final String TAG = "LightToolsPlugin";

    /* JADX WARN: Code duplicated, block: B:30:0x0071  */
    @Override // org.apache.cordova.CordovaPlugin
    public boolean execute(String str, JSONArray jSONArray, final CallbackContext callbackContext) {
        Log.i(TAG, "Execute: " + str);
        try {
            if (str == null) {
                callbackContext.error("No action");
                return true;
            }
            switch (str) {
                case "isAccessibilityEnabled":
                    try {
                        boolean zIsAccessibilityEnabled = isAccessibilityEnabled();
                        Log.i(TAG, "Accessibility enabled: " + zIsAccessibilityEnabled);
                        callbackContext.success(zIsAccessibilityEnabled ? "1" : "0");
                        break;
                    } catch (Exception e) {
                        Log.e(TAG, "isAccessibilityEnabled error", e);
                        callbackContext.error("Check failed: " + e.getMessage());
                    }
                    return true;
                case "openAccessibilitySettings":
                    openAccessibilitySettings();
                    callbackContext.success("opened");
                    return true;
                case "showBubble":
                    this.cordova.getThreadPool().execute(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda3
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m269lambda$execute$0$floatingonezirotiktokLightToolsPlugin(callbackContext);
                        }
                    });
                    return true;
                case "hideBubble":
                    this.cordova.getThreadPool().execute(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda4
                        @Override // java.lang.Runnable
                        public final void run() {
                            LightToolsPlugin.lambda$execute$1(callbackContext);
                        }
                    });
                    return true;
                case "updateBubbleConfig":
                    updateBubbleConfig(jSONArray.optJSONObject(0));
                    callbackContext.success("ok");
                    return true;
                case "setEnabledFeatures":
                    setEnabledFeatures(jSONArray.optJSONArray(0));
                    callbackContext.success("ok");
                    return true;
                case "minimizeApp":
                    this.cordova.getActivity().runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda5
                        @Override // java.lang.Runnable
                        public final void run() {
                            this.f$0.m270lambda$execute$2$floatingonezirotiktokLightToolsPlugin(callbackContext);
                        }
                    });
                    return true;
                default:
                    callbackContext.error("Unknown action: " + str);
                    return true;
            }
            Log.e(TAG, "Fatal error in " + str, e);
            callbackContext.error("Fatal: " + e.getMessage());
            return true;
        } catch (Exception e2) {
            Log.e(TAG, "Fatal error in " + str, e2);
            callbackContext.error("Fatal: " + e2.getMessage());
            return true;
        }
    }

    /* JADX INFO: renamed from: lambda$execute$0$floating-one-ziro-tiktok-LightToolsPlugin, reason: not valid java name */
    /* synthetic */ void m269lambda$execute$0$floatingonezirotiktokLightToolsPlugin(CallbackContext callbackContext) {
        try {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService == null) {
                callbackContext.error("Service belum aktif. Aktifkan accessibility di Settings dulu.");
                return;
            }
            SharedPreferences sharedPreferences = this.cordova.getActivity().getSharedPreferences(PREFS, 0);
            lightToolsAccessibilityService.updateConfig(loadConfig(sharedPreferences));
            String string = sharedPreferences.getString("enabled_features", "google_search,google_ai,translate,gallery,camera");
            ArrayList arrayList = new ArrayList();
            for (String str : string.split(",")) {
                if (!str.trim().isEmpty()) {
                    arrayList.add(str.trim());
                }
            }
            lightToolsAccessibilityService.setEnabledFeatures(arrayList);
            lightToolsAccessibilityService.showBubble();
            callbackContext.success("ok");
        } catch (Exception e) {
            Log.e(TAG, "showBubble error", e);
            callbackContext.error("Gagal: " + e.getMessage());
        }
    }

    static /* synthetic */ void lambda$execute$1(CallbackContext callbackContext) {
        try {
            LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
            if (lightToolsAccessibilityService != null) {
                lightToolsAccessibilityService.hideBubble();
            }
            callbackContext.success("ok");
        } catch (Exception e) {
            callbackContext.error("Gagal hide: " + e.getMessage());
        }
    }

    /* JADX INFO: renamed from: lambda$execute$2$floating-one-ziro-tiktok-LightToolsPlugin, reason: not valid java name */
    /* synthetic */ void m270lambda$execute$2$floatingonezirotiktokLightToolsPlugin(CallbackContext callbackContext) {
        try {
            this.cordova.getActivity().moveTaskToBack(true);
            callbackContext.success("ok");
        } catch (Exception e) {
            callbackContext.error("Gagal minimize: " + e.getMessage());
        }
    }

    private boolean isAccessibilityEnabled() {
        Context applicationContext = this.cordova.getActivity().getApplicationContext();
        if (applicationContext == null) {
            return false;
        }
        try {
            if (Settings.Secure.getInt(applicationContext.getContentResolver(), "accessibility_enabled") == 1) {
                String string = Settings.Secure.getString(applicationContext.getContentResolver(), "enabled_accessibility_services");
                StringBuilder sb = new StringBuilder();
                sb.append(applicationContext.getPackageName());
                sb.append("/floating.one.ziro.tiktok.LightToolsAccessibilityService");
                return string != null && string.contains(sb.toString());
            }
        } catch (Exception e) {
            Log.e(TAG, "check a11y", e);
        }
        return false;
    }

    private void openAccessibilitySettings() {
        this.cordova.getActivity().runOnUiThread(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda1
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m271xe574584d();
            }
        });
    }

    /* JADX INFO: renamed from: lambda$openAccessibilitySettings$3$floating-one-ziro-tiktok-LightToolsPlugin, reason: not valid java name */
    /* synthetic */ void m271xe574584d() {
        try {
            Intent intent = new Intent("android.settings.ACCESSIBILITY_SETTINGS");
            intent.addFlags(268435456);
            this.cordova.getActivity().startActivity(intent);
            Log.i(TAG, "Opened accessibility settings");
        } catch (Exception e) {
            Log.e(TAG, "Failed to open settings", e);
        }
    }

    private void updateBubbleConfig(JSONObject jSONObject) {
        if (jSONObject == null) {
            return;
        }
        final SharedPreferences sharedPreferences = this.cordova.getActivity().getSharedPreferences(PREFS, 0);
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
        editorEdit.apply();
        this.cordova.getThreadPool().execute(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda2
            @Override // java.lang.Runnable
            public final void run() {
                this.f$0.m272x21d9a998(sharedPreferences);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$updateBubbleConfig$4$floating-one-ziro-tiktok-LightToolsPlugin, reason: not valid java name */
    /* synthetic */ void m272x21d9a998(SharedPreferences sharedPreferences) {
        LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
        if (lightToolsAccessibilityService != null) {
            lightToolsAccessibilityService.updateConfig(loadConfig(sharedPreferences));
        }
    }

    private void setEnabledFeatures(JSONArray jSONArray) {
        if (jSONArray == null) {
            return;
        }
        final ArrayList arrayList = new ArrayList();
        for (int i = 0; i < jSONArray.length(); i++) {
            arrayList.add(jSONArray.optString(i));
        }
        this.cordova.getActivity().getSharedPreferences(PREFS, 0).edit().putString("enabled_features", TextUtils.join(",", arrayList)).apply();
        this.cordova.getThreadPool().execute(new Runnable() { // from class: floating.one.ziro.tiktok.LightToolsPlugin$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                LightToolsPlugin.lambda$setEnabledFeatures$5(arrayList);
            }
        });
    }

    static /* synthetic */ void lambda$setEnabledFeatures$5(List list) {
        LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
        if (lightToolsAccessibilityService != null) {
            lightToolsAccessibilityService.setEnabledFeatures(list);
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
        return bubbleConfig;
    }
}
