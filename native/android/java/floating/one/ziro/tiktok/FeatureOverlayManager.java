package floating.one.ziro.tiktok;

import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.ImageDecoder$OnHeaderDecodedListener;
import android.graphics.Matrix;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.net.MailTo;
import androidx.core.view.ViewCompat;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import kotlin.text.Typography;
import kotlinx.coroutines.DebugKt;

/* JADX INFO: loaded from: classes.dex */
public class FeatureOverlayManager {
    private static final String TAG = "FeatureOverlay";
    private static View currentOverlay = null;
    private static WindowManager.LayoutParams currentParams = null;
    private static ExecutorService imageExecutor = null;
    private static Uri sCapturedPhotoUri = null;
    private static boolean sFlashEnabled = false;
    private static int sLastGalleryIndex = 0;
    private static byte[] sLastPhotoBytes = null;
    private static Camera sLegacyCamera = null;
    private static String sPendingImageBase64 = null;
    private static String sPendingImagePrompt = null;
    private static String sPhotoBase64 = null;
    private static int sSensorOrientation = 90;

    private static int getPanelW(Context context) {
        LightToolsAccessibilityService.BubbleConfig config = getConfig(context);
        return (int) (((double) context.getResources().getDisplayMetrics().widthPixels) * 0.9d * ((double) ((config != null ? config.panelSize : 100) / 100.0f)));
    }

    private static int getPanelH(Context context) {
        LightToolsAccessibilityService.BubbleConfig config = getConfig(context);
        return (int) (((double) context.getResources().getDisplayMetrics().heightPixels) * 0.75d * ((double) ((config != null ? config.panelSize : 100) / 100.0f)));
    }

    private static LightToolsAccessibilityService.BubbleConfig getConfig(Context context) {
        try {
            SharedPreferences sharedPreferences = context.getSharedPreferences("lighttools_prefs", 0);
            LightToolsAccessibilityService.BubbleConfig bubbleConfig = new LightToolsAccessibilityService.BubbleConfig();
            bubbleConfig.panelSize = sharedPreferences.getInt("panelSize", 100);
            bubbleConfig.panelOpacity = sharedPreferences.getInt("panelOpacity", 100);
            return bubbleConfig;
        } catch (Exception unused) {
            return null;
        }
    }

    private static float getPanelAlpha(Context context) {
        LightToolsAccessibilityService.BubbleConfig config = getConfig(context);
        int i = config != null ? config.panelOpacity : 100;
        if (i < 20) {
            i = 20;
        }
        return (i <= 100 ? i : 100) / 100.0f;
    }

    public static void show(LightToolsAccessibilityService lightToolsAccessibilityService, String str, String str2) {
        String str3;
        View viewCreateCameraLensOverlay;
        StringBuilder sb = new StringBuilder("Showing overlay: ");
        sb.append(str);
        sb.append(", text=");
        if (str2 == null) {
            str3 = "null";
        } else {
            str3 = str2.length() + " chars";
        }
        sb.append(str3);
        Log.i(TAG, sb.toString());
        hide(lightToolsAccessibilityService);
        str.hashCode();
        switch (str) {
            case "camera":
                viewCreateCameraLensOverlay = createCameraLensOverlay(lightToolsAccessibilityService);
                break;
            case "gallery":
                viewCreateCameraLensOverlay = createGalleryOverlay(lightToolsAccessibilityService);
                break;
            case "google_search":
            case "translate":
            case "google_ai":
                viewCreateCameraLensOverlay = createScanResultOverlay(lightToolsAccessibilityService, str, str2);
                break;
            default:
                Log.w(TAG, "Unknown feature: " + str);
                return;
        }
        currentParams = createOverlayParams(str);
        currentOverlay = viewCreateCameraLensOverlay;
        try {
            ((WindowManager) lightToolsAccessibilityService.getSystemService("window")).addView(viewCreateCameraLensOverlay, currentParams);
            Log.i(TAG, "Overlay shown: " + str);
        } catch (Exception e) {
            Log.e(TAG, "Failed to show overlay", e);
        }
    }

    public static void hide(LightToolsAccessibilityService lightToolsAccessibilityService) {
        closeCamera();
        KeyboardOverlayManager.hide(lightToolsAccessibilityService);
        if (currentOverlay != null) {
            try {
                ((WindowManager) lightToolsAccessibilityService.getSystemService("window")).removeView(currentOverlay);
            } catch (Exception unused) {
            }
            currentOverlay = null;
            currentParams = null;
        }
    }

    public static void showWithImage(LightToolsAccessibilityService lightToolsAccessibilityService, String str, String str2) {
        sPendingImageBase64 = str2;
        if ("translate".equals(str)) {
            sPendingImagePrompt = "Translate ke bahasa Indonesia";
        } else {
            sPendingImagePrompt = null;
        }
        show(lightToolsAccessibilityService, str, null);
    }

    private static WindowManager.LayoutParams createOverlayParams(String str) {
        WindowManager.LayoutParams layoutParams = new WindowManager.LayoutParams();
        layoutParams.type = 2032;
        layoutParams.format = -3;
        layoutParams.flags = 16777224;
        layoutParams.width = -1;
        layoutParams.height = -1;
        layoutParams.gravity = 17;
        return layoutParams;
    }

