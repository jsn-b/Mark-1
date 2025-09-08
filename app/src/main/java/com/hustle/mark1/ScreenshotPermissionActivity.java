package com.hustle.mark1;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class ScreenshotPermissionActivity extends AppCompatActivity {

    private static final int REQUEST_MEDIA_PROJECTION = 1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MediaProjectionManager mediaProjectionManager =
                (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);

        // The user granted permission. Pass the result data to the service.
        // Close this transparent activity
        ActivityResultLauncher<Intent> screenCaptureLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        // The user granted permission. Pass the result data to the service.
                        Intent serviceIntent = new Intent(this, FloatingButtonService.class);
                        serviceIntent.setAction("capture");
                        serviceIntent.putExtra("resultData", result.getData());
                        startService(serviceIntent);
                    }
                    finish(); // Close this transparent activity
                });

        // Launch the system permission dialog
        screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent());
    }
}