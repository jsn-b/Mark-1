package com.hustle.mark1;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

public class FloatingButtonService extends Service {

    private WindowManager mWindowManager;
    private View mFloatingButtonView;
    private WindowManager.LayoutParams params;

    private static final String CHANNEL_ID = "FloatingButtonChannel";
    private static final int NOTIFICATION_ID = 1;

    // A long-lived session for screen capturing, initialized once.
    private MediaProjection mMediaProjection;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // Inflate the floating button layout
        mFloatingButtonView = LayoutInflater.from(this).inflate(R.layout.floating_button_layout, null);
        mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);

        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 0;
        params.y = 100;

        mWindowManager.addView(mFloatingButtonView, params);
        setupButtonBehavior();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // STEP 1: Immediately start the service in the foreground.
        // This is the crucial change to fix the crash.
        createNotificationChannel();
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Note Taker Active")
                .setContentText("Floating button is ready to capture notes.")
                .setSmallIcon(R.drawable.ic_camera)
                .build();
        startForeground(NOTIFICATION_ID, notification);

        // STEP 2: Now that the service is a valid foreground service,
        // get the screen capture permission data from the intent.
        if (mMediaProjection == null) {
            Intent resultData = intent.getParcelableExtra("resultData");
            if (resultData != null) {
                MediaProjectionManager projectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
                mMediaProjection = projectionManager.getMediaProjection(Activity.RESULT_OK, resultData);
            }
        }

        // STEP 3: If we still couldn't get permission, stop the service.
        if (mMediaProjection == null) {
            Toast.makeText(this, "Failed to start screen capture session.", Toast.LENGTH_SHORT).show();
            stopSelf();
            return START_NOT_STICKY;
        }

        return START_STICKY;
    }

   @SuppressLint("ClickableViewAccessibility")
    private void setupButtonBehavior() {
        ImageButton button = mFloatingButtonView.findViewById(R.id.floating_button);
        button.setOnTouchListener(new View.OnTouchListener() {
            private int initialX, initialY;
            private float initialTouchX, initialTouchY;
            private long touchStartTime;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        touchStartTime = System.currentTimeMillis();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        params.x = initialX + (int) (event.getRawX() - initialTouchX);
                        params.y = initialY + (int) (event.getRawY() - initialTouchY);
                        mWindowManager.updateViewLayout(mFloatingButtonView, params);
                        return true;

                    case MotionEvent.ACTION_UP:
                        long touchDuration = System.currentTimeMillis() - touchStartTime;
                        float deltaX = Math.abs(event.getRawX() - initialTouchX);
                        float deltaY = Math.abs(event.getRawY() - initialTouchY);

                        // A click is a short touch without significant movement.
                        if (touchDuration < 500 && deltaX < 20 && deltaY < 20) {
                            captureScreenshot();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void captureScreenshot() {
        if (mMediaProjection == null) {
            Toast.makeText(this, "Capture session not ready.", Toast.LENGTH_SHORT).show();
            return;
        }

        DisplayMetrics metrics = Resources.getSystem().getDisplayMetrics();
        ImageReader imageReader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2);
        VirtualDisplay virtualDisplay = mMediaProjection.createVirtualDisplay("ScreenCapture",
                metrics.widthPixels, metrics.heightPixels, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, null);

        // Use a Handler to ensure we capture the screen after it's fully rendered.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try (Image image = imageReader.acquireLatestImage()) {
                if (image != null) {
                    Image.Plane[] planes = image.getPlanes();
                    ByteBuffer buffer = planes[0].getBuffer();
                    int pixelStride = planes[0].getPixelStride();
                    int rowStride = planes[0].getRowStride();
                    int rowPadding = rowStride - pixelStride * metrics.widthPixels;

                    Bitmap bitmap = Bitmap.createBitmap(metrics.widthPixels + rowPadding / pixelStride, metrics.heightPixels, Bitmap.Config.ARGB_8888);
                    bitmap.copyPixelsFromBuffer(buffer);

                    saveBitmap(bitmap);
                }
            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                if (virtualDisplay != null) virtualDisplay.release();
                if (imageReader != null) imageReader.close();
            }
        }, 100); // 100ms delay to ensure capture is clean
    }

    private void saveBitmap(Bitmap bitmap) {
        try {
            File dir = new File(getFilesDir(), "screenshots");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            File file = new File(dir, System.currentTimeMillis() + ".png");

            try (FileOutputStream fos = new FileOutputStream(file)) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            }

            // Start the NotesDialogActivity
            Intent intent = new Intent(this, NotesDialogActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("screenshotPath", file.getAbsolutePath());
            startActivity(intent);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // When the service is destroyed, stop the projection and remove the button.
        if (mMediaProjection != null) {
            mMediaProjection.stop();
            mMediaProjection = null;
        }
        if (mFloatingButtonView != null) {
            mWindowManager.removeView(mFloatingButtonView);
        }
    }

    private void createNotificationChannel() {
        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "Floating Button Service Channel",
                NotificationManager.IMPORTANCE_DEFAULT
        );
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(serviceChannel);
    }
}