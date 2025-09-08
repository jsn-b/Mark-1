package com.hustle.mark1;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.view.Menu;
import android.widget.CompoundButton;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.SwitchCompat;
import com.hustle.mark1.repository.NotebookAdapter;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.hustle.mark1.repository.Notebook;
import com.hustle.mark1.repository.NotebookViewModel;

public class MainActivity extends AppCompatActivity {

    private NotebookViewModel mNotebookViewModel;
    private SwitchCompat serviceSwitch;
    public static final String PREFS_NAME = "NoteTakerPrefs";
    public static final String SWITCH_STATE_KEY = "SwitchState";

    private ActivityResultLauncher<Intent> overlayPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        // 1. Set up RecyclerView
        RecyclerView recyclerView = findViewById(R.id.notebook_recycler_view);
        final NotebookAdapter adapter = new NotebookAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // 2. Get a reference to the ViewModel
        mNotebookViewModel = new ViewModelProvider(this).get(NotebookViewModel.class);

        // 3. Observe the LiveData from the ViewModel
        // This is where the magic happens! The UI will automatically update
        // whenever the data in the database changes.
        mNotebookViewModel.getAllNotebooks().observe(this, notebooks -> {
            // Update the cached copy of the words in the adapter.
            adapter.submitList(notebooks);
        });

        // 4. Set up the "Add Notebook" FAB
        FloatingActionButton fab = findViewById(R.id.fab_add_notebook);
        fab.setOnClickListener(view -> showAddNotebookDialog());

        overlayPermissionLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (Settings.canDrawOverlays(this)) {
                // Permission granted, start the service
                startFloatingButtonService();
            } else {
                // Permission denied, update the switch state
                serviceSwitch.setChecked(false);
            }
        });


    }

    // Add this new method to MainActivity.java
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
                // If switch is turned ON, check for permission
                checkOverlayPermission();
            } else {
                // If switch is turned OFF, stop the service
                Intent serviceIntent = new Intent(this, FloatingButtonService.class);
                stopService(serviceIntent);
            }
        });
        return true;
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

    private void checkOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            // If permission is not granted, request it.
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            overlayPermissionLauncher.launch(intent);
        } else {
            // Permission is already granted, start the service.
            startFloatingButtonService();
        }
    }

    private void startFloatingButtonService() {
        Intent serviceIntent = new Intent(this, FloatingButtonService.class);
        startService(serviceIntent);
    }

}