package floating.one.ziro.tiktok;

import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.view.ViewCompat;

/* JADX INFO: loaded from: classes.dex */
public class FrameManager {
    private static final String K_H = "h";
    private static final String K_W = "w";
    private static final String K_X = "x";
    private static final String K_Y = "y";
    private static final String PREFS = "lighttools_frame";
    private static final String TAG = "FrameManager";
    private View bgView;
    private WindowManager.LayoutParams frameParams;
    private FrameLayout frameView;
    private boolean isShown = false;
    private OnScanListener listener;
    private final SharedPreferences prefs;
    private final LightToolsAccessibilityService service;
    private final WindowManager wm;

    public interface OnScanListener {
        void onCancel();

        void onScanConfirmed(int i, int i2, int i3, int i4);
    }

    private int applyOpacity(int i, int i2) {
        return (i & ViewCompat.MEASURED_SIZE_MASK) | (((int) ((i2 / 100.0f) * 255.0f)) << 24);
    }

    public FrameManager(LightToolsAccessibilityService lightToolsAccessibilityService) {
        this.service = lightToolsAccessibilityService;
        this.wm = (WindowManager) lightToolsAccessibilityService.getSystemService("window");
        this.prefs = lightToolsAccessibilityService.getSharedPreferences(PREFS, 0);
    }

    public void show(OnScanListener onScanListener) {
        this.listener = onScanListener;
        if (this.isShown) {
            hide();
        }
        this.frameView = createFrameView();
        this.frameParams = createOverlayParams();
        int i = this.service.getResources().getDisplayMetrics().widthPixels;
        int i2 = this.service.getResources().getDisplayMetrics().heightPixels;
        int i3 = (int) (((double) i) * 0.8d);
        int iDpToPx = dpToPx(200);
        int i4 = this.prefs.getInt(K_X, (i - i3) / 2);
        int i5 = this.prefs.getInt(K_Y, (i2 - iDpToPx) / 2);
        int i6 = this.prefs.getInt(K_W, i3);
        int i7 = this.prefs.getInt(K_H, iDpToPx);
        this.frameParams.width = i6;
        this.frameParams.height = i7;
        this.frameParams.x = i4;
        this.frameParams.y = i5;
        this.frameParams.gravity = 8388659;
        ViewGroup.LayoutParams layoutParams = this.frameView.getLayoutParams();
        if (layoutParams == null) {
            layoutParams = new FrameLayout.LayoutParams(i6, i7);
        } else {
            layoutParams.width = i6;
            layoutParams.height = i7;
        }
        this.frameView.setLayoutParams(layoutParams);
        try {
            this.wm.addView(this.frameView, this.frameParams);
            this.isShown = true;
            Log.i(TAG, "Frame shown at (" + i4 + "," + i5 + ") size " + i6 + K_X + i7);
        } catch (Exception e) {
            Log.e(TAG, "show", e);
        }
    }

    public void hide() {
        FrameLayout frameLayout = this.frameView;
        if (frameLayout != null) {
            if (this.frameParams != null && frameLayout.getWidth() > 0 && this.frameView.getHeight() > 0) {
                this.prefs.edit().putInt(K_X, this.frameParams.x).putInt(K_Y, this.frameParams.y).putInt(K_W, this.frameView.getWidth()).putInt(K_H, this.frameView.getHeight()).apply();
            }
            try {
                this.wm.removeView(this.frameView);
            } catch (Exception unused) {
            }
            this.frameView = null;
        }
        this.isShown = false;
    }

