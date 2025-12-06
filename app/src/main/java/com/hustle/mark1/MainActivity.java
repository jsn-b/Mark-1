package com.hustle.mark1;

import android.content.Intent;
import android.content.SharedPreferences;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.hustle.mark1.repository.Notebook;
import com.hustle.mark1.repository.NotebookAdapter;
import com.hustle.mark1.repository.NotebookViewModel;

public class MainActivity extends AppCompatActivity {

    private NotebookViewModel mNotebookViewModel;
    private SwitchCompat serviceSwitch;
    public static final String PREFS_NAME = "NoteTakerPrefs";
    public static final String SWITCH_STATE_KEY = "SwitchState";

    private ActivityResultLauncher<Intent> overlayPermissionLauncher;
    private ActivityResultLauncher<Intent> screenCaptureLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // This launcher gets the result from the screen capture permission dialog.
        screenCaptureLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        // Permission granted. Start the service with the permission data.
                        Intent serviceIntent = new Intent(this, FloatingButtonService.class);
                        serviceIntent.putExtra("resultData", result.getData());
                        startService(serviceIntent);
                    } else {
                        // Permission denied.
                        Toast.makeText(this, "Screen Capture permission denied.", Toast.LENGTH_SHORT).show();
                        if (serviceSwitch != null) {
                            serviceSwitch.setChecked(false); // Turn the switch off
                        }
                    }
                });

        // This launcher handles the result from the overlay permission screen.
        overlayPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (Settings.canDrawOverlays(this)) {
                        // Overlay permission granted, now ask for screen capture.
                        requestScreenCapturePermission();
                    } else {
                        Toast.makeText(this, "Draw Over Other Apps permission denied.", Toast.LENGTH_SHORT).show();
                        if (serviceSwitch != null) {
                            serviceSwitch.setChecked(false);
                        }
                    }
                });

        // 1. Set up RecyclerView
        RecyclerView recyclerView = findViewById(R.id.notebook_recycler_view);
        final NotebookAdapter adapter = new NotebookAdapter();
        adapter.setOnItemClickListener(notebook -> {
            Intent intent = new Intent(MainActivity.this, NotebookDetailActivity.class);
            intent.putExtra(NotebookDetailActivity.EXTRA_NOTEBOOK_ID, notebook.id);
            startActivity(intent);
        });
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // Swipe-to-Delete logic
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // 1. Capture the position and the item
                int position = viewHolder.getAdapterPosition();
                Notebook notebookToDelete = adapter.getNotebookAt(position);

                // 2. Create the Confirmation Dialog
                new androidx.appcompat.app.AlertDialog.Builder(MainActivity.this)
                        .setTitle("Delete Notebook")
                        .setMessage("Are you sure you want to delete this notebook?")
                        .setPositiveButton("Delete", (dialog, which) -> {
                            // CONFIRMED: Actually delete from database
                            mNotebookViewModel.delete(notebookToDelete);
                            Toast.makeText(MainActivity.this, "Notebook deleted", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", (dialog, which) -> {
                            // CANCELED: Important! We must notify the adapter to redraw the item
                            // This makes the item "snap back" into the list
                            adapter.notifyItemChanged(position);
                        })
                        // Handle the case where the user taps outside the dialog
                        .setOnCancelListener(dialog -> {
                            adapter.notifyItemChanged(position);
                        })
                        .show();
            }
        }).attachToRecyclerView(recyclerView);

        // 2. Get a reference to the ViewModel
        mNotebookViewModel = new ViewModelProvider(this).get(NotebookViewModel.class);

        // 3. Observe the LiveData from the ViewModel
        mNotebookViewModel.getAllNotebooks().observe(this, adapter::submitList);

        // 4. Set up the "Add Notebook" FAB
        FloatingActionButton fab = findViewById(R.id.fab_add_notebook);
        fab.setOnClickListener(view -> showAddNotebookDialog());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        serviceSwitch = menu.findItem(R.id.action_toggle_service).getActionView().findViewById(R.id.service_switch);

        // Load the saved state of the switch
        SharedPreferences settings = getSharedPreferences(PREFS_NAME, 0);
        boolean switchState = settings.getBoolean(SWITCH_STATE_KEY, false);
        serviceSwitch.setChecked(switchState);

        serviceSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            // Save the new state
            SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, 0).edit();
            editor.putBoolean(SWITCH_STATE_KEY, isChecked);
            editor.apply();

            if (isChecked) {
                // When turning ON, start the full permission flow.
                checkOverlayAndAskForCapturePermission();
            } else {
                // When turning OFF, just stop the service.
                stopService(new Intent(this, FloatingButtonService.class));
            }
        });
        return true;
    }

    private void checkOverlayAndAskForCapturePermission() {
        if (!Settings.canDrawOverlays(this)) {
            // Ask for overlay permission first
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            overlayPermissionLauncher.launch(intent);
        } else {
            // Overlay permission is already granted, so ask for screen capture
            requestScreenCapturePermission();
        }
    }

    private void requestScreenCapturePermission() {
        MediaProjectionManager mediaProjectionManager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        screenCaptureLauncher.launch(mediaProjectionManager.createScreenCaptureIntent());
    }

    private void showAddNotebookDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_notebook, null);
        builder.setView(dialogView);

        final EditText titleEditText = dialogView.findViewById(R.id.edit_text_title);
        final EditText descEditText = dialogView.findViewById(R.id.edit_text_description);

        builder.setTitle("New Notebook");
        builder.setPositiveButton("Save", (dialog, which) -> {
            String title = titleEditText.getText().toString().trim();
            String description = descEditText.getText().toString().trim();

            if (!title.isEmpty()) {
                Notebook notebook = new Notebook(title, description);
                mNotebookViewModel.insert(notebook);
            }
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }
}