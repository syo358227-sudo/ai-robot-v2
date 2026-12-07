package floating.one.ziro.tiktok;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.GravityCompat;
import java.util.ArrayList;
import java.util.List;
import kotlin.text.Typography;

/* JADX INFO: loaded from: classes.dex */
public class KeyboardOverlayManager {
    private static final long CAPS_HOLD_MS = 300;
    private static final int COLOR_ACCENT = -11549705;
    private static final int COLOR_CLOSE_BG = 788529151;
    private static final int COLOR_KEY_ACTIVE = -11549705;
    private static final int COLOR_KEY_BG = -870043062;
    private static final int COLOR_KEY_SPECIAL = -868792481;
    private static final int COLOR_PANEL_BG = -435348690;
    private static final int COLOR_PANEL_EDGE = 1078969335;
    private static final int COLOR_TEXT = -1838339;
    private static final int COLOR_TEXT_DARK = -16118233;
    private static final String TAG = "KeyboardOverlay";
    private static boolean sCaps = false;
    private static View sOverlay = null;
    private static boolean sShift = false;
    private static long sShiftDownAt = 0;
    private static boolean sSymbols = false;
    private static WebView sTargetWebView;
    private static final Handler sShiftHandler = new Handler(Looper.getMainLooper());
    private static Runnable sShiftHoldCheck = null;
    private static FrameLayout sShiftKey = null;
    private static ImageView sShiftIcon = null;
    private static GradientDrawable sShiftBg = null;
    private static View sShiftCapsBar = null;
    private static LinearLayout sLettersPage = null;
    private static LinearLayout sSymbolsPage = null;
    private static final List<TextView> sLetterKeys = new ArrayList();
    private static final List<String> sLetterChars = new ArrayList();
    private static final Handler sBkspHandler = new Handler(Looper.getMainLooper());
    private static Runnable sBkspRepeat = null;

    public static boolean isShowing() {
        return sOverlay != null;
    }

    public static void toggle(LightToolsAccessibilityService lightToolsAccessibilityService, WebView webView) {
        try {
            if (sOverlay != null) {
                hide(lightToolsAccessibilityService);
            } else {
                show(lightToolsAccessibilityService, webView);
            }
        } catch (Throwable th) {
            Log.e(TAG, "toggle failed", th);
        }
    }

    public static void show(LightToolsAccessibilityService lightToolsAccessibilityService, WebView webView) {
        if (lightToolsAccessibilityService == null || webView == null) {
            Log.w(TAG, "show: service/target null, skip");
            return;
        }
        hide(lightToolsAccessibilityService);
        sTargetWebView = webView;
        sShift = false;
        sCaps = false;
        sSymbols = false;
        float keyboardAlpha = getKeyboardAlpha(lightToolsAccessibilityService);
        View viewBuildKeyboardOverlay = buildKeyboardOverlay(lightToolsAccessibilityService, keyboardAlpha);
        if (viewBuildKeyboardOverlay == null) {
            return;
        }
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams();
        layoutParams.type = 2032;
        layoutParams.format = -3;
        layoutParams.flags = 16777224;
        if (keyboardAlpha <= 0.01f) {
            layoutParams.flags |= 16;
            Log.i(TAG, "Keyboard alpha 0% → FLAG_NOT_TOUCHABLE (invisible + pass-through)");
        }
        layoutParams.width = -1;
        layoutParams.height = -2;
        layoutParams.gravity = 80;
        try {
            ((WindowManager) lightToolsAccessibilityService.getSystemService("window")).addView(viewBuildKeyboardOverlay, layoutParams);
            sOverlay = viewBuildKeyboardOverlay;
            Log.i(TAG, "Keyboard panel shown (custom keyboard, bukan IME system)");
        } catch (Throwable th) {
            Log.e(TAG, "Failed to show keyboard panel", th);
            sOverlay = null;
            sTargetWebView = null;
        }
    }

    public static void hide(LightToolsAccessibilityService lightToolsAccessibilityService) {
        if (sOverlay != null) {
            try {
                ((WindowManager) lightToolsAccessibilityService.getSystemService("window")).removeView(sOverlay);
            } catch (Throwable unused) {
            }
            sOverlay = null;
        }
        sTargetWebView = null;
        sShift = false;
        sCaps = false;
        sSymbols = false;
        sShiftKey = null;
        sShiftIcon = null;
        sShiftBg = null;
        sShiftCapsBar = null;
        sLettersPage = null;
        sSymbolsPage = null;
        sLetterKeys.clear();
        sLetterChars.clear();
        cancelCapsHold();
        sShiftDownAt = 0L;
        stopBackspaceRepeat();
    }