    private FrameLayout createFrameView() {
        FrameLayout frameLayout = new FrameLayout(this.service);
        int frameBorderOpacity = getFrameBorderOpacity();
        int iApplyOpacity = applyOpacity(-11549705, frameBorderOpacity);
        this.bgView = new View(this.service);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setStroke(dpToPx(2), iApplyOpacity);
        gradientDrawable.setCornerRadius(0.0f);
        this.bgView.setBackground(gradientDrawable);
        frameLayout.addView(this.bgView, new FrameLayout.LayoutParams(-1, -1));
        int iDpToPx = dpToPx(28);
        int[][] iArr = {new int[]{8388659, 0}, new int[]{8388661, 1}, new int[]{8388691, 2}, new int[]{8388693, 3}};
        for (int i = 0; i < 4; i++) {
            int[] iArr2 = iArr[i];
            View viewCreateCornerHandle = createCornerHandle(iArr2[1]);
            FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(iDpToPx, iDpToPx);
            layoutParams.gravity = iArr2[0];
            frameLayout.addView(viewCreateCornerHandle, layoutParams);
        }
        float f = frameBorderOpacity / 100.0f;
        if (f < 0.2f) {
            f = 0.2f;
        }
        if (f > 1.0f) {
            f = 1.0f;
        }
        LinearLayout linearLayout = new LinearLayout(this.service);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4));
        GradientDrawable gradientDrawable2 = new GradientDrawable();
        gradientDrawable2.setColor(0);
        gradientDrawable2.setCornerRadius(0.0f);
        linearLayout.setBackground(gradientDrawable2);
        linearLayout.setAlpha(f);
        View viewMakeBtn = makeBtn("✕", 0);
        viewMakeBtn.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FrameManager$$ExternalSyntheticLambda0
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                this.f$0.m241lambda$createFrameView$0$floatingonezirotiktokFrameManager(view);
            }
        });
        linearLayout.addView(viewMakeBtn);
        View viewMakeBtn2 = makeBtn("✓", 0);
        viewMakeBtn2.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FrameManager$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                this.f$0.m242lambda$createFrameView$1$floatingonezirotiktokFrameManager(view);
            }
        });
        linearLayout.addView(viewMakeBtn2);
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-2, -2);
        layoutParams2.gravity = 81;
        layoutParams2.bottomMargin = 0;
        frameLayout.addView(linearLayout, layoutParams2);
        setupDragAndResize(frameLayout);
        return frameLayout;
    }

    /* JADX INFO: renamed from: lambda$createFrameView$0$floating-one-ziro-tiktok-FrameManager, reason: not valid java name */
    /* synthetic */ void m241lambda$createFrameView$0$floatingonezirotiktokFrameManager(View view) {
        OnScanListener onScanListener = this.listener;
        if (onScanListener != null) {
            onScanListener.onCancel();
        }
    }

    /* JADX INFO: renamed from: lambda$createFrameView$1$floating-one-ziro-tiktok-FrameManager, reason: not valid java name */
    /* synthetic */ void m242lambda$createFrameView$1$floatingonezirotiktokFrameManager(View view) {
        FrameLayout frameLayout;
        if (this.listener == null || (frameLayout = this.frameView) == null) {
            return;
        }
        int[] iArr = new int[2];
        frameLayout.getLocationOnScreen(iArr);
        OnScanListener onScanListener = this.listener;
        int i = iArr[0];
        onScanListener.onScanConfirmed(i, iArr[1], this.frameView.getWidth() + i, iArr[1] + this.frameView.getHeight());
    }

    private View createCornerHandle(int i) {
        View view = new View(this.service);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dpToPx(4));
        view.setBackground(gradientDrawable);
        view.setOnTouchListener(new ResizeTouchListener(i));
        return view;
    }

    private class ResizeTouchListener implements View.OnTouchListener {
        private final int cornerIndex;
        private int startH;
        private float startRawX;
        private float startRawY;
        private int startW;
        private int startX;
        private int startY;

        ResizeTouchListener(int i) {
            this.cornerIndex = i;
        }

        @Override // android.view.View.OnTouchListener
        public boolean onTouch(View view, MotionEvent motionEvent) {
            int action = motionEvent.getAction();
            if (action == 0) {
                this.startRawX = motionEvent.getRawX();
                this.startRawY = motionEvent.getRawY();
                this.startW = FrameManager.this.frameView.getWidth();
                this.startH = FrameManager.this.frameView.getHeight();
                this.startX = FrameManager.this.frameParams.x;
                this.startY = FrameManager.this.frameParams.y;
                return true;
            }
            if (action == 1) {
                if (FrameManager.this.frameView.getWidth() > 0 && FrameManager.this.frameView.getHeight() > 0) {
                    FrameManager.this.prefs.edit().putInt(FrameManager.K_X, FrameManager.this.frameParams.x).putInt(FrameManager.K_Y, FrameManager.this.frameParams.y).putInt(FrameManager.K_W, FrameManager.this.frameView.getWidth()).putInt(FrameManager.K_H, FrameManager.this.frameView.getHeight()).apply();
                }
                return true;
            }
            int i = 0;
            if (action != 2) {
                return false;
            }
            float rawX = motionEvent.getRawX() - this.startRawX;
            float rawY = motionEvent.getRawY() - this.startRawY;
            int i2 = FrameManager.this.service.getResources().getDisplayMetrics().widthPixels;
            int i3 = FrameManager.this.service.getResources().getDisplayMetrics().heightPixels;
            int iDpToPx = FrameManager.this.dpToPx(120);
            int iDpToPx2 = FrameManager.this.dpToPx(100);
            int i4 = this.startW;
            int i5 = this.startH;
            int i6 = this.startX;
            int i7 = this.startY;
            int i8 = this.cornerIndex;
            if (i8 == 0) {
                int i9 = (int) rawX;
                i4 -= i9;
                int i10 = (int) rawY;
                i5 -= i10;
                i6 += i9;
                i7 += i10;
            } else if (i8 == 1) {
                i4 += (int) rawX;
                int i11 = (int) rawY;
                i5 -= i11;
                i7 += i11;
            } else if (i8 == 2) {
                int i12 = (int) rawX;
                i4 -= i12;
                i5 += (int) rawY;
                i6 += i12;
            } else if (i8 == 3) {
                i4 += (int) rawX;
                i5 += (int) rawY;
            }
            if (i4 >= iDpToPx) {
                iDpToPx = i4;
            } else if (i8 == 0 || i8 == 2) {
                i6 -= iDpToPx - i4;
            }
            if (i5 >= iDpToPx2) {
                iDpToPx2 = i5;
            } else if (i8 == 0 || i8 == 1) {
                i7 -= iDpToPx2 - i5;
            }
            if (iDpToPx > i2) {
                iDpToPx = i2;
            }
            if (iDpToPx2 > i3 - FrameManager.this.dpToPx(56)) {
                iDpToPx2 = i3 - FrameManager.this.dpToPx(56);
            }
            if (i6 < 0) {
                iDpToPx += i6;
                i6 = 0;
            }
            if (i7 < 0) {
                iDpToPx2 += i7;
            } else {
                i = i7;
            }
            if (i6 + iDpToPx > i2) {
                iDpToPx = i2 - i6;
            }
            if (i + iDpToPx2 > i3 - FrameManager.this.dpToPx(56)) {
                iDpToPx2 = (i3 - FrameManager.this.dpToPx(56)) - i;
            }
            FrameManager.this.frameParams.width = iDpToPx;
            FrameManager.this.frameParams.height = iDpToPx2;
            FrameManager.this.frameParams.x = i6;
            FrameManager.this.frameParams.y = i;
            ViewGroup.LayoutParams layoutParams = FrameManager.this.frameView.getLayoutParams();
            layoutParams.width = iDpToPx;
            layoutParams.height = iDpToPx2;
            FrameManager.this.frameView.setLayoutParams(layoutParams);
            try {
                FrameManager.this.wm.updateViewLayout(FrameManager.this.frameView, FrameManager.this.frameParams);
            } catch (Exception unused) {
            }
            return true;
        }
    }

    private void setupDragAndResize(FrameLayout frameLayout) {
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.FrameManager.1
            private int frameStartX;
            private int frameStartY;
            private boolean isDragging;
            private float touchStartX;
            private float touchStartY;

            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent motionEvent) {
                int action = motionEvent.getAction();
                if (action == 0) {
                    this.touchStartX = motionEvent.getRawX();
                    this.touchStartY = motionEvent.getRawY();
                    this.frameStartX = FrameManager.this.frameParams.x;
                    this.frameStartY = FrameManager.this.frameParams.y;
                    this.isDragging = false;
                    return true;
                }
                if (action == 1) {
                    if (this.isDragging && FrameManager.this.frameView.getWidth() > 0 && FrameManager.this.frameView.getHeight() > 0) {
                        FrameManager.this.prefs.edit().putInt(FrameManager.K_X, FrameManager.this.frameParams.x).putInt(FrameManager.K_Y, FrameManager.this.frameParams.y).putInt(FrameManager.K_W, FrameManager.this.frameView.getWidth()).putInt(FrameManager.K_H, FrameManager.this.frameView.getHeight()).apply();
                        Log.i(FrameManager.TAG, "Drag end: saved pos(" + FrameManager.this.frameParams.x + "," + FrameManager.this.frameParams.y + ") size(" + FrameManager.this.frameView.getWidth() + FrameManager.K_X + FrameManager.this.frameView.getHeight() + ")");
                    }
                    return true;
                }
                if (action != 2) {
                    return false;
                }
                float rawX = motionEvent.getRawX() - this.touchStartX;
                float rawY = motionEvent.getRawY() - this.touchStartY;
                if (Math.abs(rawX) > 5.0f || Math.abs(rawY) > 5.0f) {
                    this.isDragging = true;
                    FrameManager.this.frameParams.x = this.frameStartX + ((int) rawX);
                    FrameManager.this.frameParams.y = this.frameStartY + ((int) rawY);
                    int i = FrameManager.this.service.getResources().getDisplayMetrics().widthPixels;
                    int i2 = FrameManager.this.service.getResources().getDisplayMetrics().heightPixels;
                    FrameManager.this.frameParams.x = Math.max(0, Math.min(i - view.getWidth(), FrameManager.this.frameParams.x));
                    FrameManager.this.frameParams.y = Math.max(0, Math.min((i2 - view.getHeight()) - FrameManager.this.dpToPx(56), FrameManager.this.frameParams.y));
                    try {
                        FrameManager.this.wm.updateViewLayout(FrameManager.this.frameView, FrameManager.this.frameParams);
                    } catch (Exception unused) {
                    }
                }
                return true;
            }
        });
    }

    private View makeBtn(String str, int i) {
        TextView textView = new TextView(this.service);
        textView.setText(str);
        if (i == 0) {
            if ("✓".equals(str)) {
                textView.setTextColor(-15681151);
            } else if ("✕".equals(str) || "✖".equals(str)) {
                textView.setTextColor(-1568477);
            } else {
                textView.setTextColor(-1);
            }
        } else {
            textView.setTextColor(-1);
        }
        textView.setTextSize(14.0f);
        textView.setGravity(17);
        int iDpToPx = dpToPx(4);
        textView.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(0.0f);
        textView.setBackground(gradientDrawable);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(dpToPx(28), dpToPx(28));
        layoutParams.setMarginStart(dpToPx(6));
        textView.setLayoutParams(layoutParams);
        return textView;
    }

    private WindowManager.LayoutParams createOverlayParams() {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams();
        layoutParams.type = 2032;
        layoutParams.format = -3;
        layoutParams.flags = 16777736;
        layoutParams.width = -2;
        layoutParams.height = -2;
        layoutParams.gravity = 8388659;
        return layoutParams;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dpToPx(int i) {
        return (int) (i * this.service.getResources().getDisplayMetrics().density);
    }

    private int getFrameBorderOpacity() {
        try {
            int i = this.service.getSharedPreferences("lighttools_prefs", 0).getInt("frameBorderOpacity", 100);
            if (i < 20) {
                i = 20;
            }
            if (i > 100) {
                return 100;
            }
            return i;
        } catch (Exception unused) {
            return 100;
        }
    }
}
