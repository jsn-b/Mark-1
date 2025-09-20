package com.hustle.mark1;

import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.hustle.mark1.repository.Notebook;
import com.hustle.mark1.repository.NotebookViewModel;
import com.hustle.mark1.repository.Page;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class NotesDialogActivity extends AppCompatActivity {

    private NotebookViewModel mNotebookViewModel;
    private List<Notebook> allNotebooks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // We use an AlertDialog to get the standard dialog buttons
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(getLayoutInflater().inflate(R.layout.activity_notes_dialog, null));
        builder.setTitle("Mark1 Notes Wizard").setCancelable(false);

        builder.setPositiveButton("Save", (dialog, which) -> { /* Will be overridden */ });
        builder.setNegativeButton("Cancel", (dialog, which) -> finish());

        AlertDialog dialog = builder.create();
        dialog.show();

        // Setup the views inside the dialog
        ImageView preview = dialog.findViewById(R.id.image_preview);
        Spinner spinner = dialog.findViewById(R.id.notebook_spinner);
        EditText noteEditText = dialog.findViewById(R.id.edit_text_note);

        String screenshotPath = getIntent().getStringExtra("screenshotPath");
        if (screenshotPath != null) {
            preview.setImageBitmap(BitmapFactory.decodeFile(screenshotPath));
        }

        mNotebookViewModel = new ViewModelProvider(this).get(NotebookViewModel.class);
        mNotebookViewModel.getAllNotebooks().observe(this, notebooks -> {
            allNotebooks = notebooks;
            List<String> titles = new ArrayList<>();
            for (Notebook n : notebooks) {
                titles.add(n.title);
            }
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, titles);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinner.setAdapter(adapter);
        });

        // Override the save button's click listener
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (spinner.getSelectedItem() != null) {
                String noteText = noteEditText.getText().toString().trim();
                int selectedNotebookIndex = spinner.getSelectedItemPosition();
                int notebookId = allNotebooks.get(selectedNotebookIndex).id;

                Page newPage = new Page(noteText, screenshotPath, notebookId);
                mNotebookViewModel.insert(newPage);
                finish();
            } else {
                Toast.makeText(this, "Please create a notebook first.", Toast.LENGTH_SHORT).show();
            }
        });
    }
}