    private static View buildKeyboardOverlay(final LightToolsAccessibilityService lightToolsAccessibilityService, float f) {
        try {
            int iDpToPx = dpToPx(lightToolsAccessibilityService, 42);
            int iDpToPx2 = dpToPx(lightToolsAccessibilityService, 46);
            FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
            frameLayout.setBackgroundColor(0);
            LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
            linearLayout.setOrientation(1);
            int iDpToPx3 = dpToPx(lightToolsAccessibilityService, 6);
            linearLayout.setPadding(iDpToPx3, iDpToPx3, iDpToPx3, iDpToPx3);
            GradientDrawable gradientDrawable = new GradientDrawable();
            gradientDrawable.setColor(COLOR_PANEL_BG);
            gradientDrawable.setCornerRadius(dpToPx(lightToolsAccessibilityService, 16));
            gradientDrawable.setStroke(dpToPx(lightToolsAccessibilityService, 1), COLOR_PANEL_EDGE);
            linearLayout.setBackground(gradientDrawable);
            linearLayout.setAlpha(f);
            Log.i(TAG, "Keyboard panel alpha set to " + f + " (keyboardOpacity pref)");
            FrameLayout frameLayout2 = new FrameLayout(lightToolsAccessibilityService);
            frameLayout2.setLayoutParams(new LinearLayout.LayoutParams(-1, dpToPx(lightToolsAccessibilityService, 26)));
            TextView textView = new TextView(lightToolsAccessibilityService);
            textView.setText("✕");
            textView.setTextColor(-1);
            textView.setTextSize(14.0f);
            textView.setGravity(17);
            textView.setClickable(true);
            textView.setFocusable(true);
            GradientDrawable gradientDrawable2 = new GradientDrawable();
            gradientDrawable2.setColor(COLOR_CLOSE_BG);
            gradientDrawable2.setCornerRadius(dpToPx(lightToolsAccessibilityService, 7));
            textView.setBackground(gradientDrawable2);
            attachPressAnim(textView);
            textView.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda5
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    KeyboardOverlayManager.lambda$buildKeyboardOverlay$0(lightToolsAccessibilityService, view);
                }
            });
            frameLayout2.addView(textView, new FrameLayout.LayoutParams(dpToPx(lightToolsAccessibilityService, 40), dpToPx(lightToolsAccessibilityService, 26), GravityCompat.END));
            linearLayout.addView(frameLayout2);
            LinearLayout linearLayoutBuildLettersPage = buildLettersPage(lightToolsAccessibilityService, iDpToPx, iDpToPx2);
            sLettersPage = linearLayoutBuildLettersPage;
            linearLayout.addView(linearLayoutBuildLettersPage, new LinearLayout.LayoutParams(-1, -2));
            LinearLayout linearLayoutBuildSymbolsPage = buildSymbolsPage(lightToolsAccessibilityService, iDpToPx, iDpToPx2);
            sSymbolsPage = linearLayoutBuildSymbolsPage;
            linearLayoutBuildSymbolsPage.setVisibility(8);
            linearLayout.addView(sSymbolsPage, new LinearLayout.LayoutParams(-1, -2));
            frameLayout.addView(linearLayout, new FrameLayout.LayoutParams(-1, -2));
            return frameLayout;
        } catch (Throwable th) {
            Log.e(TAG, "buildKeyboardOverlay failed", th);
            return null;
        }
    }

    static /* synthetic */ void lambda$buildKeyboardOverlay$0(LightToolsAccessibilityService lightToolsAccessibilityService, View view) {
        try {
            Log.i(TAG, "Tombol ✕ diklik → tutup panel keyboard");
            hide(lightToolsAccessibilityService);
        } catch (Throwable unused) {
        }
    }

    private static LinearLayout buildLettersPage(final LightToolsAccessibilityService lightToolsAccessibilityService, int i, int i2) {
        LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        String[] strArr = {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"};
        String[] strArr2 = {"a", "s", "d", "f", "g", "h", "j", "k", "l"};
        String[] strArr3 = {"z", "x", "c", "v", "b", "n", "m"};
        LinearLayout linearLayout2 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout2.setOrientation(0);
        for (int i3 = 0; i3 < 10; i3++) {
            linearLayout2.addView(makeLetterKey(lightToolsAccessibilityService, strArr[i3], i), rowLp(i));
        }
        linearLayout.addView(linearLayout2, pageLp());
        LinearLayout linearLayout3 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(dpToPx(lightToolsAccessibilityService, 18), 0, dpToPx(lightToolsAccessibilityService, 18), 0);
        for (int i4 = 0; i4 < 9; i4++) {
            linearLayout3.addView(makeLetterKey(lightToolsAccessibilityService, strArr2[i4], i), rowLp(i));
        }
        linearLayout.addView(linearLayout3, pageLp());
        LinearLayout linearLayout4 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout4.setOrientation(0);
        linearLayout4.addView(makeShiftKey(lightToolsAccessibilityService, i), shiftLp(i));
        for (int i5 = 0; i5 < 7; i5++) {
            linearLayout4.addView(makeLetterKey(lightToolsAccessibilityService, strArr3[i5], i), rowLp(i));
        }
        linearLayout4.addView(makeBackspaceKey(lightToolsAccessibilityService, i), shiftLp(i));
        linearLayout.addView(linearLayout4, pageLp());
        LinearLayout linearLayout5 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout5.setOrientation(0);
        TextView textViewMakeTextKey = makeTextKey(lightToolsAccessibilityService, "?123", COLOR_KEY_SPECIAL, i2);
        textViewMakeTextKey.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.switchPage();
            }
        });
        attachPressAnim(textViewMakeTextKey);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i2, 2.2f);
        layoutParams.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey, layoutParams);
        TextView textViewMakeTextKey2 = makeTextKey(lightToolsAccessibilityService, "", COLOR_KEY_BG, i2);
        textViewMakeTextKey2.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda8
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.sendChar(lightToolsAccessibilityService, " ");
            }
        });
        attachPressAnim(textViewMakeTextKey2);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, i2, 5.6f);
        layoutParams2.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey2, layoutParams2);
        TextView textViewMakeTextKey3 = makeTextKey(lightToolsAccessibilityService, "Enter", COLOR_KEY_SPECIAL, i2);
        textViewMakeTextKey3.setTextSize(13.0f);
        textViewMakeTextKey3.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda9
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.sendEnter(lightToolsAccessibilityService);
            }
        });
        attachPressAnim(textViewMakeTextKey3);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(0, i2, 2.2f);
        layoutParams3.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey3, layoutParams3);
        linearLayout.addView(linearLayout5, pageLp());
        return linearLayout;
    }

    private static LinearLayout buildSymbolsPage(final LightToolsAccessibilityService lightToolsAccessibilityService, int i, int i2) {
        LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        String[] strArr = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"};
        String[] strArr2 = {"@", "#", "$", "%", "&", "-", "+", "(", ")"};
        String[] strArr3 = {".", ",", "'", "\"", ":", ";", "!", "?"};
        LinearLayout linearLayout2 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout2.setOrientation(0);
        for (int i3 = 0; i3 < 10; i3++) {
            linearLayout2.addView(makeSymbolKey(lightToolsAccessibilityService, strArr[i3], i), rowLp(i));
        }
        linearLayout.addView(linearLayout2, pageLp());
        LinearLayout linearLayout3 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(dpToPx(lightToolsAccessibilityService, 18), 0, dpToPx(lightToolsAccessibilityService, 18), 0);
        for (int i4 = 0; i4 < 9; i4++) {
            linearLayout3.addView(makeSymbolKey(lightToolsAccessibilityService, strArr2[i4], i), rowLp(i));
        }
        linearLayout.addView(linearLayout3, pageLp());
        LinearLayout linearLayout4 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout4.setOrientation(0);
        linearLayout4.setPadding(dpToPx(lightToolsAccessibilityService, 9), 0, dpToPx(lightToolsAccessibilityService, 9), 0);
        for (int i5 = 0; i5 < 8; i5++) {
            linearLayout4.addView(makeSymbolKey(lightToolsAccessibilityService, strArr3[i5], i), rowLp(i));
        }
        linearLayout4.addView(makeBackspaceKey(lightToolsAccessibilityService, i), shiftLp(i));
        linearLayout.addView(linearLayout4, pageLp());
        LinearLayout linearLayout5 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout5.setOrientation(0);
        TextView textViewMakeTextKey = makeTextKey(lightToolsAccessibilityService, "ABC", COLOR_KEY_SPECIAL, i2);
        textViewMakeTextKey.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda10
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.switchPage();
            }
        });
        attachPressAnim(textViewMakeTextKey);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i2, 2.2f);
        layoutParams.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey, layoutParams);
        TextView textViewMakeTextKey2 = makeTextKey(lightToolsAccessibilityService, "", COLOR_KEY_BG, i2);
        textViewMakeTextKey2.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda11
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.sendChar(lightToolsAccessibilityService, " ");
            }
        });
        attachPressAnim(textViewMakeTextKey2);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, i2, 5.6f);
        layoutParams2.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey2, layoutParams2);
        TextView textViewMakeTextKey3 = makeTextKey(lightToolsAccessibilityService, "Enter", COLOR_KEY_SPECIAL, i2);
        textViewMakeTextKey3.setTextSize(13.0f);
        textViewMakeTextKey3.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda12
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.sendEnter(lightToolsAccessibilityService);
            }
        });
        attachPressAnim(textViewMakeTextKey3);
        LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(0, i2, 2.2f);
        layoutParams3.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        linearLayout5.addView(textViewMakeTextKey3, layoutParams3);
        linearLayout.addView(linearLayout5, pageLp());
        return linearLayout;
    }

    private static LinearLayout.LayoutParams rowLp(int i) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i, 1.0f);
        layoutParams.setMargins(dpToPxStatic(3), 0, dpToPxStatic(3), 0);
        return layoutParams;
    }

    private static LinearLayout.LayoutParams shiftLp(int i) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i, 1.4f);
        layoutParams.setMargins(dpToPxStatic(3), 0, dpToPxStatic(3), 0);
        return layoutParams;
    }

    private static LinearLayout.LayoutParams pageLp() {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.topMargin = dpToPxStatic(4);
        return layoutParams;
    }

    private static void animatePressDown(View view) {
        try {
            view.animate().scaleX(0.88f).scaleY(0.88f).setDuration(50L).start();
            view.setAlpha(0.72f);
        } catch (Throwable unused) {
        }
    }

    private static void animatePressUp(View view) {
        try {
            view.animate().scaleX(1.0f).scaleY(1.0f).setDuration(130L).start();
            view.setAlpha(1.0f);
        } catch (Throwable unused) {
        }
    }

    private static void attachPressAnim(View view) {
        view.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda1
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view2, MotionEvent motionEvent) {
                return KeyboardOverlayManager.lambda$attachPressAnim$7(view2, motionEvent);
            }
        });
    }

    static /* synthetic */ boolean lambda$attachPressAnim$7(View view, MotionEvent motionEvent) {
        try {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                animatePressDown(view);
            } else if (actionMasked == 1 || actionMasked == 3) {
                animatePressUp(view);
            }
            return false;
        } catch (Throwable unused) {
            return false;
        }
    }

    private static TextView makeLetterKey(final LightToolsAccessibilityService lightToolsAccessibilityService, final String str, int i) {
        TextView textViewMakeTextKey = makeTextKey(lightToolsAccessibilityService, str, COLOR_KEY_BG, i);
        sLetterKeys.add(textViewMakeTextKey);
        sLetterChars.add(str);
        textViewMakeTextKey.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda3
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.lambda$makeLetterKey$8(str, lightToolsAccessibilityService, view);
            }
        });
        attachPressAnim(textViewMakeTextKey);
        return textViewMakeTextKey;
    }

    static /* synthetic */ void lambda$makeLetterKey$8(String str, LightToolsAccessibilityService lightToolsAccessibilityService, View view) {
        try {
            if (sShift || sCaps) {
                str = str.toUpperCase();
            }
            sendChar(lightToolsAccessibilityService, str);
            if (sShift) {
                sShift = false;
                updateShiftVisual();
                updateCaseVisual();
            }
        } catch (Throwable unused) {
        }
    }

    private static TextView makeSymbolKey(final LightToolsAccessibilityService lightToolsAccessibilityService, final String str, int i) {
        TextView textViewMakeTextKey = makeTextKey(lightToolsAccessibilityService, str, COLOR_KEY_BG, i);
        textViewMakeTextKey.setTextSize(14.0f);
        textViewMakeTextKey.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                KeyboardOverlayManager.sendChar(lightToolsAccessibilityService, str);
            }
        });
        attachPressAnim(textViewMakeTextKey);
        return textViewMakeTextKey;
    }

    private static TextView makeTextKey(Context context, String str, int i, int i2) {
        TextView textView = new TextView(context);
        textView.setText(str);
        textView.setTextColor(COLOR_TEXT);
        textView.setTextSize(15.0f);
        textView.setGravity(17);
        textView.setClickable(true);
        textView.setFocusable(true);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dpToPx(context, 8));
        textView.setBackground(gradientDrawable);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i2, 1.0f);
        layoutParams.setMargins(dpToPx(context, 3), 0, dpToPx(context, 3), 0);
        textView.setLayoutParams(layoutParams);
        return textView;
    }

    private static FrameLayout makeShiftKey(final LightToolsAccessibilityService lightToolsAccessibilityService, int i) {
        FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
        frameLayout.setClickable(true);
        frameLayout.setFocusable(true);
        frameLayout.setPadding(0, 0, 0, 0);
        GradientDrawable gradientDrawable = new GradientDrawable();
        sShiftBg = gradientDrawable;
        gradientDrawable.setColor(COLOR_KEY_SPECIAL);
        sShiftBg.setCornerRadius(dpToPx(lightToolsAccessibilityService, 8));
        frameLayout.setBackground(sShiftBg);
        try {
            int identifier = lightToolsAccessibilityService.getResources().getIdentifier("ic_kb_shift", "drawable", lightToolsAccessibilityService.getPackageName());
            if (identifier != 0) {
                ImageView imageView = new ImageView(lightToolsAccessibilityService);
                sShiftIcon = imageView;
                imageView.setImageResource(identifier);
                sShiftIcon.setColorFilter(COLOR_TEXT);
                sShiftIcon.setScaleType(ImageView.ScaleType.CENTER);
                int iDpToPx = dpToPx(lightToolsAccessibilityService, 24);
                frameLayout.addView(sShiftIcon, new FrameLayout.LayoutParams(iDpToPx, iDpToPx, 17));
            } else {
                TextView textView = new TextView(lightToolsAccessibilityService);
                textView.setText("Shift");
                textView.setTextColor(COLOR_TEXT);
                textView.setTextSize(12.0f);
                textView.setGravity(17);
                frameLayout.addView(textView, new FrameLayout.LayoutParams(-2, -2, 17));
            }
        } catch (Throwable th) {
            Log.w(TAG, "Shift icon setup failed: " + th.getMessage());
        }
        try {
            GradientDrawable gradientDrawable2 = new GradientDrawable();
            gradientDrawable2.setColor(COLOR_TEXT_DARK);
            gradientDrawable2.setCornerRadius(dpToPx(lightToolsAccessibilityService, 2));
            View view = new View(lightToolsAccessibilityService);
            sShiftCapsBar = view;
            view.setBackground(gradientDrawable2);
            sShiftCapsBar.setVisibility(8);
            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(dpToPx(lightToolsAccessibilityService, 20), dpToPx(lightToolsAccessibilityService, 3), 81);
            layoutParams.bottomMargin = dpToPx(lightToolsAccessibilityService, 3);
            frameLayout.addView(sShiftCapsBar, layoutParams);
        } catch (Throwable th2) {
            Log.w(TAG, "Shift caps bar setup failed: " + th2.getMessage());
        }
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda2
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view2, MotionEvent motionEvent) {
                return KeyboardOverlayManager.lambda$makeShiftKey$10(lightToolsAccessibilityService, view2, motionEvent);
            }
        });
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(0, i, 1.4f);
        layoutParams2.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        frameLayout.setLayoutParams(layoutParams2);
        sShiftKey = frameLayout;
        return frameLayout;
    }

    static /* synthetic */ boolean lambda$makeShiftKey$10(LightToolsAccessibilityService lightToolsAccessibilityService, View view, MotionEvent motionEvent) {
        try {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                animatePressDown(view);
                view.setPressed(true);
                sShiftDownAt = SystemClock.uptimeMillis();
                scheduleCapsHold(lightToolsAccessibilityService);
                return true;
            }
            if (actionMasked != 1 && actionMasked != 3) {
                return false;
            }
            animatePressUp(view);
            view.setPressed(false);
            long jUptimeMillis = sShiftDownAt > 0 ? SystemClock.uptimeMillis() - sShiftDownAt : 0L;
            boolean z = jUptimeMillis >= CAPS_HOLD_MS;
            cancelCapsHold();
            sShiftDownAt = 0L;
            if (!z) {
                if (sCaps) {
                    sCaps = false;
                    sShift = false;
                } else {
                    sShift = !sShift;
                }
                updateShiftVisual();
                updateCaseVisual();
                Log.i(TAG, "Shift klik → shift=" + sShift + ", caps=" + sCaps);
            } else {
                Log.i(TAG, "Shift ditahan " + jUptimeMillis + "ms → caps=" + sCaps);
            }
            return true;
        } catch (Throwable unused) {
            return true;
        }
    }

    private static FrameLayout makeBackspaceKey(final LightToolsAccessibilityService lightToolsAccessibilityService, int i) {
        FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
        frameLayout.setClickable(true);
        frameLayout.setFocusable(true);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(COLOR_KEY_SPECIAL);
        gradientDrawable.setCornerRadius(dpToPx(lightToolsAccessibilityService, 8));
        frameLayout.setBackground(gradientDrawable);
        try {
            int identifier = lightToolsAccessibilityService.getResources().getIdentifier("ic_kb_backspace", "drawable", lightToolsAccessibilityService.getPackageName());
            if (identifier != 0) {
                ImageView imageView = new ImageView(lightToolsAccessibilityService);
                imageView.setImageResource(identifier);
                imageView.setColorFilter(COLOR_TEXT);
                imageView.setScaleType(ImageView.ScaleType.CENTER);
                int iDpToPx = dpToPx(lightToolsAccessibilityService, 24);
                frameLayout.addView(imageView, new FrameLayout.LayoutParams(iDpToPx, iDpToPx, 17));
            } else {
                TextView textView = new TextView(lightToolsAccessibilityService);
                textView.setText("Del");
                textView.setTextColor(COLOR_TEXT);
                textView.setTextSize(12.0f);
                textView.setGravity(17);
                frameLayout.addView(textView, new FrameLayout.LayoutParams(-2, -2, 17));
            }
        } catch (Throwable th) {
            Log.w(TAG, "Backspace icon setup failed: " + th.getMessage());
        }
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda4
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                return KeyboardOverlayManager.lambda$makeBackspaceKey$11(lightToolsAccessibilityService, view, motionEvent);
            }
        });
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, i, 1.4f);
        layoutParams.setMargins(dpToPx(lightToolsAccessibilityService, 3), 0, dpToPx(lightToolsAccessibilityService, 3), 0);
        frameLayout.setLayoutParams(layoutParams);
        return frameLayout;
    }

    static /* synthetic */ boolean lambda$makeBackspaceKey$11(LightToolsAccessibilityService lightToolsAccessibilityService, View view, MotionEvent motionEvent) {
        try {
            int actionMasked = motionEvent.getActionMasked();
            if (actionMasked == 0) {
                animatePressDown(view);
                view.setPressed(true);
                sendBackspace(lightToolsAccessibilityService);
                startBackspaceRepeat(lightToolsAccessibilityService);
                return true;
            }
            if (actionMasked != 1 && actionMasked != 3) {
                return false;
            }
            animatePressUp(view);
            view.setPressed(false);
            stopBackspaceRepeat();
            return true;
        } catch (Throwable unused) {
            return true;
        }
    }

    private static void scheduleCapsHold(LightToolsAccessibilityService lightToolsAccessibilityService) {
        cancelCapsHold();
        Runnable runnable = new Runnable() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager.1
            @Override // java.lang.Runnable
            public void run() {
                try {
                    if (KeyboardOverlayManager.sShiftDownAt <= 0 || SystemClock.uptimeMillis() - KeyboardOverlayManager.sShiftDownAt < KeyboardOverlayManager.CAPS_HOLD_MS) {
                        return;
                    }
                    KeyboardOverlayManager.sCaps = true;
                    KeyboardOverlayManager.sShift = false;
                    KeyboardOverlayManager.updateShiftVisual();
                    KeyboardOverlayManager.updateCaseVisual();
                    Log.i(KeyboardOverlayManager.TAG, "Shift ditahan ≥0.3s → CAPS LOCK ON");
                } catch (Throwable unused) {
                }
            }
        };
        sShiftHoldCheck = runnable;
        sShiftHandler.postDelayed(runnable, CAPS_HOLD_MS);
    }

    private static void cancelCapsHold() {
        Runnable runnable = sShiftHoldCheck;
        if (runnable != null) {
            sShiftHandler.removeCallbacks(runnable);
            sShiftHoldCheck = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void updateShiftVisual() {
        try {
            int i = 0;
            boolean z = sShift || sCaps;
            GradientDrawable gradientDrawable = sShiftBg;
            if (gradientDrawable != null) {
                gradientDrawable.setColor(z ? -11549705 : COLOR_KEY_SPECIAL);
            }
            ImageView imageView = sShiftIcon;
            if (imageView != null) {
                imageView.setColorFilter(z ? COLOR_TEXT_DARK : COLOR_TEXT);
            }
            View view = sShiftCapsBar;
            if (view != null) {
                if (!sCaps) {
                    i = 8;
                }
                view.setVisibility(i);
            }
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void updateCaseVisual() {
        try {
            int i = 0;
            boolean z = sShift || sCaps;
            while (true) {
                List<TextView> list = sLetterKeys;
                if (i >= list.size()) {
                    return;
                }
                List<String> list2 = sLetterChars;
                if (i >= list2.size()) {
                    return;
                }
                TextView textView = list.get(i);
                String upperCase = list2.get(i);
                if (textView != null && upperCase != null) {
                    if (z) {
                        upperCase = upperCase.toUpperCase();
                    }
                    textView.setText(upperCase);
                }
                i++;
            }
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void switchPage() {
        try {
            boolean z = sSymbols;
            int i = 0;
            sSymbols = !z;
            LinearLayout linearLayout = sLettersPage;
            if (linearLayout != null) {
                linearLayout.setVisibility(!z ? 8 : 0);
            }
            LinearLayout linearLayout2 = sSymbolsPage;
            if (linearLayout2 != null) {
                if (!sSymbols) {
                    i = 8;
                }
                linearLayout2.setVisibility(i);
            }
        } catch (Throwable unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void sendChar(LightToolsAccessibilityService lightToolsAccessibilityService, String str) {
        injectKeyboardJs(lightToolsAccessibilityService, "char", str);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void sendBackspace(LightToolsAccessibilityService lightToolsAccessibilityService) {
        injectKeyboardJs(lightToolsAccessibilityService, "backspace", "");
    }

    private static void startBackspaceRepeat(final LightToolsAccessibilityService lightToolsAccessibilityService) {
        stopBackspaceRepeat();
        Runnable runnable = new Runnable() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager.2
            @Override // java.lang.Runnable
            public void run() {
                try {
                    KeyboardOverlayManager.sendBackspace(lightToolsAccessibilityService);
                } catch (Throwable unused) {
                }
                KeyboardOverlayManager.sBkspHandler.postDelayed(this, 50L);
            }
        };
        sBkspRepeat = runnable;
        sBkspHandler.postDelayed(runnable, 350L);
    }

    private static void stopBackspaceRepeat() {
        Runnable runnable = sBkspRepeat;
        if (runnable != null) {
            sBkspHandler.removeCallbacks(runnable);
            sBkspRepeat = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void sendEnter(LightToolsAccessibilityService lightToolsAccessibilityService) {
        injectKeyboardJs(lightToolsAccessibilityService, "enter", "");
    }

    private static void injectKeyboardJs(LightToolsAccessibilityService lightToolsAccessibilityService, final String str, String str2) {
        try {
            WebView webView = sTargetWebView;
            if (webView == null) {
                Log.w(TAG, "injectKeyboardJs: target null, skip");
            } else {
                webView.evaluateJavascript(buildKeyboardJs(str, str2), new ValueCallback() { // from class: floating.one.ziro.tiktok.KeyboardOverlayManager$$ExternalSyntheticLambda6
                    @Override // android.webkit.ValueCallback
                    public final void onReceiveValue(Object obj) {
                        KeyboardOverlayManager.lambda$injectKeyboardJs$12(str, (String) obj);
                    }
                });
            }
        } catch (Throwable th) {
            Log.e(TAG, "injectKeyboardJs failed", th);
        }
    }

    static /* synthetic */ void lambda$injectKeyboardJs$12(String str, String str2) {
        if (str2 != null) {
            try {
                if (str2.contains("NOFIELD")) {
                    Log.w(TAG, "KB JS: NOFIELD — kotak input Google gak ketemu di page ini");
                    return;
                }
            } catch (Throwable unused) {
                return;
            }
        }
        Log.i(TAG, "KB JS: " + str + " → " + str2);
    }

    private static String buildKeyboardJs(String str, String str2) {
        return "(function(){try{var ACT=" + jstr(str) + ";var ARG=" + jstr(str2) + ";function typable(el){if(!el)return false;try{if(el.isContentEditable)return true;}catch(e){}var t='';try{t=(el.tagName||'').toUpperCase();}catch(e){return false;}if(t==='TEXTAREA')return true;if(t==='INPUT'){var ty='text';try{ty=((el.getAttribute?el.getAttribute('type'):(el.type||'text'))+'').toLowerCase();}catch(e){}if(ty==='')return true;var ok=['text','search','email','url','tel','number','password','date','time'];for(var i=0;i<ok.length;i++){if(ok[i]===ty)return true;}return false;}return false;}var el=document.activeElement;if(!typable(el)){var sels=['textarea[name=\"q\"]','input[name=\"q\"]','textarea','input[type=\"search\"]','input[type=\"text\"]','input:not([type])','div[contenteditable=\"true\"]'];el=null;for(var i=0;i<sels.length;i++){var c=document.querySelector(sels[i]);if(c&&typable(c)){el=c;try{c.focus();}catch(e){}break;}}}if(!typable(el))return 'NOFIELD';function fireInput(){try{el.dispatchEvent(new Event('input',{bubbles:true}));}catch(e){}try{el.dispatchEvent(new Event('change',{bubbles:true}));}catch(e){}}function curVal(){var v='';try{v=(el.value==null?'':String(el.value));}catch(e){v=(el.textContent||'');}return v;}function setVal(v){try{el.value=v;}catch(e){el.textContent=v;}}if(ACT==='char'){setVal(curVal()+ARG);fireInput();return 'OK';}if(ACT==='backspace'){var v=curVal();if(v.length>0){setVal(v.substring(0,v.length-1));fireInput();}return 'OK';}if(ACT==='enter'){try{var kd=new KeyboardEvent('keydown',{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true});el.dispatchEvent(kd);var ku=new KeyboardEvent('keyup',{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true});el.dispatchEvent(ku);}catch(e){}fireInput();setTimeout(function(){try{if(!el||!document.body||!document.body.contains(el))return;var f=(el.closest?el.closest('form'):null);if(f){if(f.requestSubmit){f.requestSubmit();}else{f.submit();}}else{var btn=document.querySelector('button[name=\"btnK\"],input[name=\"btnK\"],button[type=\"submit\"],input[type=\"submit\"]');if(btn)btn.click();}}catch(e){}},350);return 'OK';}return 'UNKNOWN';}catch(e){return 'ERR:'+(e&&e.message?e.message:e);}})()";
    }

    private static String jstr(String str) {
        if (str == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(str.length() + 8);
        sb.append(Typography.quote);
        for (int i = 0; i < str.length(); i++) {
            char cCharAt = str.charAt(i);
            if (cCharAt == '\t') {
                sb.append("\\t");
            } else if (cCharAt == '\n') {
                sb.append("\\n");
            } else if (cCharAt == '\r') {
                sb.append("\\r");
            } else if (cCharAt == '\"') {
                sb.append("\\\"");
            } else if (cCharAt == '\\') {
                sb.append("\\\\");
            } else if (cCharAt < ' ') {
                sb.append(String.format("\\u%04x", Integer.valueOf(cCharAt)));
            } else {
                sb.append(cCharAt);
            }
        }
        sb.append(Typography.quote);
        return sb.toString();
    }

    private static float getKeyboardAlpha(Context context) {
        try {
            int i = context.getSharedPreferences("lighttools_prefs", 0).getInt("keyboardOpacity", 90);
            int i2 = i >= 0 ? i : 0;
            if (i2 > 100) {
                i2 = 100;
            }
            return i2 / 100.0f;
        } catch (Throwable unused) {
            return 0.9f;
        }
    }

    private static int dpToPx(Context context, int i) {
        return (int) (i * context.getResources().getDisplayMetrics().density);
    }

    private static int dpToPxStatic(int i) {
        return (int) (i * Resources.getSystem().getDisplayMetrics().density);
    }
}
