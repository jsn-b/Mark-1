package com.hustle.mark1;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View; // Import View
import android.widget.ArrayAdapter;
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

import java.util.ArrayList;
import java.util.List;

public class NotesDialogActivity extends AppCompatActivity {

    private NotebookViewModel mNotebookViewModel;
    private List<Notebook> allNotebooks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Inflate the view explicitly so we can reference its children
        View dialogView = getLayoutInflater().inflate(R.layout.activity_notes_dialog, null);

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setView(dialogView); // Set the inflated view
        builder.setTitle("Mark1 Notes Wizard").setCancelable(false);

        builder.setPositiveButton("Save", (dialog, which) -> { /* Will be overridden */ });
        builder.setNegativeButton("Cancel", (dialog, which) -> finish());

        AlertDialog dialog = builder.create();
        dialog.show();

        // 2. Find views using 'dialogView', NOT 'dialog'
        // This ensures we are targeting the exact layout we inflated
        ImageView preview = dialogView.findViewById(R.id.image_preview);
        Spinner spinner = dialogView.findViewById(R.id.notebook_spinner);
        EditText noteEditText = dialogView.findViewById(R.id.edit_text_note);

        String screenshotPath = getIntent().getStringExtra("screenshotPath");

        if (screenshotPath != null) {
            // 3. Use the helper method to scale the image down effectively
            // 600 and 400 are target pixel dimensions roughly matching your 250dp height on tablet
            Bitmap scaledBitmap = getScaledBitmap(screenshotPath, 600, 400);
            preview.setImageBitmap(scaledBitmap);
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

    /**
     * Helper method to load a Bitmap scaled down to specific dimensions.
     * This prevents "cut" images and OutOfMemory errors.
     */
    private Bitmap getScaledBitmap(String path, int reqWidth, int reqHeight) {
        // First decode with inJustDecodeBounds=true to check dimensions
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);

        // Calculate inSampleSize
        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);

        // Decode bitmap with inSampleSize set
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(path, options);
    }

    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        // Raw height and width of image
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            // Calculate the largest inSampleSize value that is a power of 2 and keeps both
            // height and width larger than the requested height and width.
            while ((halfHeight / inSampleSize) >= reqHeight
                    && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
}