    private static View createGalleryOverlay(final LightToolsAccessibilityService lightToolsAccessibilityService) {
        FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
        frameLayout.setBackgroundColor(0);
        final LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        int iDpToPx = dpToPx(lightToolsAccessibilityService, 8);
        linearLayout.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dpToPx(lightToolsAccessibilityService, 12));
        linearLayout.setBackground(gradientDrawable);
        float panelAlpha = getPanelAlpha(lightToolsAccessibilityService);
        linearLayout.setAlpha(panelAlpha);
        Log.i(TAG, "Gallery panel alpha set to " + panelAlpha);
        int panelW = getPanelW(lightToolsAccessibilityService);
        int panelH = getPanelH(lightToolsAccessibilityService);
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(panelW, panelH);
        layoutParams.gravity = 17;
        TextView textView = new TextView(lightToolsAccessibilityService);
        textView.setVisibility(8);
        FrameLayout frameLayout2 = new FrameLayout(lightToolsAccessibilityService);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        layoutParams2.topMargin = 0;
        linearLayout.addView(frameLayout2, layoutParams2);
        frameLayout.addView(linearLayout, layoutParams);
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda5
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                return FeatureOverlayManager.lambda$createGalleryOverlay$0(linearLayout, lightToolsAccessibilityService, view, motionEvent);
            }
        });
        boolean z = lightToolsAccessibilityService.checkSelfPermission("android.permission.READ_MEDIA_IMAGES") == 0;
        if (!z && Build.VERSION.SDK_INT < 33) {
            z = lightToolsAccessibilityService.checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") == 0;
        }
        if (!z) {
            TextView textView2 = new TextView(lightToolsAccessibilityService);
            textView2.setText("Memerlukan izin akses gambar.\n\nMembuka pengaturan izin...");
            textView2.setTextColor(-1838339);
            textView2.setTextSize(13.0f);
            textView2.setGravity(17);
            textView2.setPadding(0, dpToPx(lightToolsAccessibilityService, 40), 0, dpToPx(lightToolsAccessibilityService, 40));
            frameLayout2.addView(textView2);
            try {
                Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
                intent.setData(Uri.fromParts("package", lightToolsAccessibilityService.getPackageName(), null));
                intent.addFlags(268435456);
                lightToolsAccessibilityService.startActivity(intent);
                return frameLayout;
            } catch (Exception e) {
                Log.e(TAG, "Failed to open permission settings", e);
                return frameLayout;
            }
        }
        ArrayList arrayList = new ArrayList();
        try {
            Cursor cursorQuery = lightToolsAccessibilityService.getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, new String[]{"_id"}, null, null, "date_added DESC");
            if (cursorQuery != null) {
                int columnIndexOrThrow = cursorQuery.getColumnIndexOrThrow("_id");
                while (cursorQuery.moveToNext() && arrayList.size() < 9999) {
                    arrayList.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cursorQuery.getLong(columnIndexOrThrow)));
                }
                cursorQuery.close();
            }
        } catch (Exception e2) {
            Log.e(TAG, "Failed to load image URIs", e2);
        }
        Log.i(TAG, "Gallery: loaded " + arrayList.size() + " URIs (ALL photos, no limit)");
        LinearLayout linearLayout2 = new LinearLayout(lightToolsAccessibilityService);
        linearLayout2.setOrientation(1);
        linearLayout2.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        if (arrayList.isEmpty()) {
            TextView textView3 = new TextView(lightToolsAccessibilityService);
            textView3.setText("Tidak ada foto di galeri.");
            textView3.setTextColor(-1838339);
            textView3.setTextSize(13.0f);
            textView3.setGravity(17);
            textView3.setPadding(0, dpToPx(lightToolsAccessibilityService, 40), 0, dpToPx(lightToolsAccessibilityService, 40));
            linearLayout2.addView(textView3);
            frameLayout2.addView(linearLayout2);
            return frameLayout;
        }
        int i = sLastGalleryIndex;
        if (i <= 0) {
            try {
                i = lightToolsAccessibilityService.getSharedPreferences("lighttools_prefs", 0).getInt("gallery_last_index", 0);
            } catch (Throwable unused) {
            }
        }
        if (i < 0) {
            i = 0;
        }
        if (i >= arrayList.size()) {
            i = 0;
        }
        sLastGalleryIndex = i;
        Log.i(TAG, "Gallery: starting at index " + i + " (persisted)");
        showViewerMode(lightToolsAccessibilityService, frameLayout2, linearLayout2, arrayList, i, textView, panelW, panelH);
        return frameLayout;
    }

    /* JADX WARN: Code restructure failed: missing block: B:11:0x0036, code lost:
    
        if (r8 <= (r7 + r5.getHeight())) goto L14;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    static /* synthetic */ boolean lambda$createGalleryOverlay$0(android.widget.LinearLayout r5, floating.one.ziro.tiktok.LightToolsAccessibilityService r6, android.view.View r7, android.view.MotionEvent r8) {
        /*
            int r7 = r8.getAction()
            r0 = 0
            if (r7 != 0) goto L3c
            r7 = 2
            int[] r7 = new int[r7]
            r5.getLocationOnScreen(r7)
            float r1 = r8.getX()
            float r8 = r8.getY()
            r2 = r7[r0]
            float r3 = (float) r2
            r4 = 1
            int r3 = (r1 > r3 ? 1 : (r1 == r3 ? 0 : -1))
            if (r3 < 0) goto L38
            int r3 = r5.getWidth()
            int r2 = r2 + r3
            float r2 = (float) r2
            int r1 = (r1 > r2 ? 1 : (r1 == r2 ? 0 : -1))
            if (r1 > 0) goto L38
            r7 = r7[r4]
            float r1 = (float) r7
            int r1 = (r8 > r1 ? 1 : (r8 == r1 ? 0 : -1))
            if (r1 < 0) goto L38
            int r5 = r5.getHeight()
            int r7 = r7 + r5
            float r5 = (float) r7
            int r5 = (r8 > r5 ? 1 : (r8 == r5 ? 0 : -1))
            if (r5 <= 0) goto L3c
        L38:
            hide(r6)
            return r4
        L3c:
            return r0
        */
        throw new UnsupportedOperationException("Method not decompiled: floating.one.ziro.tiktok.FeatureOverlayManager.lambda$createGalleryOverlay$0(android.widget.LinearLayout, floating.one.ziro.tiktok.LightToolsAccessibilityService, android.view.View, android.view.MotionEvent):boolean");
    }

    private static synchronized void submitImage(Runnable runnable) {
        ExecutorService executorService = imageExecutor;
        if (executorService == null || executorService.isShutdown()) {
            imageExecutor = Executors.newSingleThreadExecutor();
        }
        imageExecutor.submit(runnable);
    }

    private static void showViewerMode(final LightToolsAccessibilityService lightToolsAccessibilityService, FrameLayout frameLayout, View view, final List<Uri> list, int i, final TextView textView, final int i2, int i3) {
        frameLayout.removeAllViews();
        LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        linearLayout.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        FrameLayout frameLayout2 = new FrameLayout(lightToolsAccessibilityService);
        frameLayout2.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1.0f));
        final ImageView imageView = new ImageView(lightToolsAccessibilityService);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        imageView.setBackgroundColor(ViewCompat.MEASURED_STATE_MASK);
        imageView.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        frameLayout2.addView(imageView);
        final View view2 = new View(lightToolsAccessibilityService);
        view2.setBackgroundColor(-14996918);
        view2.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        view2.setVisibility(8);
        frameLayout2.addView(view2);
        linearLayout.addView(frameLayout2);
        frameLayout.addView(linearLayout);
        final int[] iArr = {i};
        final int[] iArr2 = {0};
        final Runnable[] runnableArr = {new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda3
            @Override // java.lang.Runnable
            public final void run() {
                FeatureOverlayManager.lambda$showViewerMode$1(iArr, list, textView, iArr2, lightToolsAccessibilityService, imageView, view2, i2);
            }
        }};
        runnableArr[0].run();
        final float[] fArr = {1.0f};
        final float[] fArr2 = {0.0f};
        final float[] fArr3 = {0.0f};
        final float[] fArr4 = {0.0f};
        final float[] fArr5 = {0.0f};
        final boolean[] zArr = {false};
        final int iDpToPx = dpToPx(lightToolsAccessibilityService, 60);
        final int iDpToPx2 = dpToPx(lightToolsAccessibilityService, 10);
        final ScaleGestureDetector scaleGestureDetector = new ScaleGestureDetector(lightToolsAccessibilityService, new ScaleGestureDetector.SimpleOnScaleGestureListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.1
            @Override // android.view.ScaleGestureDetector.SimpleOnScaleGestureListener, android.view.ScaleGestureDetector.OnScaleGestureListener
            public boolean onScale(ScaleGestureDetector scaleGestureDetector2) {
                float scaleFactor = scaleGestureDetector2.getScaleFactor();
                float[] fArr6 = fArr;
                float f = fArr6[0] * scaleFactor;
                fArr6[0] = f;
                fArr6[0] = Math.max(1.0f, Math.min(f, 5.0f));
                float[] fArr7 = fArr;
                if (fArr7[0] <= 1.0f) {
                    fArr2[0] = 0.0f;
                    fArr3[0] = 0.0f;
                }
                imageView.setScaleX(fArr7[0]);
                imageView.setScaleY(fArr[0]);
                imageView.setTranslationX(fArr2[0]);
                imageView.setTranslationY(fArr3[0]);
                return true;
            }
        });
        imageView.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.2
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view3, MotionEvent motionEvent) {
                scaleGestureDetector.onTouchEvent(motionEvent);
                int action = motionEvent.getAction();
                if (action == 0) {
                    fArr4[0] = motionEvent.getX();
                    fArr5[0] = motionEvent.getY();
                    zArr[0] = false;
                    return true;
                }
                if (action != 1) {
                    if (action != 2) {
                        return false;
                    }
                    float x = motionEvent.getX() - fArr4[0];
                    float y = motionEvent.getY() - fArr5[0];
                    if (Math.abs(x) > iDpToPx2 || Math.abs(y) > iDpToPx2) {
                        zArr[0] = true;
                    }
                    if (fArr[0] > 1.0f && motionEvent.getPointerCount() == 1) {
                        float x2 = motionEvent.getX() - fArr4[0];
                        float y2 = motionEvent.getY() - fArr5[0];
                        float[] fArr6 = fArr2;
                        fArr6[0] = fArr6[0] + x2;
                        float[] fArr7 = fArr3;
                        fArr7[0] = fArr7[0] + y2;
                        imageView.setTranslationX(fArr6[0]);
                        imageView.setTranslationY(fArr3[0]);
                        fArr4[0] = motionEvent.getX();
                        fArr5[0] = motionEvent.getY();
                    }
                    return true;
                }
                if (fArr[0] > 1.0f) {
                    return true;
                }
                float x3 = motionEvent.getX() - fArr4[0];
                float y3 = motionEvent.getY() - fArr5[0];
                if (Math.abs(x3) > iDpToPx && Math.abs(x3) > Math.abs(y3)) {
                    if (x3 < 0.0f) {
                        if (iArr[0] < list.size() - 1) {
                            int[] iArr3 = iArr;
                            iArr3[0] = iArr3[0] + 1;
                            FeatureOverlayManager.resetZoomState(imageView, fArr, fArr2, fArr3);
                            runnableArr[0].run();
                        }
                    } else {
                        int[] iArr4 = iArr;
                        int i4 = iArr4[0];
                        if (i4 > 0) {
                            iArr4[0] = i4 - 1;
                            FeatureOverlayManager.resetZoomState(imageView, fArr, fArr2, fArr3);
                            runnableArr[0].run();
                        }
                    }
                    return true;
                }
                if (zArr[0]) {
                    return false;
                }
                float width = imageView.getWidth();
                float x4 = motionEvent.getX();
                if (x4 < width / 3.0f) {
                    int[] iArr5 = iArr;
                    int i5 = iArr5[0];
                    if (i5 > 0) {
                        iArr5[0] = i5 - 1;
                        FeatureOverlayManager.resetZoomState(imageView, fArr, fArr2, fArr3);
                        runnableArr[0].run();
                    }
                } else if (x4 > (width * 2.0f) / 3.0f && iArr[0] < list.size() - 1) {
                    int[] iArr6 = iArr;
                    iArr6[0] = iArr6[0] + 1;
                    FeatureOverlayManager.resetZoomState(imageView, fArr, fArr2, fArr3);
                    runnableArr[0].run();
                }
                return true;
            }
        });
    }

    static /* synthetic */ void lambda$showViewerMode$1(int[] iArr, List list, TextView textView, int[] iArr2, LightToolsAccessibilityService lightToolsAccessibilityService, ImageView imageView, View view, int i) {
        int i2 = iArr[0];
        if (i2 < 0 || i2 >= list.size()) {
            return;
        }
        textView.setText((i2 + 1) + " / " + list.size());
        int i3 = iArr2[0] + 1;
        iArr2[0] = i3;
        sLastGalleryIndex = i2;
        try {
            lightToolsAccessibilityService.getSharedPreferences("lighttools_prefs", 0).edit().putInt("gallery_last_index", i2).apply();
        } catch (Throwable unused) {
        }
        imageView.setImageBitmap(null);
        imageView.setBackgroundColor(-14996918);
        view.setVisibility(0);
        loadImageAsync(lightToolsAccessibilityService, (Uri) list.get(i2), i, imageView, view, iArr2, i3);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void resetZoomState(ImageView imageView, float[] fArr, float[] fArr2, float[] fArr3) {
        fArr[0] = 1.0f;
        fArr2[0] = 0.0f;
        fArr3[0] = 0.0f;
        imageView.setScaleX(1.0f);
        imageView.setScaleY(1.0f);
        imageView.setTranslationX(0.0f);
        imageView.setTranslationY(0.0f);
    }

    private static void loadImageAsync(final Context context, final Uri uri, final int i, final ImageView imageView, final View view, final int[] iArr, final int i2) {
        submitImage(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda8
            @Override // java.lang.Runnable
            public final void run() {
                FeatureOverlayManager.lambda$loadImageAsync$3(i2, iArr, context, uri, i, imageView, view);
            }
        });
    }

    static /* synthetic */ void lambda$loadImageAsync$3(final int i, final int[] iArr, Context context, Uri uri, final int i2, final ImageView imageView, final View view) {
        final String str;
        final Bitmap bitmap;
        Bitmap bitmapDecodeStream;
        String str2;
        if (i != iArr[0]) {
            Log.d(TAG, "loadImageAsync cancelled (pre-decode) token=" + i);
            return;
        }
        Bitmap bitmap2 = null;
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                bitmapDecodeStream = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(), uri), new ImageDecoder$OnHeaderDecodedListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.3
                    public void onHeaderDecoded(ImageDecoder imageDecoder, ImageDecoder.ImageInfo imageInfo, ImageDecoder.Source source) {
                        int width = imageInfo.getSize().getWidth();
                        int height = imageInfo.getSize().getHeight();
                        int i3 = i2;
                        imageDecoder.setTargetSize(i3, (int) ((i3 * height) / width));
                        imageDecoder.setMemorySizePolicy(0);
                    }
                });
                try {
                    StringBuilder sb = new StringBuilder("ImageDecoder OK: ");
                    sb.append(uri);
                    sb.append(" -> ");
                    if (bitmapDecodeStream != null) {
                        str2 = bitmapDecodeStream.getWidth() + "x" + bitmapDecodeStream.getHeight();
                    } else {
                        str2 = "null";
                    }
                    sb.append(str2);
                    Log.d(TAG, sb.toString());
                } catch (Throwable th) {
                    th = th;
                    bitmap2 = bitmapDecodeStream;
                    Log.e(TAG, "loadImageAsync FAILED: " + uri, th);
                    str = th.getClass().getSimpleName() + ": " + th.getMessage();
                    bitmap = bitmap2;
                }
            } else {
                BitmapFactory.Options options = new BitmapFactory.Options();
                options.inSampleSize = 8;
                options.inPreferredConfig = Bitmap.Config.RGB_565;
                bitmapDecodeStream = BitmapFactory.decodeStream(context.getContentResolver().openInputStream(uri), null, options);
            }
            bitmap = bitmapDecodeStream;
            str = null;
        } catch (Throwable th2) {
            th = th2;
        }
        if (i != iArr[0]) {
            Log.d(TAG, "loadImageAsync cancelled (post-decode) token=" + i);
            if (bitmap != null) {
                try {
                    bitmap.recycle();
                    return;
                } catch (Throwable unused) {
                    return;
                }
            }
            return;
        }
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda4
            @Override // java.lang.Runnable
            public final void run() {
                FeatureOverlayManager.lambda$loadImageAsync$2(i, iArr, bitmap, imageView, view, str);
            }
        });
    }

    static /* synthetic */ void lambda$loadImageAsync$2(int i, int[] iArr, Bitmap bitmap, ImageView imageView, View view, String str) {
        try {
            try {
                if (i != iArr[0]) {
                    Log.d(TAG, "loadImageAsync skipped (user moved) token=" + i);
                    if (bitmap != null) {
                        bitmap.recycle();
                        return;
                    }
                    return;
                }
                if (bitmap != null) {
                    imageView.setImageBitmap(bitmap);
                    imageView.setBackgroundColor(ViewCompat.MEASURED_STATE_MASK);
                    view.setVisibility(8);
                    Log.d(TAG, "loadImageAsync applied to UI");
                    return;
                }
                view.setVisibility(8);
                Log.w(TAG, "loadImageAsync no bitmap, err=" + str);
            } catch (Throwable th) {
                Log.e(TAG, "loadImageAsync UI update FAILED", th);
                view.setVisibility(8);
            }
        } catch (Throwable unused) {
        }
    }

    private static View createCameraLensOverlay(final LightToolsAccessibilityService lightToolsAccessibilityService) {
        FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
        frameLayout.setBackgroundColor(0);
        final LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        int iDpToPx = dpToPx(lightToolsAccessibilityService, 8);
        linearLayout.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dpToPx(lightToolsAccessibilityService, 12));
        linearLayout.setBackground(gradientDrawable);
        float panelAlpha = getPanelAlpha(lightToolsAccessibilityService);
        linearLayout.setAlpha(panelAlpha);
        Log.i(TAG, "Camera panel alpha set to " + panelAlpha + " (panelOpacity=" + ((int) (panelAlpha * 100.0f)) + "%)");
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(getPanelW(lightToolsAccessibilityService), getPanelH(lightToolsAccessibilityService));
        layoutParams.gravity = 17;
        int iDpToPx2 = dpToPx(lightToolsAccessibilityService, 24);
        layoutParams.setMargins(iDpToPx2, iDpToPx2, iDpToPx2, iDpToPx2);
        if (Build.VERSION.SDK_INT >= 23 && lightToolsAccessibilityService.checkPermission("android.permission.CAMERA", Process.myPid(), Process.myUid()) != 0) {
            LinearLayout linearLayout2 = new LinearLayout(lightToolsAccessibilityService);
            linearLayout2.setOrientation(1);
            linearLayout2.setGravity(17);
            TextView textView = new TextView(lightToolsAccessibilityService);
            textView.setText("Camera belum diizinkan.\n\nBuka Pengaturan → izinkan Camera, lalu tekan tombol di bawah.");
            textView.setTextColor(-1838339);
            textView.setTextSize(13.0f);
            textView.setGravity(17);
            textView.setLineSpacing(dpToPx(lightToolsAccessibilityService, 2), 1.0f);
            linearLayout2.addView(textView);
            TextView textView2 = new TextView(lightToolsAccessibilityService);
            textView2.setText("Buka Pengaturan Aplikasi");
            textView2.setTextColor(-1);
            textView2.setTextSize(14.0f);
            textView2.setGravity(17);
            textView2.setPadding(dpToPx(lightToolsAccessibilityService, 16), dpToPx(lightToolsAccessibilityService, 12), dpToPx(lightToolsAccessibilityService, 16), dpToPx(lightToolsAccessibilityService, 12));
            GradientDrawable gradientDrawable2 = new GradientDrawable();
            gradientDrawable2.setColor(-14494738);
            gradientDrawable2.setCornerRadius(dpToPx(lightToolsAccessibilityService, 8));
            textView2.setBackground(gradientDrawable2);
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams2.topMargin = dpToPx(lightToolsAccessibilityService, 16);
            linearLayout2.addView(textView2, layoutParams2);
            TextView textView3 = new TextView(lightToolsAccessibilityService);
            textView3.setText("Sudah izinkan — Coba lagi");
            textView3.setTextColor(-1838339);
            textView3.setTextSize(13.0f);
            textView3.setGravity(17);
            textView3.setPadding(dpToPx(lightToolsAccessibilityService, 12), dpToPx(lightToolsAccessibilityService, 10), dpToPx(lightToolsAccessibilityService, 12), dpToPx(lightToolsAccessibilityService, 10));
            GradientDrawable gradientDrawable3 = new GradientDrawable();
            gradientDrawable3.setColor(872415231);
            gradientDrawable3.setCornerRadius(dpToPx(lightToolsAccessibilityService, 8));
            textView3.setBackground(gradientDrawable3);
            LinearLayout.LayoutParams layoutParams3 = new LinearLayout.LayoutParams(-2, -2);
            layoutParams3.topMargin = dpToPx(lightToolsAccessibilityService, 8);
            linearLayout2.addView(textView3, layoutParams3);
            LinearLayout.LayoutParams layoutParams4 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
            layoutParams4.topMargin = dpToPx(lightToolsAccessibilityService, 8);
            linearLayout.addView(linearLayout2, layoutParams4);
            textView2.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda10
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    FeatureOverlayManager.lambda$createCameraLensOverlay$4(lightToolsAccessibilityService, view);
                }
            });
            textView3.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda11
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    FeatureOverlayManager.lambda$createCameraLensOverlay$6(lightToolsAccessibilityService, view);
                }
            });
        } else {
            SurfaceView surfaceView = new SurfaceView(lightToolsAccessibilityService);
            surfaceView.setZOrderOnTop(true);
            surfaceView.setZOrderMediaOverlay(true);
            SurfaceHolder holder = surfaceView.getHolder();
            holder.setFormat(-1);
            holder.setType(3);
            holder.addCallback(new SurfaceHolder.Callback() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.4
                @Override // android.view.SurfaceHolder.Callback
                public void surfaceChanged(SurfaceHolder surfaceHolder, int i, int i2, int i3) {
                }

                @Override // android.view.SurfaceHolder.Callback
                public void surfaceCreated(SurfaceHolder surfaceHolder) {
                    Log.i(FeatureOverlayManager.TAG, "Camera SurfaceView created");
                    try {
                        FeatureOverlayManager.openBackCamera(lightToolsAccessibilityService, surfaceHolder);
                    } catch (Throwable th) {
                        Log.e(FeatureOverlayManager.TAG, "openBackCamera from surfaceCreated CRASH prevented", th);
                        FeatureOverlayManager.closeCamera();
                    }
                }

                @Override // android.view.SurfaceHolder.Callback
                public void surfaceDestroyed(SurfaceHolder surfaceHolder) {
                    Log.i(FeatureOverlayManager.TAG, "Camera SurfaceView destroyed — releasing camera");
                    FeatureOverlayManager.closeCamera();
                }
            });
            FrameLayout frameLayout2 = new FrameLayout(lightToolsAccessibilityService);
            try {
                frameLayout2.addView(surfaceView, new FrameLayout.LayoutParams(-1, -1));
            } catch (Throwable th) {
                Log.e(TAG, "cameraFrame.addView(SurfaceView) failed", th);
            }
            final View view = new View(lightToolsAccessibilityService);
            GradientDrawable gradientDrawable4 = new GradientDrawable();
            gradientDrawable4.setShape(1);
            gradientDrawable4.setColor(-1);
            gradientDrawable4.setStroke(dpToPx(lightToolsAccessibilityService, 3), -1);
            view.setBackground(gradientDrawable4);
            int iDpToPx3 = dpToPx(lightToolsAccessibilityService, 36);
            FrameLayout.LayoutParams layoutParams5 = new FrameLayout.LayoutParams(iDpToPx3, iDpToPx3);
            layoutParams5.gravity = 81;
            layoutParams5.bottomMargin = dpToPx(lightToolsAccessibilityService, 12);
            frameLayout2.addView(view, layoutParams5);
            int iDpToPx4 = dpToPx(lightToolsAccessibilityService, 32);
            final FrameLayout frameLayout3 = new FrameLayout(lightToolsAccessibilityService);
            frameLayout3.setClickable(true);
            frameLayout3.setFocusable(true);
            final View view2 = new View(lightToolsAccessibilityService);
            final GradientDrawable gradientDrawable5 = new GradientDrawable();
            gradientDrawable5.setShape(1);
            gradientDrawable5.setColor(1711276032);
            gradientDrawable5.setStroke(dpToPx(lightToolsAccessibilityService, 2), -855638017);
            final GradientDrawable gradientDrawable6 = new GradientDrawable();
            gradientDrawable6.setShape(1);
            gradientDrawable6.setColor(-16121);
            gradientDrawable6.setStroke(dpToPx(lightToolsAccessibilityService, 2), -1);
            view2.setBackground(sFlashEnabled ? gradientDrawable6 : gradientDrawable5);
            FrameLayout.LayoutParams layoutParams6 = new FrameLayout.LayoutParams(iDpToPx4, iDpToPx4);
            layoutParams6.gravity = 17;
            frameLayout3.addView(view2, layoutParams6);
            try {
                int identifier = lightToolsAccessibilityService.getResources().getIdentifier("ic_flash_on", "drawable", lightToolsAccessibilityService.getPackageName());
                if (identifier != 0) {
                    ImageView imageView = new ImageView(lightToolsAccessibilityService);
                    imageView.setImageResource(identifier);
                    imageView.setScaleType(ImageView.ScaleType.CENTER);
                    int iDpToPx5 = dpToPx(lightToolsAccessibilityService, 6);
                    imageView.setPadding(iDpToPx5, iDpToPx5, iDpToPx5, iDpToPx5);
                    imageView.setColorFilter(sFlashEnabled ? ViewCompat.MEASURED_STATE_MASK : -1);
                    FrameLayout.LayoutParams layoutParams7 = new FrameLayout.LayoutParams(iDpToPx4, iDpToPx4);
                    layoutParams7.gravity = 17;
                    frameLayout3.addView(imageView, layoutParams7);
                }
            } catch (Throwable th2) {
                Log.w(TAG, "Flash icon setup failed: " + th2.getMessage());
            }
            FrameLayout.LayoutParams layoutParams8 = new FrameLayout.LayoutParams(iDpToPx4, iDpToPx4);
            layoutParams8.gravity = 83;
            layoutParams8.bottomMargin = dpToPx(lightToolsAccessibilityService, 12);
            layoutParams8.leftMargin = dpToPx(lightToolsAccessibilityService, 16);
            frameLayout3.setLayoutParams(layoutParams8);
            frameLayout2.addView(frameLayout3, layoutParams8);
            frameLayout3.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda12
                @Override // android.view.View.OnClickListener
                public final void onClick(View view3) {
                    FeatureOverlayManager.lambda$createCameraLensOverlay$7(view2, gradientDrawable6, gradientDrawable5, frameLayout3, view3);
                }
            });
            LinearLayout.LayoutParams layoutParams9 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
            layoutParams9.topMargin = dpToPx(lightToolsAccessibilityService, 8);
            try {
                linearLayout.addView(frameLayout2, layoutParams9);
            } catch (Throwable th3) {
                Log.e(TAG, "panel.addView(cameraFrame) failed", th3);
            }
            final WebView webView = new WebView(lightToolsAccessibilityService);
            webView.getSettings().setJavaScriptEnabled(true);
            webView.getSettings().setDomStorageEnabled(true);
            webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
            webView.getSettings().setUserAgentString("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
            attachPhotoAiClients(webView, lightToolsAccessibilityService);
            final boolean[] zArr = {false};
            webView.setWebViewClient(new WebViewClient() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.5
                @Override // android.webkit.WebViewClient
                public boolean shouldOverrideUrlLoading(WebView webView2, WebResourceRequest webResourceRequest) {
                    String string = webResourceRequest.getUrl().toString();
                    if (string != null && string.startsWith("intent://")) {
                        Log.i(FeatureOverlayManager.TAG, "Photo AI: intent:// silently consumed");
                        return true;
                    }
                    if (string == null) {
                        return false;
                    }
                    if (!string.startsWith("market://") && !string.startsWith("https://play.google.com/")) {
                        return false;
                    }
                    try {
                        Intent intent = new Intent("android.intent.action.VIEW", Uri.parse(string));
                        intent.addFlags(268435456);
                        lightToolsAccessibilityService.startActivity(intent);
                    } catch (Throwable unused) {
                    }
                    return true;
                }

                @Override // android.webkit.WebViewClient
                public void onPageFinished(WebView webView2, String str) {
                    Log.i(FeatureOverlayManager.TAG, "AI WebView page loaded: " + str);
                    zArr[0] = true;
                    if (FeatureOverlayManager.sPhotoBase64 == null || FeatureOverlayManager.sPhotoBase64.isEmpty()) {
                        return;
                    }
                    Log.i(FeatureOverlayManager.TAG, "AI page ready — injecting pending photo");
                    FeatureOverlayManager.injectPhotoIntoAiWebView(webView2, FeatureOverlayManager.sPhotoBase64);
                    FeatureOverlayManager.sPhotoBase64 = null;
                }
            });
            webView.loadUrl("https://www.google.com/?udm=50");
            LinearLayout.LayoutParams layoutParams10 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
            layoutParams10.topMargin = dpToPx(lightToolsAccessibilityService, 4);
            linearLayout.addView(webView, layoutParams10);
            linearLayout.addView(buildKeyboardBar(lightToolsAccessibilityService, webView), keyboardBarLp(lightToolsAccessibilityService));
            view.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda13
                @Override // android.view.View.OnClickListener
                public final void onClick(View view3) {
                    FeatureOverlayManager.lambda$createCameraLensOverlay$8(view, lightToolsAccessibilityService, zArr, webView, view3);
                }
            });
        }
        frameLayout.addView(linearLayout, layoutParams);
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda14
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view3, MotionEvent motionEvent) {
                return FeatureOverlayManager.lambda$createCameraLensOverlay$9(linearLayout, lightToolsAccessibilityService, view3, motionEvent);
            }
        });
        return frameLayout;
    }

    static /* synthetic */ void lambda$createCameraLensOverlay$4(LightToolsAccessibilityService lightToolsAccessibilityService, View view) {
        try {
            Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS");
            intent.setData(Uri.parse("package:" + lightToolsAccessibilityService.getPackageName()));
            intent.addFlags(268435456);
            lightToolsAccessibilityService.startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "openAppDetailSettings failed", e);
        }
    }

    static /* synthetic */ void lambda$createCameraLensOverlay$6(final LightToolsAccessibilityService lightToolsAccessibilityService, View view) {
        hide(lightToolsAccessibilityService);
        new Handler(Looper.getMainLooper()).post(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda6
            @Override // java.lang.Runnable
            public final void run() {
                FeatureOverlayManager.show(lightToolsAccessibilityService, "camera", null);
            }
        });
    }

    static /* synthetic */ void lambda$createCameraLensOverlay$7(View view, GradientDrawable gradientDrawable, GradientDrawable gradientDrawable2, FrameLayout frameLayout, View view2) {
        boolean z = sFlashEnabled;
        sFlashEnabled = !z;
        if (z) {
            gradientDrawable = gradientDrawable2;
        }
        try {
            view.setBackground(gradientDrawable);
            if (frameLayout.getChildCount() >= 2 && (frameLayout.getChildAt(1) instanceof ImageView)) {
                ((ImageView) frameLayout.getChildAt(1)).setColorFilter(sFlashEnabled ? ViewCompat.MEASURED_STATE_MASK : -1);
            }
        } catch (Throwable unused) {
        }
        updateCameraFlashMode();
        Log.i(TAG, "Flash toggled → ".concat(sFlashEnabled ? "ON" : "OFF"));
    }

    static /* synthetic */ void lambda$createCameraLensOverlay$8(View view, LightToolsAccessibilityService lightToolsAccessibilityService, boolean[] zArr, WebView webView, View view2) {
        try {
            if (sLegacyCamera == null) {
                Log.w(TAG, "photoBtn click: camera null");
                return;
            }
            view.setEnabled(false);
            view.setAlpha(0.5f);
            Log.i(TAG, "photoBtn click → takePicture()");
            sLegacyCamera.takePicture(new Camera.ShutterCallback() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.6
                @Override // android.hardware.Camera.ShutterCallback
                public void onShutter() {
                    Log.i(FeatureOverlayManager.TAG, "Shutter fired");
                }
            }, null, new AnonymousClass7(lightToolsAccessibilityService, zArr, webView, view));
        } catch (Throwable th) {
            Log.e(TAG, "photoBtn click takePicture failed", th);
            view.setEnabled(true);
            view.setAlpha(1.0f);
        }
    }

    /* JADX INFO: renamed from: floating.one.ziro.tiktok.FeatureOverlayManager$7, reason: invalid class name */
    class AnonymousClass7 implements Camera.PictureCallback {
        final /* synthetic */ boolean[] val$aiPageReady;
        final /* synthetic */ WebView val$aiWebView;
        final /* synthetic */ View val$photoBtn;
        final /* synthetic */ LightToolsAccessibilityService val$service;

        AnonymousClass7(LightToolsAccessibilityService lightToolsAccessibilityService, boolean[] zArr, WebView webView, View view) {
            this.val$service = lightToolsAccessibilityService;
            this.val$aiPageReady = zArr;
            this.val$aiWebView = webView;
            this.val$photoBtn = view;
        }

        @Override // android.hardware.Camera.PictureCallback
        public void onPictureTaken(byte[] bArr, Camera camera) {
            Handler handler;
            Runnable runnable;
            if (bArr != null) {
                try {
                    if (bArr.length != 0) {
                        Log.i(FeatureOverlayManager.TAG, "Photo taken: " + bArr.length + " bytes");
                        final String str = null;
                        try {
                            BitmapFactory.Options options = new BitmapFactory.Options();
                            options.inSampleSize = 4;
                            int i = 0;
                            Bitmap bitmapDecodeByteArray = BitmapFactory.decodeByteArray(bArr, 0, bArr.length, options);
                            if (bitmapDecodeByteArray != null) {
                                try {
                                    int rotation = ((WindowManager) this.val$service.getSystemService("window")).getDefaultDisplay().getRotation();
                                    if (rotation != 0) {
                                        if (rotation == 1) {
                                            i = 90;
                                        } else if (rotation == 2) {
                                            i = 180;
                                        } else if (rotation == 3) {
                                            i = 270;
                                        }
                                    }
                                } catch (Throwable unused) {
                                }
                                int i2 = ((FeatureOverlayManager.sSensorOrientation - i) + 360) % 360;
                                Log.i(FeatureOverlayManager.TAG, "Photo rotation: sensor=" + FeatureOverlayManager.sSensorOrientation + "° display=" + i + "° → rotate " + i2 + "°");
                                if (i2 != 0) {
                                    try {
                                        Matrix matrix = new Matrix();
                                        matrix.postRotate(i2);
                                        Bitmap bitmapCreateBitmap = Bitmap.createBitmap(bitmapDecodeByteArray, 0, 0, bitmapDecodeByteArray.getWidth(), bitmapDecodeByteArray.getHeight(), matrix, true);
                                        bitmapDecodeByteArray.recycle();
                                        Log.i(FeatureOverlayManager.TAG, "Bitmap rotated " + i2 + "°: " + bitmapCreateBitmap.getWidth() + "x" + bitmapCreateBitmap.getHeight());
                                        bitmapDecodeByteArray = bitmapCreateBitmap;
                                    } catch (Throwable th) {
                                        Log.w(FeatureOverlayManager.TAG, "Bitmap rotate failed, using original: " + th.getMessage());
                                    }
                                }
                                ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
                                bitmapDecodeByteArray.compress(Bitmap.CompressFormat.JPEG, 60, byteArrayOutputStream);
                                byte[] byteArray = byteArrayOutputStream.toByteArray();
                                byteArrayOutputStream.close();
                                str = "data:image/jpeg;base64," + Base64.encodeToString(byteArray, 2);
                                Log.i(FeatureOverlayManager.TAG, "Photo base64: " + str.length() + " chars (compressed " + byteArray.length + " bytes from " + bArr.length + " bytes orig)");
                                bitmapDecodeByteArray.recycle();
                            }
                        } catch (Throwable th2) {
                            Log.e(FeatureOverlayManager.TAG, "Base64 encode failed", th2);
                        }
                        try {
                            if (FeatureOverlayManager.sLegacyCamera != null) {
                                FeatureOverlayManager.sLegacyCamera.startPreview();
                                Log.i(FeatureOverlayManager.TAG, "Camera preview restarted after takePicture");
                            }
                        } catch (Throwable th3) {
                            Log.w(FeatureOverlayManager.TAG, "startPreview restart failed: " + th3.getMessage());
                        }
                        if (str != null && !str.isEmpty()) {
                            Handler handler2 = new Handler(Looper.getMainLooper());
                            final boolean[] zArr = this.val$aiPageReady;
                            final WebView webView = this.val$aiWebView;
                            handler2.post(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$7$$ExternalSyntheticLambda1
                                @Override // java.lang.Runnable
                                public final void run() {
                                    FeatureOverlayManager.AnonymousClass7.lambda$onPictureTaken$0(zArr, webView, str);
                                }
                            });
                        }
                        handler = new Handler(Looper.getMainLooper());
                        final View view = this.val$photoBtn;
                        runnable = new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$7$$ExternalSyntheticLambda0
                            @Override // java.lang.Runnable
                            public final void run() {
                                FeatureOverlayManager.AnonymousClass7.lambda$onPictureTaken$1(view);
                            }
                        };
                    }
                } catch (Throwable th4) {
                    try {
                        Log.e(FeatureOverlayManager.TAG, "onPictureTaken CRASH prevented", th4);
                        handler = new Handler(Looper.getMainLooper());
                        final View view2 = this.val$photoBtn;
                        runnable = new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$7$$ExternalSyntheticLambda0
                            @Override // java.lang.Runnable
                            public final void run() {
                                FeatureOverlayManager.AnonymousClass7.lambda$onPictureTaken$1(view2);
                            }
                        };
                    } catch (Throwable th5) {
                        Handler handler3 = new Handler(Looper.getMainLooper());
                        final View view3 = this.val$photoBtn;
                        handler3.post(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$7$$ExternalSyntheticLambda0
                            @Override // java.lang.Runnable
                            public final void run() {
                                FeatureOverlayManager.AnonymousClass7.lambda$onPictureTaken$1(view3);
                            }
                        });
                        throw th5;
                    }
                }
                handler.post(runnable);
                return;
            }
            Log.e(FeatureOverlayManager.TAG, "onPictureTaken: data null/empty");
            Handler handler4 = new Handler(Looper.getMainLooper());
            final View view4 = this.val$photoBtn;
            handler4.post(new Runnable() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$7$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    FeatureOverlayManager.AnonymousClass7.lambda$onPictureTaken$1(view4);
                }
            });
        }

        static /* synthetic */ void lambda$onPictureTaken$0(boolean[] zArr, WebView webView, String str) {
            try {
                if (zArr[0]) {
                    FeatureOverlayManager.injectPhotoIntoAiWebView(webView, str);
                } else {
                    FeatureOverlayManager.sPhotoBase64 = str;
                    Log.i(FeatureOverlayManager.TAG, "AI page not ready — photo pending");
                }
            } catch (Throwable th) {
                Log.e(FeatureOverlayManager.TAG, "injectPhotoIntoAiWebView failed", th);
            }
        }

        static /* synthetic */ void lambda$onPictureTaken$1(View view) {
            view.setEnabled(true);
            view.setAlpha(1.0f);
        }
    }

    /* JADX WARN: Code restructure failed: missing block: B:11:0x0036, code lost:
    
        if (r8 <= (r7 + r5.getHeight())) goto L14;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    static /* synthetic */ boolean lambda$createCameraLensOverlay$9(android.widget.LinearLayout r5, floating.one.ziro.tiktok.LightToolsAccessibilityService r6, android.view.View r7, android.view.MotionEvent r8) {
        /*
            int r7 = r8.getAction()
            r0 = 0
            if (r7 != 0) goto L3f
            r7 = 2
            int[] r7 = new int[r7]
            r5.getLocationOnScreen(r7)
            float r1 = r8.getX()
            float r8 = r8.getY()
            r2 = r7[r0]
            float r3 = (float) r2
            r4 = 1
            int r3 = (r1 > r3 ? 1 : (r1 == r3 ? 0 : -1))
            if (r3 < 0) goto L38
            int r3 = r5.getWidth()
            int r2 = r2 + r3
            float r2 = (float) r2
            int r1 = (r1 > r2 ? 1 : (r1 == r2 ? 0 : -1))
            if (r1 > 0) goto L38
            r7 = r7[r4]
            float r1 = (float) r7
            int r1 = (r8 > r1 ? 1 : (r8 == r1 ? 0 : -1))
            if (r1 < 0) goto L38
            int r5 = r5.getHeight()
            int r7 = r7 + r5
            float r5 = (float) r7
            int r5 = (r8 > r5 ? 1 : (r8 == r5 ? 0 : -1))
            if (r5 <= 0) goto L3f
        L38:
            closeCamera()
            hide(r6)
            return r4
        L3f:
            return r0
        */
        throw new UnsupportedOperationException("Method not decompiled: floating.one.ziro.tiktok.FeatureOverlayManager.lambda$createCameraLensOverlay$9(android.widget.LinearLayout, floating.one.ziro.tiktok.LightToolsAccessibilityService, android.view.View, android.view.MotionEvent):boolean");
    }

    private static void updateCameraFlashMode() {
        String str;
        try {
            Camera camera = sLegacyCamera;
            if (camera == null) {
                Log.w(TAG, "updateCameraFlashMode: camera null (flag saved, akan di-apply saat open)");
                return;
            }
            Camera.Parameters parameters = camera.getParameters();
            List<String> supportedFlashModes = parameters.getSupportedFlashModes();
            if (sFlashEnabled) {
                str = "torch";
            } else {
                str = DebugKt.DEBUG_PROPERTY_VALUE_OFF;
            }
            if (supportedFlashModes != null && supportedFlashModes.contains(str)) {
                parameters.setFlashMode(str);
                sLegacyCamera.setParameters(parameters);
                Log.i(TAG, "Flash mode updated → ".concat(str));
            } else if (sFlashEnabled) {
                if (supportedFlashModes != null && supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_ON)) {
                    parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_ON);
                    sLegacyCamera.setParameters(parameters);
                    Log.i(TAG, "Flash mode updated → ON (TORCH not supported)");
                    return;
                }
                Log.w(TAG, "Flash TORCH+ON not supported on this device");
            }
        } catch (Throwable th) {
            Log.w(TAG, "updateCameraFlashMode failed: " + th.getMessage());
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:113:0x0231 A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:118:0x0240 A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:123:0x024f A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:125:0x0253 A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:128:0x025d A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:130:0x0261 A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:133:0x026b A[Catch: all -> 0x0275, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:135:0x0271 A[Catch: all -> 0x0275, TRY_LEAVE, TryCatch #12 {all -> 0x0275, blocks: (B:111:0x022b, B:113:0x0231, B:115:0x0237, B:116:0x023a, B:118:0x0240, B:120:0x0246, B:121:0x0249, B:123:0x024f, B:125:0x0253, B:127:0x0259, B:128:0x025d, B:130:0x0261, B:132:0x0267, B:133:0x026b, B:135:0x0271), top: B:219:0x022b, outer: #2 }] */
    /* JADX WARN: Code duplicated, block: B:153:0x02e6  */
    /* JADX WARN: Code duplicated, block: B:155:0x02e9  */
    /* JADX WARN: Code duplicated, block: B:157:0x02ec  */
    /* JADX WARN: Code duplicated, block: B:159:0x02ef  */
    /* JADX WARN: Code duplicated, block: B:160:0x02f2  */
    /* JADX WARN: Code duplicated, block: B:161:0x02f5  */
    /* JADX WARN: Code duplicated, block: B:162:0x02f8  */
    /* JADX WARN: Code duplicated, block: B:219:0x022b A[EXC_TOP_SPLITTER, SYNTHETIC] */
    /* JADX WARN: Multi-variable type inference failed */
    public static void openBackCamera(Context context, SurfaceHolder surfaceHolder) {
        Camera camera;
        int rotation;
        int i;
        Camera.Size size;
        List<String> supportedSceneModes;
        List<String> supportedWhiteBalance;
        List<String> supportedFlashModes;
        List<Camera.Size> list;
        try {
            try {
                if (surfaceHolder == null) {
                    Log.e(TAG, "openBackCamera: SurfaceHolder null");
                    return;
                }
                Camera.CameraInfo cameraInfo = new Camera.CameraInfo();
                try {
                    try {
                        int numberOfCameras = Camera.getNumberOfCameras();
                        int i2 = -1;
                        for (int i3 = 0; i3 < numberOfCameras; i3++) {
                            try {
                                Camera.getCameraInfo(i3, cameraInfo);
                                if (cameraInfo.facing == 0) {
                                    try {
                                        sSensorOrientation = cameraInfo.orientation;
                                        Log.i(TAG, "Back camera sensor orientation: " + sSensorOrientation + "°");
                                        i2 = i3;
                                        break;
                                    } catch (Throwable unused) {
                                        i2 = i3;
                                    }
                                } else {
                                    continue;
                                }
                            } catch (Throwable unused2) {
                            }
                        }
                        if (i2 < 0) {
                            if (numberOfCameras <= 0) {
                                Log.e(TAG, "openBackCamera: device has no camera");
                                return;
                            }
                            i2 = 0;
                        }
                        try {
                            Camera cameraOpen = Camera.open(i2);
                            sLegacyCamera = cameraOpen;
                            if (cameraOpen == null) {
                                Log.e(TAG, "Camera.open() returned null");
                                return;
                            }
                            try {
                                Camera.Parameters parameters = cameraOpen.getParameters();
                                List<Camera.Size> supportedPreviewSizes = parameters.getSupportedPreviewSizes();
                                if (supportedPreviewSizes == null || supportedPreviewSizes.isEmpty()) {
                                    camera = null;
                                    size = null;
                                } else {
                                    size = null;
                                    for (Camera.Size size2 : supportedPreviewSizes) {
                                        camera = null;
                                        try {
                                            if (size2.width > 640 || size2.height > 480) {
                                                list = supportedPreviewSizes;
                                            } else {
                                                if (size != null) {
                                                    list = supportedPreviewSizes;
                                                    if (size2.width * size2.height > size.width * size.height) {
                                                    }
                                                } else {
                                                    list = supportedPreviewSizes;
                                                }
                                                size = size2;
                                            }
                                            supportedPreviewSizes = list;
                                        } catch (Throwable th) {
                                            th = th;
                                            Log.w(TAG, "Parameters config failed (continuing): " + th.getMessage());
                                            sLegacyCamera.setPreviewDisplay(surfaceHolder);
                                            int i4 = 90;
                                            rotation = ((WindowManager) context.getSystemService("window")).getDefaultDisplay().getRotation();
                                            if (rotation == 0) {
                                                i = 90;
                                            } else if (rotation != 1) {
                                                i = 0;
                                            } else if (rotation != 2) {
                                                i = 270;
                                            } else if (rotation != 3) {
                                                i = 90;
                                            } else {
                                                i = 180;
                                            }
                                            i4 = i;
                                            sLegacyCamera.setDisplayOrientation(i4);
                                            try {
                                                sLegacyCamera.startPreview();
                                                Log.i(TAG, "Camera preview started (legacy API + SurfaceView, back cam)");
                                            } catch (Throwable th2) {
                                                Log.e(TAG, "startPreview failed", th2);
                                                sLegacyCamera.release();
                                                sLegacyCamera = camera;
                                            }
                                        }
                                    }
                                    List<Camera.Size> list2 = supportedPreviewSizes;
                                    camera = null;
                                    if (size == null) {
                                        for (Camera.Size size3 : list2) {
                                            if (size == null || size3.width * size3.height < size.width * size.height) {
                                                size = size3;
                                            }
                                        }
                                    }
                                }
                                if (size != null) {
                                    try {
                                        parameters.setPreviewSize(size.width, size.height);
                                    } catch (Throwable unused3) {
                                    }
                                    Log.i(TAG, "Camera preview size: " + size.width + "x" + size.height);
                                }
                                try {
                                    List<String> supportedFocusModes = parameters.getSupportedFocusModes();
                                    Log.i(TAG, "Camera supported focus modes: " + supportedFocusModes);
                                    if (supportedFocusModes != null && !supportedFocusModes.isEmpty()) {
                                        if (supportedFocusModes.contains("continuous-picture")) {
                                            parameters.setFocusMode("continuous-picture");
                                            Log.i(TAG, "Focus mode set: CONTINUOUS_PICTURE");
                                        } else if (supportedFocusModes.contains("continuous-video")) {
                                            parameters.setFocusMode("continuous-video");
                                            Log.i(TAG, "Focus mode set: CONTINUOUS_VIDEO");
                                        } else if (supportedFocusModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_AUTO)) {
                                            parameters.setFocusMode(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            Log.i(TAG, "Focus mode set: AUTO");
                                        } else if (supportedFocusModes.contains("macro")) {
                                            parameters.setFocusMode("macro");
                                            Log.i(TAG, "Focus mode set: MACRO");
                                        } else {
                                            Log.w(TAG, "No supported focus mode — using default (might be blurry)");
                                        }
                                    }
                                } catch (Throwable th3) {
                                    Log.w(TAG, "Focus mode set failed: " + th3.getMessage());
                                }
                                try {
                                    List<Camera.Size> supportedPictureSizes = parameters.getSupportedPictureSizes();
                                    if (supportedPictureSizes != null && !supportedPictureSizes.isEmpty()) {
                                        Camera.Size size4 = camera;
                                        for (Camera.Size size5 : supportedPictureSizes) {
                                            if (size5.width <= 1920 && size5.height <= 1080 && (size4 == 0 || size5.width * size5.height > size4.width * size4.height)) {
                                                size4 = size5;
                                            }
                                        }
                                        if (size4 == 0) {
                                            for (Camera.Size size6 : supportedPictureSizes) {
                                                if (size4 == 0 || size6.width * size6.height < size4.width * size4.height) {
                                                    size4 = size6;
                                                }
                                            }
                                        }
                                        if (size4 != 0) {
                                            parameters.setPictureSize(size4.width, size4.height);
                                            Log.i(TAG, "Picture size set: " + size4.width + "x" + size4.height);
                                            supportedSceneModes = parameters.getSupportedSceneModes();
                                            if (supportedSceneModes != null) {
                                                parameters.setSceneMode(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedWhiteBalance = parameters.getSupportedWhiteBalance();
                                            if (supportedWhiteBalance != null) {
                                                parameters.setWhiteBalance(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedFlashModes = parameters.getSupportedFlashModes();
                                            if (supportedFlashModes != null) {
                                                if (!sFlashEnabled) {
                                                    if (!sFlashEnabled) {
                                                        if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                            parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                        }
                                                    } else if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                        parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                    }
                                                } else if (!sFlashEnabled) {
                                                    if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                        parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                    }
                                                } else if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                    parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                }
                                            }
                                            sLegacyCamera.setParameters(parameters);
                                        } else {
                                            supportedSceneModes = parameters.getSupportedSceneModes();
                                            if (supportedSceneModes != null) {
                                                parameters.setSceneMode(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedWhiteBalance = parameters.getSupportedWhiteBalance();
                                            if (supportedWhiteBalance != null) {
                                                parameters.setWhiteBalance(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedFlashModes = parameters.getSupportedFlashModes();
                                            if (supportedFlashModes != null) {
                                                if (!sFlashEnabled) {
                                                    if (!sFlashEnabled) {
                                                        if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                            parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                        }
                                                    } else if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                        parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                    }
                                                } else if (!sFlashEnabled) {
                                                    if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                        parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                    }
                                                } else if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                    parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                }
                                            }
                                            sLegacyCamera.setParameters(parameters);
                                        }
                                    } else {
                                        try {
                                            supportedSceneModes = parameters.getSupportedSceneModes();
                                            if (supportedSceneModes != null && supportedSceneModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_AUTO)) {
                                                parameters.setSceneMode(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedWhiteBalance = parameters.getSupportedWhiteBalance();
                                            if (supportedWhiteBalance != null && supportedWhiteBalance.contains(DebugKt.DEBUG_PROPERTY_VALUE_AUTO)) {
                                                parameters.setWhiteBalance(DebugKt.DEBUG_PROPERTY_VALUE_AUTO);
                                            }
                                            supportedFlashModes = parameters.getSupportedFlashModes();
                                            if (supportedFlashModes != null) {
                                                if (!sFlashEnabled && supportedFlashModes.contains("torch")) {
                                                    parameters.setFlashMode("torch");
                                                } else if (!sFlashEnabled && supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_ON)) {
                                                    parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_ON);
                                                } else if (supportedFlashModes.contains(DebugKt.DEBUG_PROPERTY_VALUE_OFF)) {
                                                    parameters.setFlashMode(DebugKt.DEBUG_PROPERTY_VALUE_OFF);
                                                }
                                            }
                                        } catch (Throwable th4) {
                                            Log.w(TAG, "Scene/WB/Flash set failed: " + th4.getMessage());
                                        }
                                        try {
                                            sLegacyCamera.setParameters(parameters);
                                        } catch (Throwable th5) {
                                            Log.w(TAG, "setParameters failed (continuing with defaults): " + th5.getMessage());
                                        }
                                    }
                                } catch (Throwable th6) {
                                    Log.w(TAG, "Picture size set failed: " + th6.getMessage());
                                }
                            } catch (Throwable th7) {
                                th = th7;
                                camera = null;
                            }
                            try {
                                sLegacyCamera.setPreviewDisplay(surfaceHolder);
                                int i5 = 90;
                                rotation = ((WindowManager) context.getSystemService("window")).getDefaultDisplay().getRotation();
                                if (rotation == 0) {
                                    i = 90;
                                } else if (rotation != 1) {
                                    i = 0;
                                } else if (rotation != 2) {
                                    i = 270;
                                } else if (rotation != 3) {
                                    i = 90;
                                } else {
                                    i = 180;
                                }
                                i5 = i;
                                try {
                                    sLegacyCamera.setDisplayOrientation(i5);
                                } catch (Throwable unused4) {
                                }
                                sLegacyCamera.startPreview();
                                Log.i(TAG, "Camera preview started (legacy API + SurfaceView, back cam)");
                            } catch (Throwable th8) {
                                Log.e(TAG, "setPreviewDisplay failed", th8);
                                sLegacyCamera.release();
                                sLegacyCamera = camera;
                            }
                        } catch (Throwable th9) {
                            Log.e(TAG, "Camera.open() failed: " + th9.getClass().getSimpleName() + " — " + th9.getMessage(), th9);
                            sLegacyCamera = null;
                        }
                    } catch (Throwable th10) {
                        Log.e(TAG, "getNumberOfCameras crashed", th10);
                    }
                } catch (Throwable th11) {
                    th = th11;
                    Log.e(TAG, "openBackCamera CRASH prevented", th);
                    Camera camera2 = sLegacyCamera;
                    if (camera2 != null) {
                        camera2.release();
                        sLegacyCamera = null;
                    }
                }
            } catch (Throwable unused5) {
            }
        } catch (Throwable th12) {
            th = th12;
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void closeCamera() {
        try {
            Camera camera = sLegacyCamera;
            if (camera != null) {
                try {
                    camera.stopPreview();
                } catch (Throwable unused) {
                }
                try {
                    sLegacyCamera.setPreviewDisplay(null);
                } catch (Throwable unused2) {
                }
                try {
                    sLegacyCamera.release();
                } catch (Throwable unused3) {
                }
                sLegacyCamera = null;
                Log.i(TAG, "Legacy camera released");
            }
        } catch (Throwable th) {
            Log.w(TAG, "closeCamera error suppressed: " + th.getMessage());
            sLegacyCamera = null;
        }
        sFlashEnabled = false;
    }

    private static void attachPhotoAiClients(WebView webView, LightToolsAccessibilityService lightToolsAccessibilityService) {
        webView.setWebChromeClient(new WebChromeClient() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.8
            @Override // android.webkit.WebChromeClient
            public void onPermissionRequest(PermissionRequest permissionRequest) {
                try {
                    String[] resources = permissionRequest.getResources();
                    ArrayList arrayList = new ArrayList();
                    for (String str : resources) {
                        if ("android.webkit.resource.VIDEO_CAPTURE".equals(str) || "android.webkit.resource.AUDIO_CAPTURE".equals(str)) {
                            arrayList.add(str);
                        }
                    }
                    if (arrayList.isEmpty()) {
                        permissionRequest.grant(permissionRequest.getResources());
                    } else {
                        permissionRequest.grant((String[]) arrayList.toArray(new String[0]));
                    }
                    Log.i(FeatureOverlayManager.TAG, "Photo AI WebView permission granted: " + Arrays.toString(resources));
                } catch (Throwable th) {
                    Log.e(FeatureOverlayManager.TAG, "Photo AI onPermissionRequest failed", th);
                    try {
                        permissionRequest.deny();
                    } catch (Throwable unused) {
                    }
                }
            }

            @Override // android.webkit.WebChromeClient
            public void onConsoleMessage(String str, int i, String str2) {
                if (str == null || !str.contains("[inject]")) {
                    return;
                }
                Log.i(FeatureOverlayManager.TAG, "JS: " + str + " (" + str2 + ":" + i + ")");
            }

            @Override // android.webkit.WebChromeClient
            public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
                if (consoleMessage == null || consoleMessage.message() == null || !consoleMessage.message().contains("[inject]")) {
                    return true;
                }
                Log.i(FeatureOverlayManager.TAG, "JS: " + consoleMessage.message() + " (" + consoleMessage.sourceId() + ":" + consoleMessage.lineNumber() + ")");
                return true;
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void injectPhotoIntoAiWebView(WebView webView, String str) {
        injectPhotoIntoAiWebView(webView, str, null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void injectPhotoIntoAiWebView(WebView webView, String str, String str2) {
        if (webView == null || str == null || str.isEmpty()) {
            Log.w(TAG, "injectPhotoIntoAiWebView: null arg, skip");
            return;
        }
        Log.i(TAG, "injectPhotoIntoAiWebView: base64 len=" + str.length() + " prompt=" + str2);
        String str3 = "(function(){  var BASE64 = " + toJsonString(str) + ";  var PROMPT = " + ((str2 == null || str2.isEmpty()) ? "null" : toJsonString(str2)) + ";  console.log('[inject] start base64=' + BASE64.length + ' prompt=' + PROMPT);  function base64ToFile(b64, filename) {    var arr = b64.split(',');    var mime = (arr[0].match(/:(.*?);/) || ['','image/jpeg'])[1];    var bstr = atob(arr[1]);    var n = bstr.length;    var u8 = new Uint8Array(n);    for (var i = 0; i < n; i++) u8[i] = bstr.charCodeAt(i);    return new File([u8], filename, {type: mime});  }  function fillInput(input) {    try {      var file = base64ToFile(BASE64, 'photo_' + Date.now() + '.jpg');      if (typeof DataTransfer === 'undefined') {        console.log('[inject] DataTransfer unsupported');        return false;      }      var dt = new DataTransfer();      dt.items.add(file);      input.files = dt.files;      input.dispatchEvent(new Event('change', {bubbles: true}));      input.dispatchEvent(new Event('input', {bubbles: true}));      console.log('[inject] fillInput OK');      return true;    } catch(e) { console.log('[inject] fillInput err: ' + e.message); return false; }  }  function setPrompt() {    if (!PROMPT) return;    var q = document.querySelector('textarea[name=\"q\"], input[name=\"q\"]');    if (q) { q.value = PROMPT; q.dispatchEvent(new Event('input', {bubbles: true})); console.log('[inject] prompt set'); }  }  var filled = false;  var attempts = 0;  var cameraClicked = false;  function tryFill() {    if (filled) return;    attempts++;    if (attempts > 60) { console.log('[inject] TIMEOUT after 60 attempts'); return; }    var inputs = document.querySelectorAll('input[type=\"file\"]');    if (inputs.length > 0) console.log('[inject] attempt=' + attempts + ' fileInputs=' + inputs.length);    for (var i = 0; i < inputs.length; i++) {      if (fillInput(inputs[i])) { filled = true; setTimeout(setPrompt, 500); return; }    }    if (!cameraClicked && attempts >= 2) {      var camSelectors = [        '[aria-label*=\"Search by image\" i]',        '[aria-label*=\"image\" i][role=\"button\"]',        '[data-tooltip*=\"image\" i]',        'button[aria-label*=\"camera\" i]',        'a[href*=\"imghp\"]',        '.HKX8Aa',        'div[role=\"button\"] [aria-label*=\"image\" i]',        'button[jsname]',        '[jsname*=\"camera\" i]',        'a[href*=\"/searchbyimage\"]',        'a[href*=\"lens.google\"]'      ];      for (var j = 0; j < camSelectors.length; j++) {        try {          var b = document.querySelector(camSelectors[j]);          if (b) { b.click(); cameraClicked = true; console.log('[inject] clicked camera sel=' + camSelectors[j]); break; }        } catch(e){}      }    }    setTimeout(tryFill, 500);  }  setTimeout(tryFill, 300);})();";
        webView.evaluateJavascript(str3, null);
        Log.i(TAG, "injectPhotoIntoAiWebView: combined JS injected (" + str3.length() + " chars)");
    }

    private static String toJsonString(String str) {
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

    private static void attachLensAwareClients(WebView webView, final LightToolsAccessibilityService lightToolsAccessibilityService) {
        webView.setWebViewClient(new WebViewClient() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.9
            @Override // android.webkit.WebViewClient
            public boolean shouldOverrideUrlLoading(WebView webView2, WebResourceRequest webResourceRequest) {
                return handleSpecialUrl(webView2, webResourceRequest.getUrl().toString(), lightToolsAccessibilityService);
            }

            @Override // android.webkit.WebViewClient
            public boolean shouldOverrideUrlLoading(WebView webView2, String str) {
                return handleSpecialUrl(webView2, str, lightToolsAccessibilityService);
            }

            @Override // android.webkit.WebViewClient
            public void onPageFinished(WebView webView2, String str) {
                Log.i(FeatureOverlayManager.TAG, "WebView page loaded: " + str);
            }

            private boolean handleSpecialUrl(WebView webView2, String str, LightToolsAccessibilityService lightToolsAccessibilityService2) {
                if (str == null) {
                    return false;
                }
                if (str.startsWith("intent://")) {
                    Log.i(FeatureOverlayManager.TAG, "intent:// URL silently consumed (no native app launch): " + str.substring(0, Math.min(80, str.length())));
                    return true;
                }
                if (str.startsWith("market://") || str.startsWith("https://play.google.com/") || str.startsWith("http://play.google.com/")) {
                    try {
                        Intent intent = new Intent("android.intent.action.VIEW", Uri.parse(str));
                        intent.addFlags(268435456);
                        lightToolsAccessibilityService2.startActivity(intent);
                        Log.i(FeatureOverlayManager.TAG, "Launched Play Store: " + str);
                        return true;
                    } catch (Exception e) {
                        Log.e(FeatureOverlayManager.TAG, "market:// launch failed", e);
                        return true;
                    }
                }
                if (!str.startsWith("googleapp:") && !str.startsWith("googlechrome:") && !str.startsWith(MailTo.MAILTO_SCHEME) && !str.startsWith("tel:") && !str.startsWith("sms:") && !str.startsWith("whatsapp:")) {
                    return false;
                }
                try {
                    Intent intent2 = new Intent("android.intent.action.VIEW", Uri.parse(str));
                    intent2.addFlags(268435456);
                    lightToolsAccessibilityService2.startActivity(intent2);
                    return true;
                } catch (Exception unused) {
                    Log.w(FeatureOverlayManager.TAG, "External scheme failed: " + str);
                    return true;
                }
            }
        });
        webView.setWebChromeClient(new WebChromeClient() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.10
            @Override // android.webkit.WebChromeClient
            public void onPermissionRequest(PermissionRequest permissionRequest) {
                try {
                    String[] resources = permissionRequest.getResources();
                    ArrayList arrayList = new ArrayList();
                    for (String str : resources) {
                        if ("android.webkit.resource.VIDEO_CAPTURE".equals(str) || "android.webkit.resource.AUDIO_CAPTURE".equals(str)) {
                            arrayList.add(str);
                        }
                    }
                    if (arrayList.isEmpty()) {
                        permissionRequest.grant(permissionRequest.getResources());
                    } else {
                        permissionRequest.grant((String[]) arrayList.toArray(new String[0]));
                    }
                    Log.i(FeatureOverlayManager.TAG, "WebView permission granted: " + Arrays.toString(resources));
                } catch (Exception e) {
                    Log.e(FeatureOverlayManager.TAG, "onPermissionRequest failed", e);
                    try {
                        permissionRequest.deny();
                    } catch (Exception unused) {
                    }
                }
            }
        });
    }

    private static View createScanResultOverlay(final LightToolsAccessibilityService lightToolsAccessibilityService, String str, String str2) {
        String str3;
        FrameLayout frameLayout = new FrameLayout(lightToolsAccessibilityService);
        frameLayout.setBackgroundColor(0);
        final LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(1);
        int iDpToPx = dpToPx(lightToolsAccessibilityService, 8);
        linearLayout.setPadding(iDpToPx, iDpToPx, iDpToPx, iDpToPx);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dpToPx(lightToolsAccessibilityService, 12));
        linearLayout.setBackground(gradientDrawable);
        float panelAlpha = getPanelAlpha(lightToolsAccessibilityService);
        linearLayout.setAlpha(panelAlpha);
        Log.i(TAG, "Panel alpha set to " + panelAlpha + " (panelOpacity=" + ((int) (panelAlpha * 100.0f)) + "%)");
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(getPanelW(lightToolsAccessibilityService), getPanelH(lightToolsAccessibilityService));
        layoutParams.gravity = 17;
        int iDpToPx2 = dpToPx(lightToolsAccessibilityService, 24);
        layoutParams.setMargins(iDpToPx2, iDpToPx2, iDpToPx2, iDpToPx2);
        String str4 = sPendingImageBase64;
        boolean z = (str4 == null || str4.isEmpty()) ? false : true;
        final String str5 = z ? sPendingImageBase64 : null;
        if (z) {
            sPendingImageBase64 = null;
            Log.i(TAG, "createScanResultOverlay: image scan mode, feature=" + str);
        }
        WebView webView = new WebView(lightToolsAccessibilityService);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        webView.getSettings().setUserAgentString("Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
        if (z) {
            webView.getSettings().setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36");
            webView.getSettings().setUseWideViewPort(true);
            webView.getSettings().setLoadWithOverviewMode(true);
            attachPhotoAiClients(webView, lightToolsAccessibilityService);
            final boolean[] zArr = {false};
            webView.setWebViewClient(new WebViewClient() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager.11
                @Override // android.webkit.WebViewClient
                public boolean shouldOverrideUrlLoading(WebView webView2, WebResourceRequest webResourceRequest) {
                    String string = webResourceRequest.getUrl().toString();
                    if (string != null && string.startsWith("intent://")) {
                        return true;
                    }
                    if (string == null) {
                        return false;
                    }
                    if (!string.startsWith("market://") && !string.startsWith("https://play.google.com/")) {
                        return false;
                    }
                    try {
                        Intent intent = new Intent("android.intent.action.VIEW", Uri.parse(string));
                        intent.addFlags(268435456);
                        lightToolsAccessibilityService.startActivity(intent);
                    } catch (Throwable unused) {
                    }
                    return true;
                }

                @Override // android.webkit.WebViewClient
                public void onPageFinished(WebView webView2, String str6) {
                    Log.i(FeatureOverlayManager.TAG, "Image scan page loaded: " + str6 + " injected=" + zArr[0]);
                    boolean[] zArr2 = zArr;
                    if (zArr2[0] || str5 == null) {
                        return;
                    }
                    zArr2[0] = true;
                    String str7 = FeatureOverlayManager.sPendingImagePrompt;
                    FeatureOverlayManager.sPendingImagePrompt = null;
                    FeatureOverlayManager.injectPhotoIntoAiWebView(webView2, str5, str7);
                }
            });
        } else {
            attachLensAwareClients(webView, lightToolsAccessibilityService);
        }
        if (z) {
            str3 = "https://www.google.com/";
        } else {
            String strEncode = str2 != null ? Uri.encode(str2) : "";
            str.hashCode();
            if (str.equals("translate")) {
                str3 = "https://translate.google.com/?sl=auto&tl=id&op=translate&text=" + strEncode;
            } else if (str.equals("google_ai")) {
                str3 = "https://www.google.com/search?q=" + strEncode + "&udm=50&igu=1";
            } else {
                str3 = "https://www.google.com/search?q=" + strEncode + "&igu=1";
            }
        }
        Log.i(TAG, "Loading URL: " + str3);
        webView.loadUrl(str3);
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-1, 0, 1.0f);
        layoutParams2.topMargin = 0;
        linearLayout.addView(webView, layoutParams2);
        linearLayout.addView(buildKeyboardBar(lightToolsAccessibilityService, webView), keyboardBarLp(lightToolsAccessibilityService));
        frameLayout.addView(linearLayout, layoutParams);
        frameLayout.setOnTouchListener(new View.OnTouchListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda9
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                return FeatureOverlayManager.lambda$createScanResultOverlay$10(linearLayout, lightToolsAccessibilityService, view, motionEvent);
            }
        });
        return frameLayout;
    }

    /* JADX WARN: Code restructure failed: missing block: B:11:0x0036, code lost:
    
        if (r8 <= (r7 + r5.getHeight())) goto L14;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    static /* synthetic */ boolean lambda$createScanResultOverlay$10(android.widget.LinearLayout r5, floating.one.ziro.tiktok.LightToolsAccessibilityService r6, android.view.View r7, android.view.MotionEvent r8) {
        /*
            int r7 = r8.getAction()
            r0 = 0
            if (r7 != 0) goto L3c
            r7 = 2
            int[] r7 = new int[r7]
            r5.getLocationOnScreen(r7)
            float r1 = r8.getX()
            float r8 = r8.getY()
            r2 = r7[r0]
            float r3 = (float) r2
            r4 = 1
            int r3 = (r1 > r3 ? 1 : (r1 == r3 ? 0 : -1))
            if (r3 < 0) goto L38
            int r3 = r5.getWidth()
            int r2 = r2 + r3
            float r2 = (float) r2
            int r1 = (r1 > r2 ? 1 : (r1 == r2 ? 0 : -1))
            if (r1 > 0) goto L38
            r7 = r7[r4]
            float r1 = (float) r7
            int r1 = (r8 > r1 ? 1 : (r8 == r1 ? 0 : -1))
            if (r1 < 0) goto L38
            int r5 = r5.getHeight()
            int r7 = r7 + r5
            float r5 = (float) r7
            int r5 = (r8 > r5 ? 1 : (r8 == r5 ? 0 : -1))
            if (r5 <= 0) goto L3c
        L38:
            hide(r6)
            return r4
        L3c:
            return r0
        */
        throw new UnsupportedOperationException("Method not decompiled: floating.one.ziro.tiktok.FeatureOverlayManager.lambda$createScanResultOverlay$10(android.widget.LinearLayout, floating.one.ziro.tiktok.LightToolsAccessibilityService, android.view.View, android.view.MotionEvent):boolean");
    }

    private static LinearLayout buildKeyboardBar(final LightToolsAccessibilityService lightToolsAccessibilityService, final WebView webView) {
        LinearLayout linearLayout = new LinearLayout(lightToolsAccessibilityService);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(17);
        linearLayout.setClickable(true);
        linearLayout.setFocusable(true);
        linearLayout.setBackground(null);
        try {
            int identifier = lightToolsAccessibilityService.getResources().getIdentifier("ic_keyboard", "drawable", lightToolsAccessibilityService.getPackageName());
            if (identifier != 0) {
                ImageView imageView = new ImageView(lightToolsAccessibilityService);
                imageView.setImageResource(identifier);
                imageView.setColorFilter(-1);
                int iDpToPx = dpToPx(lightToolsAccessibilityService, 26);
                LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(iDpToPx, iDpToPx);
                layoutParams.gravity = 16;
                linearLayout.addView(imageView, layoutParams);
            }
        } catch (Throwable th) {
            Log.w(TAG, "Keyboard icon setup failed: " + th.getMessage());
        }
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: floating.one.ziro.tiktok.FeatureOverlayManager$$ExternalSyntheticLambda7
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                FeatureOverlayManager.lambda$buildKeyboardBar$11(lightToolsAccessibilityService, webView, view);
            }
        });
        return linearLayout;
    }

    static /* synthetic */ void lambda$buildKeyboardBar$11(LightToolsAccessibilityService lightToolsAccessibilityService, WebView webView, View view) {
        try {
            Log.i(TAG, "Keyboard button clicked → toggle keyboard panel");
            KeyboardOverlayManager.toggle(lightToolsAccessibilityService, webView);
        } catch (Throwable th) {
            Log.e(TAG, "Keyboard toggle failed", th);
        }
    }

    private static LinearLayout.LayoutParams keyboardBarLp(LightToolsAccessibilityService lightToolsAccessibilityService) {
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, dpToPx(lightToolsAccessibilityService, 44));
        layoutParams.topMargin = dpToPx(lightToolsAccessibilityService, 6);
        return layoutParams;
    }

    private static int dpToPx(Context context, int i) {
        return (int) (i * context.getResources().getDisplayMetrics().density);
    }
}
