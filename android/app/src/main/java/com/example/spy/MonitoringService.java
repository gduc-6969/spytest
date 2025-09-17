package com.example.spy;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;
import io.flutter.plugin.common.MethodChannel;
import java.util.HashMap;
import java.util.Map;

public class MonitoringService extends Service {
    private static final String CHANNEL_ID = "SMS_CALL_MONITORING";
    private static final int NOTIFICATION_ID = 1;
    private static MainActivity mainActivity;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            
            if ("SMS_RECEIVED".equals(action)) {
                HashMap<String, Object> smsData = (HashMap<String, Object>) intent.getSerializableExtra("smsData");
                if (smsData != null && mainActivity != null) {
                    mainActivity.sendSmsToFlutter(smsData);
                }
            } else if ("CALL_RECEIVED".equals(action)) {
                HashMap<String, Object> callData = (HashMap<String, Object>) intent.getSerializableExtra("callData");
                if (callData != null && mainActivity != null) {
                    mainActivity.sendCallToFlutter(callData);
                }
            }
        }
        
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // No longer using foreground service
    }

    public static void setMainActivity(MainActivity activity) {
        mainActivity = activity;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "SMS Call Monitoring Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            serviceChannel.setDescription("Monitoring SMS and calls in background");
            
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(serviceChannel);
            }
        }
    }

    private Notification createNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("SMS Call Monitor")
                .setContentText("Monitoring SMS and calls in background")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();
    }
}