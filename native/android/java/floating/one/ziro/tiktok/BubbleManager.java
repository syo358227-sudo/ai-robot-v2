package floating.one.ziro.tiktok;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.core.view.ViewCompat;
import java.io.File;
import java.io.FileInputStream;
import java.util.List;
import org.json.JSONObject;

/* JADX INFO: loaded from: classes.dex */
public class BubbleManager {
    private static final String TAG = "BubbleManager";
    private WindowManager.LayoutParams bubbleParams;
    private BubbleShapeView bubbleShapeView;
    private int bubbleStartX;
    private int bubbleStartY;
    private View bubbleView;
    private LightToolsAccessibilityService.BubbleConfig config;
    private int currentX;
    private int currentY;
    private int defaultX;
    private int defaultY;
    private WindowManager.LayoutParams dismissMarkerParams;
    private TextView dismissMarkerText;
    private View dismissMarkerView;
    private View edgeSwipeListener;
    private WindowManager.LayoutParams edgeSwipeParams;
    private List<String> enabledFeatures;
    private WindowManager.LayoutParams menuParams;
    private View menuView;
    private final LightToolsAccessibilityService service;
    private float touchStartX;
    private float touchStartY;
    private final WindowManager wm;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isShown = false;
    private boolean isHidden = false;
    private boolean isDragging = false;
    private boolean isDismissZone = false;
    private boolean isDismissOverlapping = false;
    private boolean isDismissedHidden = false;
    private final Runnable autoHideRunnable = new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager.5
        @Override // java.lang.Runnable
        public void run() {
            Log.i(BubbleManager.TAG, "Auto-hide triggered: isShown=" + BubbleManager.this.isShown + " isHidden=" + BubbleManager.this.isHidden + " autoHide=" + BubbleManager.this.config.autoHide);
            if (BubbleManager.this.isShown && !BubbleManager.this.isHidden && BubbleManager.this.config.autoHide) {
                BubbleManager.this.hideToEdge();
            }
        }
    };

    public BubbleManager(LightToolsAccessibilityService lightToolsAccessibilityService, LightToolsAccessibilityService.BubbleConfig bubbleConfig) {
        this.service = lightToolsAccessibilityService;
        this.config = bubbleConfig;
        this.wm = (WindowManager) lightToolsAccessibilityService.getSystemService("window");
        int i = lightToolsAccessibilityService.getResources().getDisplayMetrics().widthPixels;
        int i2 = lightToolsAccessibilityService.getResources().getDisplayMetrics().heightPixels;
        int iDpToPx = dpToPx(56);
        int iDpToPx2 = (i - iDpToPx) - dpToPx(bubbleConfig.edgeMargin);
        this.defaultX = iDpToPx2;
        int i3 = (i2 - iDpToPx) / 2;
        this.defaultY = i3;
        this.currentX = iDpToPx2;
        this.currentY = i3;
    }

    public void updateConfig(LightToolsAccessibilityService.BubbleConfig bubbleConfig) {
        ViewGroup.LayoutParams layoutParams;
        this.config = bubbleConfig;
        Log.i(TAG, "updateConfig CALLED: scale=" + bubbleConfig.scale + " alpha=" + bubbleConfig.alpha + " edgeMargin=" + bubbleConfig.edgeMargin + " menuOpacity=" + bubbleConfig.menuOpacity + " menuSize=" + bubbleConfig.menuSize + " isShown=" + this.isShown);
        if (this.isShown && this.bubbleView != null) {
            BubbleShapeView bubbleShapeView = this.bubbleShapeView;
            if (bubbleShapeView != null) {
                bubbleShapeView.updateConfig(this.config);
                this.bubbleShapeView.requestLayout();
                this.bubbleShapeView.invalidate();
                Log.i(TAG, "Shape updated + invalidated + requestLayout");
            }
            int iDpToPx = (int) (dpToPx(56) * this.config.scale);
            if (iDpToPx < dpToPx(16)) {
                iDpToPx = dpToPx(16);
            }
            Log.i(TAG, "Resizing container to " + iDpToPx + "px");
            try {
                ViewGroup.LayoutParams layoutParams2 = this.bubbleView.getLayoutParams();
                if (layoutParams2 != null) {
                    layoutParams2.width = iDpToPx;
                    layoutParams2.height = iDpToPx;
                    this.bubbleView.setLayoutParams(layoutParams2);
                }
                BubbleShapeView bubbleShapeView2 = this.bubbleShapeView;
                if (bubbleShapeView2 != null && (layoutParams = bubbleShapeView2.getLayoutParams()) != null) {
                    layoutParams.width = iDpToPx;
                    layoutParams.height = iDpToPx;
                    this.bubbleShapeView.setLayoutParams(layoutParams);
                }
                this.bubbleParams.width = iDpToPx;
                this.bubbleParams.height = iDpToPx;
                this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
                Log.i(TAG, "Container resized OK");
            } catch (Exception e) {
                Log.e(TAG, "Resize failed", e);
            }
            int i = this.service.getResources().getDisplayMetrics().widthPixels;
            int width = this.bubbleView.getWidth();
            if (width > 0) {
                iDpToPx = width;
            }
            int iDpToPx2 = dpToPx(this.config.edgeMargin);
            int i2 = this.currentX + (iDpToPx / 2) < i / 2 ? iDpToPx2 : (i - iDpToPx) - iDpToPx2;
            int iDpToPx3 = dpToPx(8);
            int i3 = (-iDpToPx) + iDpToPx3;
            if (i2 < i3) {
                i2 = i3;
            }
            int i4 = i - iDpToPx3;
            if (i2 > i4) {
                i2 = i4;
            }
            Log.i(TAG, "Position update: " + this.currentX + " -> " + i2 + " (margin=" + iDpToPx2 + ")");
            this.bubbleParams.x = i2;
            try {
                this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
                Log.i(TAG, "Position updated OK");
            } catch (Exception e2) {
                Log.e(TAG, "Position update failed", e2);
            }
            this.currentX = i2;
        } else {
            StringBuilder sb = new StringBuilder("updateConfig SKIPPED: isShown=");
            sb.append(this.isShown);
            sb.append(" bubbleView=");
            sb.append(this.bubbleView != null);
            Log.w(TAG, sb.toString());
        }
        if (this.menuView != null) {
            Log.i(TAG, "Menu is open — rebuilding with new config (menuOpacity=" + bubbleConfig.menuOpacity + ")");
            WindowManager.LayoutParams layoutParams3 = this.menuParams;
            int i5 = layoutParams3 != null ? layoutParams3.x : 0;
            WindowManager.LayoutParams layoutParams4 = this.menuParams;
            int i6 = layoutParams4 != null ? layoutParams4.y : 0;
            hideMenu();
            showMenu();
            WindowManager.LayoutParams layoutParams5 = this.menuParams;
            if (layoutParams5 != null) {
                layoutParams5.x = i5;
                this.menuParams.y = i6;
                try {
                    this.wm.updateViewLayout(this.menuView, this.menuParams);
                } catch (Exception unused) {
                }
            }
        }
    }

    public void setEnabledFeatures(List<String> list) {
        this.enabledFeatures = list;
    }

    public boolean isBubbleShown() {
        return this.isShown && this.bubbleView != null;
    }

    public void show() {
        if (this.isShown) {
            return;
        }
        if (this.bubbleView != null) {
            hide();
        }
        this.bubbleView = createBubbleView();
        WindowManager.LayoutParams layoutParamsCreateOverlayParams = createOverlayParams();
        this.bubbleParams = layoutParamsCreateOverlayParams;
        layoutParamsCreateOverlayParams.x = this.currentX;
        this.bubbleParams.y = this.currentY;
        this.bubbleParams.gravity = 8388659;
        try {
            this.wm.addView(this.bubbleView, this.bubbleParams);
            this.isShown = true;
            this.isHidden = false;
            this.isDismissedHidden = false;
            removeEdgeSwipeListener();
            Log.i(TAG, "Bubble shown at (" + this.currentX + "," + this.currentY + ")");
        } catch (Exception e) {
            Log.e(TAG, "show", e);
        }
    }

    public void hide() {
        View view = this.bubbleView;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception unused) {
            }
            this.bubbleView = null;
        }
        if (this.menuView != null) {
            hideMenu();
        }
        hideDismissMarker();
        removeEdgeSwipeListener();
        this.isShown = false;
        this.isHidden = false;
        this.isDismissedHidden = false;
        this.handler.removeCallbacks(this.autoHideRunnable);
    }

    private void forceAutoHide() {
        this.handler.removeCallbacks(this.autoHideRunnable);
        if (this.config.autoHide) {
            Log.i(TAG, "FORCE auto-hide in " + this.config.autoHideDelay + "ms");
            this.handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager.1
                @Override // java.lang.Runnable
                public void run() {
                    Log.i(BubbleManager.TAG, "Auto-hide FIRED! isShown=" + BubbleManager.this.isShown + " isHidden=" + BubbleManager.this.isHidden);
                    if (!BubbleManager.this.isShown || BubbleManager.this.isHidden) {
                        return;
                    }
                    BubbleManager.this.hideToEdge();
                }
            }, (long) this.config.autoHideDelay);
        }
    }

    private View createBubbleView() {
        int iDpToPx = (int) (dpToPx(56) * this.config.scale);
        if (iDpToPx < dpToPx(16)) {
            iDpToPx = dpToPx(16);
        }
        FrameLayout frameLayout = new FrameLayout(this.service);
        frameLayout.setLayoutParams(new FrameLayout.LayoutParams(iDpToPx, iDpToPx));
        frameLayout.setLayerType(2, null);
        BubbleShapeView bubbleShapeView = new BubbleShapeView(this.service, this.config);
        this.bubbleShapeView = bubbleShapeView;
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(iDpToPx, iDpToPx);
        layoutParams.gravity = 17;
        frameLayout.addView(bubbleShapeView, layoutParams);
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.BubbleManager.2
            private int initialX = 0;
            private int initialY = 0;
            private float initialTouchX = 0.0f;
            private float initialTouchY = 0.0f;
            private boolean isMoving = false;

            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent motionEvent) {
                int action = motionEvent.getAction();
                if (action == 0) {
                    this.initialX = BubbleManager.this.bubbleParams.x;
                    this.initialY = BubbleManager.this.bubbleParams.y;
                    this.initialTouchX = motionEvent.getRawX();
                    this.initialTouchY = motionEvent.getRawY();
                    this.isMoving = false;
                    BubbleManager.this.isDismissZone = false;
                    BubbleManager.this.isDismissOverlapping = false;
                    if (BubbleManager.this.isHidden) {
                        BubbleManager.this.unhide();
                    }
                    view.setAlpha(1.0f);
                    return true;
                }
                if (action == 1) {
                    if (BubbleManager.this.isDismissOverlapping) {
                        BubbleManager.this.hideDismissMarker();
                        BubbleManager.this.dismissBubbleToHide();
                    } else if (!this.isMoving) {
                        BubbleManager.this.hideDismissMarker();
                        BubbleManager.this.showMenu();
                    } else {
                        BubbleManager.this.hideDismissMarker();
                        BubbleManager.this.animateToEdge();
                    }
                    return true;
                }
                if (action != 2) {
                    return false;
                }
                int rawX = (int) (motionEvent.getRawX() - this.initialTouchX);
                int rawY = (int) (motionEvent.getRawY() - this.initialTouchY);
                if (Math.abs(rawX) > 10 || Math.abs(rawY) > 10) {
                    this.isMoving = true;
                }
                if (this.isMoving) {
                    int i = this.initialX + rawX;
                    int i2 = this.initialY + rawY;
                    int i3 = BubbleManager.this.service.getResources().getDisplayMetrics().widthPixels;
                    int i4 = BubbleManager.this.service.getResources().getDisplayMetrics().heightPixels;
                    int width = view.getWidth() > 0 ? view.getWidth() : BubbleManager.this.dpToPx(56);
                    int height = view.getHeight() > 0 ? view.getHeight() : BubbleManager.this.dpToPx(56);
                    int iMax = Math.max((-width) + BubbleManager.this.dpToPx(20), Math.min(i3 - BubbleManager.this.dpToPx(20), i));
                    int iMax2 = Math.max(0, Math.min((i4 - height) - BubbleManager.this.dpToPx(56), i2));
                    BubbleManager.this.bubbleParams.x = iMax;
                    BubbleManager.this.bubbleParams.y = iMax2;
                    try {
                        BubbleManager.this.wm.updateViewLayout(BubbleManager.this.bubbleView, BubbleManager.this.bubbleParams);
                    } catch (Exception unused) {
                    }
                    BubbleManager.this.currentX = iMax;
                    BubbleManager.this.currentY = iMax2;
                    BubbleManager.this.updateDismissZone(iMax, iMax2, width, height, i3, i4);
                }
                return true;
            }
        });
        return frameLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void updateDismissZone(int i, int i2, int i3, int i4, int i5, int i6) {
        int i7 = i6 / 2;
        int iDpToPx = dpToPx(100);
        int i8 = (i4 / 2) + i2;
        boolean z = false;
        if (Math.abs(((i3 / 2) + i) - (i5 / 2)) < iDpToPx && Math.abs(i8 - i7) < iDpToPx) {
            if (!this.isDismissZone) {
                this.isDismissZone = true;
                showDismissMarker(i5, i6);
            }
            WindowManager.LayoutParams layoutParams = this.dismissMarkerParams;
            if (layoutParams != null) {
                int i9 = layoutParams.x;
                int i10 = this.dismissMarkerParams.y;
                int i11 = this.dismissMarkerParams.width;
                boolean z2 = i4 + i2 > i10 && i2 < i10 + this.dismissMarkerParams.height;
                boolean z3 = i3 + i > i9 && i < i9 + i11;
                if (z2 && z3) {
                    z = true;
                }
                if (z != this.isDismissOverlapping) {
                    this.isDismissOverlapping = z;
                    updateDismissMarkerVisual(z);
                    return;
                }
                return;
            }
            return;
        }
        if (this.isDismissZone) {
            this.isDismissZone = false;
            this.isDismissOverlapping = false;
            hideDismissMarker();
        }
    }

    private void showDismissMarker(int i, int i2) {
        if (this.dismissMarkerView == null) {
            this.dismissMarkerView = createDismissMarkerView();
            WindowManager.LayoutParams layoutParamsCreateOverlayParams = createOverlayParams();
            this.dismissMarkerParams = layoutParamsCreateOverlayParams;
            layoutParamsCreateOverlayParams.width = dpToPx(60);
            this.dismissMarkerParams.height = dpToPx(60);
            this.dismissMarkerParams.x = (i - dpToPx(60)) / 2;
            this.dismissMarkerParams.y = (i2 / 2) + dpToPx(80);
            this.dismissMarkerParams.gravity = 8388659;
            this.dismissMarkerParams.flags = 16777752;
            try {
                this.wm.addView(this.dismissMarkerView, this.dismissMarkerParams);
                Log.i(TAG, "Dismiss marker ✕ shown at center");
            } catch (Exception e) {
                Log.e(TAG, "showDismissMarker", e);
            }
        }
    }

    private View createDismissMarkerView() {
        TextView textView = new TextView(this.service);
        textView.setText("✕");
        textView.setTextColor(-1);
        textView.setTextSize(28.0f);
        textView.setGravity(17);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(-871296751);
        gradientDrawable.setCornerRadius(dpToPx(30));
        gradientDrawable.setStroke(dpToPx(2), -44462);
        textView.setBackground(gradientDrawable);
        this.dismissMarkerText = textView;
        return textView;
    }

    private void updateDismissMarkerVisual(boolean z) {
        if (this.dismissMarkerText == null) {
            return;
        }
        GradientDrawable gradientDrawable = new GradientDrawable();
        if (z) {
            gradientDrawable.setColor(-59580);
            gradientDrawable.setCornerRadius(dpToPx(30));
            gradientDrawable.setStroke(dpToPx(3), -1);
        } else {
            gradientDrawable.setColor(-871296751);
            gradientDrawable.setCornerRadius(dpToPx(30));
            gradientDrawable.setStroke(dpToPx(2), -44462);
        }
        this.dismissMarkerText.setBackground(gradientDrawable);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void hideDismissMarker() {
        View view = this.dismissMarkerView;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception unused) {
            }
            this.dismissMarkerView = null;
            this.dismissMarkerText = null;
        }
        this.isDismissZone = false;
        this.isDismissOverlapping = false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void dismissBubbleToHide() {
        final View view = this.bubbleView;
        if (view == null) {
            return;
        }
        view.animate().alpha(0.0f).setDuration(250L).start();
        final float scaleX = view.getScaleX();
        final float scaleY = view.getScaleY();
        view.animate().scaleX(0.5f).scaleY(0.5f).setDuration(250L).start();
        this.handler.postDelayed(new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda11
            @Override // java.lang.Runnable
            public final void run() {
                m213xa56d75a3(view, scaleX, scaleY);
            }
        }, 260L);
    }

    /* JADX INFO: renamed from: lambda$dismissBubbleToHide$0$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m213xa56d75a3(View view, float f, float f2) {
        try {
            this.wm.removeView(view);
        } catch (Exception unused) {
        }
        view.setScaleX(f);
        view.setScaleY(f2);
        view.setAlpha(1.0f);
        this.bubbleView = null;
        this.isShown = false;
        this.isHidden = false;
        this.isDismissedHidden = true;
        try {
            this.service.getSharedPreferences("lighttools_prefs", 0).edit().putBoolean("user_hid_bubble", true).apply();
        } catch (Throwable unused2) {
        }
        setupEdgeSwipeListener();
        showHint("Bubble disembunyikan. Swipe dari tepi kiri ke kanan untuk memunculkan kembali.");
        Log.i(TAG, "Bubble dismissed-hidden. Edge swipe listener installed.");
    }

    private void setupEdgeSwipeListener() {
        if (this.edgeSwipeListener != null) {
            return;
        }
        this.edgeSwipeListener = new View(this.service) { // from class: floating.one.ziro.tiktok.BubbleManager.3
            private long startTime;
            private float startX;
            private float startY;

            @Override // android.view.View
            public boolean onTouchEvent(MotionEvent motionEvent) {
                int action = motionEvent.getAction();
                if (action == 0) {
                    this.startX = motionEvent.getRawX();
                    this.startY = motionEvent.getRawY();
                    this.startTime = System.currentTimeMillis();
                    return true;
                }
                if (action != 1) {
                    return false;
                }
                float rawX = motionEvent.getRawX() - this.startX;
                float fAbs = Math.abs(motionEvent.getRawY() - this.startY);
                long jCurrentTimeMillis = System.currentTimeMillis() - this.startTime;
                if (rawX > BubbleManager.this.dpToPx(100) && fAbs < BubbleManager.this.dpToPx(80) && jCurrentTimeMillis < 600) {
                    Log.i(BubbleManager.TAG, "Edge swipe detected (dx=" + rawX + " dy=" + fAbs + " dt=" + jCurrentTimeMillis + "ms)");
                    BubbleManager.this.restoreFromDismissedHidden();
                }
                return true;
            }
        };
        WindowManager.LayoutParams layoutParamsCreateOverlayParams = createOverlayParams();
        this.edgeSwipeParams = layoutParamsCreateOverlayParams;
        layoutParamsCreateOverlayParams.width = dpToPx(16);
        this.edgeSwipeParams.height = -1;
        this.edgeSwipeParams.x = 0;
        this.edgeSwipeParams.y = 0;
        this.edgeSwipeParams.gravity = 8388659;
        this.edgeSwipeParams.flags = 16777736;
        try {
            this.wm.addView(this.edgeSwipeListener, this.edgeSwipeParams);
            Log.i(TAG, "Edge swipe listener installed at left edge (16dp strip)");
        } catch (Exception e) {
            Log.e(TAG, "setupEdgeSwipeListener failed", e);
        }
    }

    private void removeEdgeSwipeListener() {
        View view = this.edgeSwipeListener;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception unused) {
            }
            this.edgeSwipeListener = null;
            this.edgeSwipeParams = null;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void restoreFromDismissedHidden() {
        if (this.isDismissedHidden) {
            this.isDismissedHidden = false;
            removeEdgeSwipeListener();
            show();
            showHint("Bubble dikembalikan");
            Log.i(TAG, "Bubble restored from dismissed-hidden");
        }
    }

    private void showHint(final String str) {
        try {
            new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda10
                @Override // java.lang.Runnable
                public final void run() {
                    m216lambda$showHint$1$floatingonezirotiktokBubbleManager(str);
                }
            });
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: renamed from: lambda$showHint$1$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m216lambda$showHint$1$floatingonezirotiktokBubbleManager(String str) {
        try {
            Toast.makeText(this.service.getApplicationContext(), str, 1).show();
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void animateToEdge() {
        if (this.bubbleView == null) {
            return;
        }
        int i = this.service.getResources().getDisplayMetrics().widthPixels;
        int width = this.bubbleView.getWidth();
        if (width <= 0) {
            width = dpToPx(56);
        }
        int iDpToPxEdge = dpToPx(this.config.edgeMargin);
        int i2 = this.currentX;
        if ((width / 2) + i2 >= i / 2) {
            iDpToPxEdge = (i - width) - iDpToPxEdge;
        }
        final int iDpToPx = iDpToPxEdge;
        ValueAnimator valueAnimatorOfInt = ValueAnimator.ofInt(i2, iDpToPx);
        valueAnimatorOfInt.setDuration(300L);
        valueAnimatorOfInt.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda1
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                m212lambda$animateToEdge$2$floatingonezirotiktokBubbleManager(valueAnimator);
            }
        });
        valueAnimatorOfInt.addListener(new AnimatorListenerAdapter() { // from class: floating.one.ziro.tiktok.BubbleManager.4
            @Override // android.animation.AnimatorListenerAdapter, android.animation.Animator.AnimatorListener
            public void onAnimationEnd(Animator animator) {
                BubbleManager.this.currentX = iDpToPx;
            }
        });
        valueAnimatorOfInt.start();
    }

    /* JADX INFO: renamed from: lambda$animateToEdge$2$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m212lambda$animateToEdge$2$floatingonezirotiktokBubbleManager(ValueAnimator valueAnimator) {
        this.bubbleParams.x = ((Integer) valueAnimator.getAnimatedValue()).intValue();
        try {
            this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
        } catch (Exception unused) {
        }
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

    private void snapToEdge() {
        int i = this.service.getResources().getDisplayMetrics().widthPixels;
        int width = this.bubbleView.getWidth();
        int iDpToPx = dpToPx(this.config.edgeMargin);
        int i2 = this.currentX;
        if ((width / 2) + i2 >= i / 2) {
            iDpToPx = (i - width) - iDpToPx;
        }
        ValueAnimator valueAnimatorOfInt = ValueAnimator.ofInt(i2, iDpToPx);
        valueAnimatorOfInt.setDuration(250L);
        valueAnimatorOfInt.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda2
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                m222lambda$snapToEdge$3$floatingonezirotiktokBubbleManager(valueAnimator);
            }
        });
        valueAnimatorOfInt.start();
        this.currentX = iDpToPx;
    }

    /* JADX INFO: renamed from: lambda$snapToEdge$3$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m222lambda$snapToEdge$3$floatingonezirotiktokBubbleManager(ValueAnimator valueAnimator) {
        this.bubbleParams.x = ((Integer) valueAnimator.getAnimatedValue()).intValue();
        try {
            this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
        } catch (Exception unused) {
        }
    }

    private void scheduleAutoHide() {
        this.handler.removeCallbacks(this.autoHideRunnable);
        if (this.config.autoHide) {
            Log.i(TAG, "Scheduling auto-hide in " + this.config.autoHideDelay + "ms");
            this.handler.postDelayed(this.autoHideRunnable, (long) this.config.autoHideDelay);
            return;
        }
        Log.i(TAG, "Auto-hide disabled in config");
    }

    private void cancelAutoHide() {
        this.handler.removeCallbacks(this.autoHideRunnable);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void hideToEdge() {
        if (this.bubbleView == null) {
            return;
        }
        int i = this.service.getResources().getDisplayMetrics().widthPixels;
        int width = this.bubbleView.getWidth();
        if (width <= 0) {
            width = dpToPx(56);
        }
        int iDpToPx = dpToPx(this.config.edgeMargin);
        int iMax = Math.max(dpToPx(8), width / 7);
        int i2 = this.currentX;
        int i3 = (width / 2) + i2 < i / 2 ? ((-width) + iMax) - iDpToPx : (i - iMax) + iDpToPx;
        ValueAnimator valueAnimatorOfInt = ValueAnimator.ofInt(i2, i3);
        valueAnimatorOfInt.setDuration(300L);
        valueAnimatorOfInt.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda9
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                m214lambda$hideToEdge$4$floatingonezirotiktokBubbleManager(valueAnimator);
            }
        });
        valueAnimatorOfInt.start();
        this.currentX = i3;
        this.isHidden = true;
        Log.i(TAG, "Bubble hidden to edge at x=" + i3 + " margin=" + iDpToPx);
    }

    /* JADX INFO: renamed from: lambda$hideToEdge$4$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m214lambda$hideToEdge$4$floatingonezirotiktokBubbleManager(ValueAnimator valueAnimator) {
        this.bubbleParams.x = ((Integer) valueAnimator.getAnimatedValue()).intValue();
        try {
            this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void unhide() {
        if (this.bubbleView == null) {
            return;
        }
        int i = this.service.getResources().getDisplayMetrics().widthPixels;
        int iDpToPx = (int) (dpToPx(56) * this.config.scale);
        if (iDpToPx < dpToPx(16)) {
            iDpToPx = dpToPx(16);
        }
        try {
            ViewGroup.LayoutParams layoutParams = this.bubbleView.getLayoutParams();
            if (layoutParams != null) {
                layoutParams.width = iDpToPx;
                layoutParams.height = iDpToPx;
                this.bubbleView.setLayoutParams(layoutParams);
            }
            this.bubbleParams.width = iDpToPx;
            this.bubbleParams.height = iDpToPx;
        } catch (Exception unused) {
        }
        int iDpToPx2 = this.currentX;
        if (iDpToPx2 < 0) {
            iDpToPx2 = dpToPx(this.config.edgeMargin);
        } else {
            int i2 = i - iDpToPx;
            if (iDpToPx2 > i2) {
                iDpToPx2 = i2 - dpToPx(this.config.edgeMargin);
            }
        }
        ValueAnimator valueAnimatorOfInt = ValueAnimator.ofInt(this.currentX, iDpToPx2);
        valueAnimatorOfInt.setDuration(200L);
        valueAnimatorOfInt.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda0
            @Override // android.animation.ValueAnimator.AnimatorUpdateListener
            public final void onAnimationUpdate(ValueAnimator valueAnimator) {
                m223lambda$unhide$5$floatingonezirotiktokBubbleManager(valueAnimator);
            }
        });
        valueAnimatorOfInt.start();
        this.currentX = iDpToPx2;
        this.isHidden = false;
        forceAutoHide();
    }

    /* JADX INFO: renamed from: lambda$unhide$5$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m223lambda$unhide$5$floatingonezirotiktokBubbleManager(ValueAnimator valueAnimator) {
        this.bubbleParams.x = ((Integer) valueAnimator.getAnimatedValue()).intValue();
        try {
            this.wm.updateViewLayout(this.bubbleView, this.bubbleParams);
        } catch (Exception unused) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void showMenu() {
        int i;
        String string;
        String string2;
        if (this.menuView != null) {
            hideMenu();
            return;
        }
        LinearLayout linearLayout = new LinearLayout(this.service);
        linearLayout.setOrientation(1);
        int iDpToPx = dpToPx(12);
        linearLayout.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        int i2 = this.config.menuOpacity;
        if (i2 < 0) {
            i2 = 0;
        }
        if (i2 > 100) {
            i2 = 100;
        }
        float f = i2 / 100.0f;
        int i3 = (int) (221 * f);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor((i3 << 24) | 1780298);
        gradientDrawable.setCornerRadius(dpToPx(16));
        gradientDrawable.setStroke(dpToPx(1), (((int) (64.0f * f)) << 24) | 5227511);
        linearLayout.setBackground(gradientDrawable);
        Log.i(TAG, "Menu dock background: alpha=" + i3 + " (menuOpacity=" + i2 + "%)");
        SharedPreferences sharedPreferences = this.service.getSharedPreferences("lighttools_prefs", 0);
        boolean z = sharedPreferences.getBoolean("feat_google_search", true);
        boolean z2 = sharedPreferences.getBoolean("feat_google_ai", true);
        boolean z3 = sharedPreferences.getBoolean("feat_translate", true);
        boolean z4 = sharedPreferences.getBoolean("feat_gallery", true);
        boolean z5 = sharedPreferences.getBoolean("feat_camera", true);
        String scanModeFromFile = readScanModeFromFile(this.service, "google_search");
        String scanModeFromFile2 = readScanModeFromFile(this.service, "google_ai");
        String scanModeFromFile3 = readScanModeFromFile(this.service, "translate");
        if (scanModeFromFile == null) {
            if (!LightToolsAccessibilityService.sScanModes.containsKey("google_search")) {
                scanModeFromFile = sharedPreferences.getString("scan_mode_google_search", "text");
            } else {
                scanModeFromFile = LightToolsAccessibilityService.sScanModes.get("google_search");
            }
        }
        if (scanModeFromFile2 == null) {
            if (!LightToolsAccessibilityService.sScanModes.containsKey("google_ai")) {
                string2 = sharedPreferences.getString("scan_mode_google_ai", "text");
            } else {
                string2 = LightToolsAccessibilityService.sScanModes.get("google_ai");
            }
            scanModeFromFile2 = string2;
        }
        if (scanModeFromFile3 == null) {
            if (!LightToolsAccessibilityService.sScanModes.containsKey("translate")) {
                string = sharedPreferences.getString("scan_mode_translate", "text");
            } else {
                string = LightToolsAccessibilityService.sScanModes.get("translate");
            }
            scanModeFromFile3 = string;
        }
        if (scanModeFromFile == null) {
            scanModeFromFile = "text";
        }
        if (scanModeFromFile2 == null) {
            scanModeFromFile2 = "text";
        }
        final String scanModeSearchFinal = scanModeFromFile;
        final String scanModeAiFinal = scanModeFromFile2;
        final String str = scanModeFromFile3 != null ? scanModeFromFile3 : "text";
        Log.i(TAG, "Scan modes (file): search=" + scanModeFromFile + " ai=" + scanModeFromFile2 + " translate=" + str);
        int i4 = this.config.menuSize > 0 ? this.config.menuSize : 24;
        int iDpToPx2 = dpToPx(Math.max(10, Math.min(30, i4)));
        if (z) {
            int i5 = R.drawable.ic_menu_search;
            int i6 = i4;
            Runnable runnable = new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda4
                @Override // java.lang.Runnable
                public final void run() {
                    m218lambda$showMenu$6$floatingonezirotiktokBubbleManager(scanModeSearchFinal);
                }
            };
            i = i6;
            addMenuItem(linearLayout, i5, null, i, iDpToPx2, f, runnable);
        } else {
            i = i4;
        }
        if (z2) {
            addMenuItem(linearLayout, R.drawable.ic_menu_ai, null, i, iDpToPx2, f, new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda5
                @Override // java.lang.Runnable
                public final void run() {
                    m219lambda$showMenu$7$floatingonezirotiktokBubbleManager(scanModeAiFinal);
                }
            });
        }
        if (z3) {
            addMenuItem(linearLayout, R.drawable.ic_menu_translate, null, i, iDpToPx2, f, new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda6
                @Override // java.lang.Runnable
                public final void run() {
                    m220lambda$showMenu$8$floatingonezirotiktokBubbleManager(str);
                }
            });
        }
        if (z4) {
            addMenuItem(linearLayout, R.drawable.ic_menu_gallery, null, i, iDpToPx2, f, new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda7
                @Override // java.lang.Runnable
                public final void run() {
                    m221lambda$showMenu$9$floatingonezirotiktokBubbleManager();
                }
            });
        }
        if (z5) {
            addMenuItem(linearLayout, R.drawable.ic_menu_camera, null, i, iDpToPx2, f, new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda8
                @Override // java.lang.Runnable
                public final void run() {
                    m217lambda$showMenu$10$floatingonezirotiktokBubbleManager();
                }
            });
        }
        WindowManager.LayoutParams layoutParamsCreateOverlayParams = createOverlayParams();
        this.menuParams = layoutParamsCreateOverlayParams;
        layoutParamsCreateOverlayParams.width = -2;
        this.menuParams.height = -2;
        int i7 = this.service.getResources().getDisplayMetrics().widthPixels;
        int i8 = this.service.getResources().getDisplayMetrics().heightPixels;
        int i9 = this.currentX;
        if (i9 > i7 / 2) {
            this.menuParams.x = i9 - dpToPx(60);
        } else {
            this.menuParams.x = i9 + dpToPx(60);
        }
        this.menuParams.y = this.currentY;
        if (this.menuParams.y > i8 - dpToPx(300)) {
            this.menuParams.y = i8 - dpToPx(300);
        }
        if (this.menuParams.y < 0) {
            this.menuParams.y = 0;
        }
        this.menuView = linearLayout;
        setupMenuDrag(linearLayout);
        try {
            this.wm.addView(this.menuView, this.menuParams);
            this.menuView.measure(0, 0);
            int measuredWidth = this.menuView.getMeasuredWidth();
            int measuredHeight = this.menuView.getMeasuredHeight();
            if (this.menuParams.x < dpToPx(4)) {
                this.menuParams.x = dpToPx(4);
            }
            if (this.menuParams.x + measuredWidth > i7 - dpToPx(4)) {
                this.menuParams.x = (i7 - measuredWidth) - dpToPx(4);
            }
            if (this.menuParams.y + measuredHeight > i8 - dpToPx(56)) {
                this.menuParams.y = (i8 - measuredHeight) - dpToPx(56);
            }
            if (this.menuParams.y < 0) {
                this.menuParams.y = 0;
            }
            try {
                this.wm.updateViewLayout(this.menuView, this.menuParams);
            } catch (Exception unused) {
            }
        } catch (Exception e) {
            Log.e(TAG, "menu", e);
        }
    }

    /* JADX INFO: renamed from: lambda$showMenu$6$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m218lambda$showMenu$6$floatingonezirotiktokBubbleManager(String str) {
        hideMenu();
        String scanModeFromFile = readScanModeFromFile(this.service, "google_search");
        if (scanModeFromFile == null && LightToolsAccessibilityService.sScanModes.containsKey("google_search")) {
            scanModeFromFile = LightToolsAccessibilityService.sScanModes.get("google_search");
        }
        if (scanModeFromFile == null) {
            scanModeFromFile = str;
        }
        Log.i(TAG, "Tap Google Search: modeNow=" + scanModeFromFile + " (menu-time=" + str + ")");
        if ("image".equals(scanModeFromFile)) {
            this.service.showFrameForTargetImage("google_search");
        } else {
            this.service.showFrameForTarget("google_search");
        }
    }

    /* JADX INFO: renamed from: lambda$showMenu$7$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m219lambda$showMenu$7$floatingonezirotiktokBubbleManager(String str) {
        hideMenu();
        String scanModeFromFile = readScanModeFromFile(this.service, "google_ai");
        if (scanModeFromFile == null && LightToolsAccessibilityService.sScanModes.containsKey("google_ai")) {
            scanModeFromFile = LightToolsAccessibilityService.sScanModes.get("google_ai");
        }
        if (scanModeFromFile == null) {
            scanModeFromFile = str;
        }
        Log.i(TAG, "Tap Google AI: modeNow=" + scanModeFromFile + " (menu-time=" + str + ")");
        if ("image".equals(scanModeFromFile)) {
            this.service.showFrameForTargetImage("google_ai");
        } else {
            this.service.showFrameForTarget("google_ai");
        }
    }

    /* JADX INFO: renamed from: lambda$showMenu$8$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m220lambda$showMenu$8$floatingonezirotiktokBubbleManager(String str) {
        hideMenu();
        String scanModeFromFile = readScanModeFromFile(this.service, "translate");
        if (scanModeFromFile == null && LightToolsAccessibilityService.sScanModes.containsKey("translate")) {
            scanModeFromFile = LightToolsAccessibilityService.sScanModes.get("translate");
        }
        if (scanModeFromFile == null) {
            scanModeFromFile = str;
        }
        Log.i(TAG, "Tap Translate: modeNow=" + scanModeFromFile + " (menu-time=" + str + ")");
        if ("image".equals(scanModeFromFile)) {
            this.service.showFrameForTargetImage("translate");
        } else {
            this.service.showFrameForTarget("translate");
        }
    }

    /* JADX INFO: renamed from: lambda$showMenu$9$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m221lambda$showMenu$9$floatingonezirotiktokBubbleManager() {
        hideMenu();
        openAppFeature("gallery");
    }

    /* JADX INFO: renamed from: lambda$showMenu$10$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m217lambda$showMenu$10$floatingonezirotiktokBubbleManager() {
        hideMenu();
        openAppFeature("camera");
    }

    private void setupMenuDrag(View view) {
        view.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.BubbleManager.6
            private boolean isDragging;
            private int startPx;
            private int startPy;
            private float startRawX;
            private float startRawY;

            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view2, MotionEvent motionEvent) {
                int action = motionEvent.getAction();
                if (action == 0) {
                    this.startRawX = motionEvent.getRawX();
                    this.startRawY = motionEvent.getRawY();
                    this.startPx = BubbleManager.this.menuParams.x;
                    this.startPy = BubbleManager.this.menuParams.y;
                    this.isDragging = false;
                    return false;
                }
                if (action == 1) {
                    return this.isDragging;
                }
                if (action != 2) {
                    return false;
                }
                float rawX = motionEvent.getRawX() - this.startRawX;
                float rawY = motionEvent.getRawY() - this.startRawY;
                if (Math.abs(rawX) <= 15.0f && Math.abs(rawY) <= 15.0f) {
                    return false;
                }
                this.isDragging = true;
                BubbleManager.this.menuParams.x = this.startPx + ((int) rawX);
                BubbleManager.this.menuParams.y = this.startPy + ((int) rawY);
                int i = BubbleManager.this.service.getResources().getDisplayMetrics().widthPixels;
                int i2 = BubbleManager.this.service.getResources().getDisplayMetrics().heightPixels;
                BubbleManager.this.menuParams.x = Math.max(0, Math.min(i - BubbleManager.this.menuView.getWidth(), BubbleManager.this.menuParams.x));
                BubbleManager.this.menuParams.y = Math.max(0, Math.min((i2 - BubbleManager.this.menuView.getHeight()) - BubbleManager.this.dpToPx(56), BubbleManager.this.menuParams.y));
                try {
                    BubbleManager.this.wm.updateViewLayout(BubbleManager.this.menuView, BubbleManager.this.menuParams);
                } catch (Exception unused) {
                }
                return true;
            }
        });
    }

    private void addMenuItem(LinearLayout linearLayout, int i, String str, int i2, int i3, float f, Runnable runnable) {
        LinearLayout linearLayout2 = new LinearLayout(this.service);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        int iDpToPx = dpToPx(12);
        linearLayout2.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        int i4 = (((int) (32.0f * f)) << 24) | ViewCompat.MEASURED_SIZE_MASK;
        int i5 = (((int) (64.0f * f)) << 24) | 5227511;
        int i6 = (((int) (f * 255.0f)) << 24) | 14938877;
        ImageView imageView = new ImageView(this.service);
        imageView.setImageResource(i);
        imageView.setColorFilter(-1838339);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(i3, i3);
        layoutParams.setMarginEnd(str != null ? dpToPx(10) : 0);
        imageView.setLayoutParams(layoutParams);
        linearLayout2.addView(imageView);
        if (str != null) {
            TextView textView = new TextView(this.service);
            textView.setText(str);
            textView.setTextColor(i6);
            textView.setTextSize(i2);
            linearLayout2.addView(textView, new LinearLayout.LayoutParams(-2, -2));
        }
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i4);
        gradientDrawable.setCornerRadius(dpToPx(8));
        linearLayout2.setBackground(gradientDrawable);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, -2);
        layoutParams2.setMargins(0, 0, 0, dpToPx(4));
        linearLayout2.setLayoutParams(layoutParams2);
        linearLayout2.setOnTouchListener(new MenuTouchListener(linearLayout2, runnable, i4, i5));
        linearLayout.addView(linearLayout2);
    }

    private static class MenuTouchListener implements View.OnTouchListener {
        private final int normalColor;
        private final int pressedColor;
        private final Runnable r;
        private final View v;

        MenuTouchListener(View view, Runnable runnable, int i, int i2) {
            this.v = view;
            this.r = runnable;
            this.normalColor = i;
            this.pressedColor = i2;
        }

        @Override // android.view.View.OnTouchListener
        public boolean onTouch(View view, MotionEvent motionEvent) {
            int action = motionEvent.getAction();
            if (action == 0) {
                this.v.setBackgroundColor(this.pressedColor);
                return true;
            }
            if (action == 1) {
                this.v.setBackgroundColor(this.normalColor);
                this.r.run();
                return true;
            }
            if (action != 3) {
                return false;
            }
            this.v.setBackgroundColor(this.normalColor);
            return true;
        }
    }

    private void hideMenu() {
        View view = this.menuView;
        if (view != null) {
            try {
                this.wm.removeView(view);
            } catch (Exception unused) {
            }
            this.menuView = null;
        }
    }

    private void openAppFeature(final String str) {
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.BubbleManager$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() {
                m215lambda$openAppFeature$11$floatingonezirotiktokBubbleManager(str);
            }
        });
    }

    /* JADX INFO: renamed from: lambda$openAppFeature$11$floating-one-ziro-tiktok-BubbleManager, reason: not valid java name */
    /* synthetic */ void m215lambda$openAppFeature$11$floatingonezirotiktokBubbleManager(String str) {
        FeatureOverlayManager.show(this.service, str, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public int dpToPx(int i) {
        return (int) (i * this.service.getResources().getDisplayMetrics().density);
    }

    private static String readScanModeFromFile(Context context, String str) {
        try {
            File file = new File(context.getFilesDir(), "scan_modes.json");
            if (!file.exists()) {
                return null;
            }
            FileInputStream fileInputStream = new FileInputStream(file);
            int length = (int) file.length();
            byte[] bArr = new byte[length];
            int i = 0;
            while (i < length) {
                int i2 = fileInputStream.read(bArr, i, length - i);
                if (i2 < 0) {
                    break;
                }
                i += i2;
            }
            fileInputStream.close();
            JSONObject jSONObject = new JSONObject(new String(bArr, "UTF-8"));
            String str2 = "scan_mode_" + str;
            if (jSONObject.has(str2)) {
                return jSONObject.getString(str2);
            }
        } catch (Throwable th) {
            Log.w(TAG, "readScanModeFromFile failed for " + str, th);
        }
        return null;
    }

    private static class BubbleShapeView extends View {
        private LightToolsAccessibilityService.BubbleConfig config;

        public BubbleShapeView(Context context, LightToolsAccessibilityService.BubbleConfig bubbleConfig) {
            super(context);
            this.config = bubbleConfig;
        }

        public void updateConfig(LightToolsAccessibilityService.BubbleConfig bubbleConfig) {
            this.config = bubbleConfig;
        }

        @Override // android.view.View
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int width = getWidth();
            int height = getHeight();
            int i = (int) (this.config.alpha * 255.0f);
            boolean z = this.config.customColor != 0;
            Paint paint = new Paint(1);
            paint.setStyle(Paint.Style.FILL);
            Paint paint2 = new Paint(1);
            paint2.setStyle(Paint.Style.FILL);
            Paint paint3 = new Paint(1);
            paint3.setStyle(Paint.Style.STROKE);
            if (z) {
                paint.setColor(this.config.customColor);
                paint.setAlpha(i);
            } else {
                paint.setShader(new LinearGradient(0.0f, 0.0f, width, height, new int[]{-11549705, -16615491}, (float[]) null, Shader.TileMode.CLAMP));
                paint.setAlpha(i);
                paint2.setColor(-1);
                paint2.setAlpha((int) (this.config.alpha * 80.0f));
                paint3.setStrokeWidth(2.0f);
                paint3.setColor(-1);
                paint3.setAlpha((int) (this.config.alpha * 200.0f));
            }
            int iDp2 = dp2(16);
            int i2 = this.config.shape;
            if (i2 == 0) {
                float f = width;
                float f2 = f / 2.0f;
                float f3 = height;
                float f4 = f3 / 2.0f;
                canvas.drawCircle(f2, f4, (Math.min(width, height) / 2.0f) - 2.0f, paint);
                if (z) {
                    return;
                }
                canvas.drawCircle(f2, f3 / 3.0f, f / 4.0f, paint2);
                canvas.drawCircle(f2, f4, (Math.min(width, height) / 2.0f) - 2.0f, paint3);
                return;
            }
            if (i2 == 1) {
                float f5 = width - 2;
                float f6 = height - 2;
                canvas.drawRect(2.0f, 2.0f, f5, f6, paint);
                if (z) {
                    return;
                }
                canvas.drawRect(4.0f, 4.0f, width - 4, height / 3.0f, paint2);
                canvas.drawRect(2.0f, 2.0f, f5, f6, paint3);
                return;
            }
            if (i2 == 2) {
                RectF rectF = new RectF(2.0f, 2.0f, width - 2, height - 2);
                float f7 = iDp2;
                canvas.drawRoundRect(rectF, f7, f7, paint);
                if (z) {
                    return;
                }
                float f8 = iDp2 - 2;
                canvas.drawRoundRect(new RectF(4.0f, 4.0f, width - 4, height / 3.0f), f8, f8, paint2);
                canvas.drawRoundRect(rectF, f7, f7, paint3);
                return;
            }
            if (i2 != 3) {
                return;
            }
            Path path = new Path();
            float f9 = width;
            float f10 = f9 * 0.2f;
            float f11 = height;
            path.moveTo(f10, 0.2f * f11);
            path.lineTo(f9 * 0.8f, 0.5f * f11);
            path.lineTo(f10, f11 * 0.8f);
            path.close();
            canvas.drawPath(path, paint);
            if (z) {
                return;
            }
            canvas.drawPath(path, paint3);
        }

        private int darker(int i, float f) {
            return Color.argb(Color.alpha(i), (int) (Color.red(i) * f), (int) (Color.green(i) * f), (int) (Color.blue(i) * f));
        }

        private int dp2(int i) {
            return (int) (i * getResources().getDisplayMetrics().density);
        }
    }
}
