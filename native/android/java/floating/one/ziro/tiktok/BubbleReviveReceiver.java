package floating.one.ziro.tiktok;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import androidx.core.app.NotificationCompat;

/* JADX INFO: loaded from: classes.dex */
public class BubbleReviveReceiver extends BroadcastReceiver {
    public static final String ACTION_REVIVE = "floating.one.ziro.tiktok.ACTION_REVIVE_BUBBLE";
    private static final int REQUEST_CODE = 4242;
    private static final String TAG = "BubbleRevive";

    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        if (intent != null) {
            try {
                if (ACTION_REVIVE.equals(intent.getAction())) {
                    Context applicationContext = context.getApplicationContext();
                    Log.i(TAG, "Revive alarm fired");
                    LightToolsAccessibilityService lightToolsAccessibilityService = LightToolsAccessibilityService.getInstance();
                    if (lightToolsAccessibilityService == null) {
                        Log.i(TAG, "Service not connected yet — retry in 15s");
                        scheduleNext(applicationContext, 15000L);
                    } else {
                        lightToolsAccessibilityService.reviveBubbleIfAllowed();
                        scheduleNext(applicationContext, 300000L);
                    }
                }
            } catch (Throwable th) {
                Log.w(TAG, "Revive failed", th);
            }
        }
    }

    public static void scheduleNext(Context context, long j) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(NotificationCompat.CATEGORY_ALARM);
            if (alarmManager == null) {
                return;
            }
            PendingIntent pendingIntent = pendingIntent(context);
            long jCurrentTimeMillis = System.currentTimeMillis() + j;
            if (Build.VERSION.SDK_INT >= 23) {
                alarmManager.setExactAndAllowWhileIdle(0, jCurrentTimeMillis, pendingIntent);
            } else {
                alarmManager.setExact(0, jCurrentTimeMillis, pendingIntent);
            }
            Log.i(TAG, "Next revive alarm in " + j + "ms");
        } catch (Throwable th) {
            Log.w(TAG, "scheduleNext failed", th);
        }
    }

    public static void cancel(Context context) {
        try {
            AlarmManager alarmManager = (AlarmManager) context.getSystemService(NotificationCompat.CATEGORY_ALARM);
            if (alarmManager == null) {
                return;
            }
            alarmManager.cancel(pendingIntent(context));
            Log.i(TAG, "Revive alarm cancelled");
        } catch (Throwable th) {
            Log.w(TAG, "cancel failed", th);
        }
    }

    private static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, (Class<?>) BubbleReviveReceiver.class);
        intent.setAction(ACTION_REVIVE);
        intent.setPackage(context.getPackageName());
        return PendingIntent.getBroadcast(context, REQUEST_CODE, intent, Build.VERSION.SDK_INT >= 23 ? 201326592 : 134217728);
    }
}
