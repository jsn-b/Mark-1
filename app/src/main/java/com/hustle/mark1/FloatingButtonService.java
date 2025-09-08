package com.hustle.mark1;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.util.DisplayMetrics;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import android.provider.Settings;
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

public class FloatingButtonService extends Service {

    private WindowManager mWindowManager;
    private View mFloatingButtonView;
    private WindowManager.LayoutParams params;

    private static final String CHANNEL_ID = "FloatingButtonChannel";
    private static final int NOTIFICATION_ID = 1;
    private static final int CLICK_DRAG_TOLERANCE = 10; // pixels
    private static final long CLICK_TIME_THRESHOLD = 200; // milliseconds
    private MediaProjectionManager mProjectionManager;
    private MediaProjection mMediaProjection;
    private VirtualDisplay mVirtualDisplay;
    private ImageReader mImageReader;


    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        // Check for overlay permission
        if (!canDrawOverlays()) {
            Toast.makeText(this, "Overlay permission not granted", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }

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

        mProjectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);



    }

    private boolean canDrawOverlays() {
        return Settings.canDrawOverlays(this);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupButtonBehavior() {
        ImageButton button = mFloatingButtonView.findViewById(R.id.floating_button);
        if (button == null) {
            Toast.makeText(this, "Button not found in layout", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }

        button.setOnTouchListener(new View.OnTouchListener() {
            private int initialX;
            private int initialY;
            private float initialTouchX;
            private float initialTouchY;
            private long touchStartTime;
            private boolean isDragging = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initialX = params.x;
                        initialY = params.y;
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        touchStartTime = System.currentTimeMillis();
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        int newX = initialX + (int) (event.getRawX() - initialTouchX);
                        int newY = initialY + (int) (event.getRawY() - initialTouchY);

                        // Check if movement exceeds drag tolerance
                        if (Math.abs(event.getRawX() - initialTouchX) > CLICK_DRAG_TOLERANCE ||
                                Math.abs(event.getRawY() - initialTouchY) > CLICK_DRAG_TOLERANCE) {
                            isDragging = true;
                        }

                        // Apply boundary constraints
                        DisplayMetrics displayMetrics = getResources().getDisplayMetrics();
                        int screenWidth = displayMetrics.widthPixels;
                        int screenHeight = displayMetrics.heightPixels;

                        // Assuming button size is around 56dp (standard FAB size)
                        int buttonSize = (int) (56 * displayMetrics.density);

                        newX = Math.max(0, Math.min(newX, screenWidth - buttonSize));
                        newY = Math.max(0, Math.min(newY, screenHeight - buttonSize));

                        params.x = newX;
                        params.y = newY;
                        mWindowManager.updateViewLayout(mFloatingButtonView, params);
                        return true;

                    case MotionEvent.ACTION_UP:
                        long touchDuration = System.currentTimeMillis() - touchStartTime;

                        // Register click only if it's a short tap without significant dragging
                        if (touchDuration < CLICK_TIME_THRESHOLD && !isDragging) {
                            onButtonClicked();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void onButtonClicked() {
        Intent intent = new Intent(getApplicationContext(), ScreenshotPermissionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        // Add your screenshot or other functionality here
        // For example:
        // takeScreenshot();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Check if this command is to start a capture
        if (intent != null && "capture".equals(intent.getAction())) {
            Intent resultData = intent.getParcelableExtra("resultData");
            if (resultData != null) {
                startCapture(resultData);
            }
        } else {
            // This is the original start command
            createNotificationChannel();
            Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                    //... (the rest of your notification code)
                    .build();
            startForeground(NOTIFICATION_ID, notification);
        }
        return START_STICKY;
    }

    private void startCapture(Intent resultData) {
        mMediaProjection = mProjectionManager.getMediaProjection(Activity.RESULT_OK, resultData);

        DisplayMetrics metrics = Resources.getSystem().getDisplayMetrics();
        int density = metrics.densityDpi;
        int flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC;

        mImageReader = ImageReader.newInstance(metrics.widthPixels, metrics.heightPixels, PixelFormat.RGBA_8888, 2);
        mVirtualDisplay = mMediaProjection.createVirtualDisplay("ScreenCapture",
                metrics.widthPixels, metrics.heightPixels, density, flags, mImageReader.getSurface(), null, null);

        mImageReader.setOnImageAvailableListener(reader -> {
            try (Image image = reader.acquireLatestImage()) {
                if (image != null) {
                    Image.Plane[] planes = image.getPlanes();
                    ByteBuffer buffer = planes[0].getBuffer();
                    int pixelStride = planes[0].getPixelStride();
                    int rowStride = planes[0].getRowStride();
                    int rowPadding = rowStride - pixelStride * metrics.widthPixels;

                    Bitmap bitmap = Bitmap.createBitmap(metrics.widthPixels + rowPadding / pixelStride, metrics.heightPixels, Bitmap.Config.ARGB_8888);
                    bitmap.copyPixelsFromBuffer(buffer);

                    // We have the bitmap, now save it
                    saveBitmap(bitmap);

                    // Stop capture after one frame
                    stopCapture();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, null);
    }

    private void saveBitmap(Bitmap bitmap) {
        try {
            // Save to the app's private directory
            File dir = new File(getFilesDir() + "/screenshots");
            if (!dir.exists()) {
                dir.mkdirs();
            }
            String fileName = System.currentTimeMillis() + ".png";
            File file = new File(dir, fileName);

            FileOutputStream fos = new FileOutputStream(file);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
            fos.close();

            // For now, just show a Toast that it's saved.
            // TODO: Start NotesDialogActivity here
            // Start the NotesDialogActivity
            Intent intent = new Intent(this, NotesDialogActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.putExtra("screenshotPath", file.getAbsolutePath());
            startActivity(intent);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void runOnUiThread(Runnable runnable) {
        new android.os.Handler(getMainLooper()).post(runnable);
    }

    private void stopCapture() {
        if (mVirtualDisplay != null) {
            mVirtualDisplay.release();
            mVirtualDisplay = null;
        }
        if (mMediaProjection != null) {
            mMediaProjection.stop();
            mMediaProjection = null;
        }
    }


    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mFloatingButtonView != null && mWindowManager != null) {
            try {
                mWindowManager.removeView(mFloatingButtonView);
            } catch (IllegalArgumentException e) {
                // View was already removed
            }
        }
    }

    private void createNotificationChannel() {
        NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "Floating Button Service Channel",
                NotificationManager.IMPORTANCE_LOW // Changed to LOW to be less intrusive
        );
        serviceChannel.setDescription("Keeps the floating button service running");

        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.createNotificationChannel(serviceChannel);
        }
    }
}