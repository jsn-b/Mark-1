package com.hustle.mark1;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.hustle.mark1.repository.Notebook;
import com.hustle.mark1.repository.NotebookViewModel;
import com.hustle.mark1.repository.Page;
import com.hustle.mark1.repository.PageAdapter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotebookDetailActivity extends AppCompatActivity {
    public static final String EXTRA_NOTEBOOK_ID = "com.example.notetaker.EXTRA_NOTEBOOK_ID";
    private static final int PERMISSION_REQUEST_CODE = 100;

    private NotebookViewModel viewModel;
    private PageAdapter adapter;
    private int currentNotebookId = -1;
    private List<Page> currentPages = new ArrayList<>();
    private Notebook currentNotebook;
    private ProgressBar progressBar;
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notebook_detail);

        progressBar = findViewById(R.id.pdf_progress_bar);

        // 1. Setup RecyclerView
        RecyclerView recyclerView = findViewById(R.id.page_recycler_view);
        adapter = new PageAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        // 2. Get data and setup ViewModel
        currentNotebookId = getIntent().getIntExtra(EXTRA_NOTEBOOK_ID, -1);
        viewModel = new ViewModelProvider(this).get(NotebookViewModel.class);

        if (currentNotebookId != -1) {
            viewModel.getPagesForNotebook(currentNotebookId).observe(this, pages -> {
                currentPages = pages;
                adapter.submitList(pages);
            });
            viewModel.getNotebookById(currentNotebookId).observe(this, notebook -> {
                if (notebook != null) {
                    currentNotebook = notebook;
                    if (getSupportActionBar() != null) {
                        getSupportActionBar().setTitle(currentNotebook.title);
                    }
                }
            });
        }

        // 3. Setup FAB for PDF Export
        FloatingActionButton fabExportPdf = findViewById(R.id.fab_export_pdf);
        fabExportPdf.setOnClickListener(v -> checkPermissionAndGeneratePdf());

        // 4. Setup Swipe-to-Delete
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                Page pageToDelete = adapter.getPageAt(viewHolder.getAdapterPosition());
                viewModel.delete(pageToDelete);
                Toast.makeText(NotebookDetailActivity.this, "Page deleted", Toast.LENGTH_SHORT).show();
            }
        }).attachToRecyclerView(recyclerView);
    }

    private void checkPermissionAndGeneratePdf() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    PERMISSION_REQUEST_CODE);
        } else {
            generatePdf();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                generatePdf();
            } else {
                Toast.makeText(this, "Storage permission denied. Cannot generate PDF.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void generatePdf() {
        if (currentNotebook == null || currentPages == null || currentPages.isEmpty()) {
            Toast.makeText(this, "No pages to export.", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        // Run the entire PDF generation on a background thread
        executorService.execute(() -> {
            boolean success = false;
            String finalFilePath = "";

            PdfDocument document = new PdfDocument();
            int pageHeight = 1120;
            int pageWidth = 792;
            int margin = 50;

            // --- Cover Page ---
            // This entire block runs in the background
            PdfDocument.PageInfo pageInfoCover = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
            PdfDocument.Page pageCover = document.startPage(pageInfoCover);
            Canvas canvasCover = pageCover.getCanvas();
            TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            canvasCover.drawColor(Color.WHITE);
            textPaint.setColor(Color.BLACK);
            textPaint.setTextSize(36f);
            textPaint.setTextAlign(Paint.Align.CENTER);
            int titleY = pageHeight / 3;
            canvasCover.drawText(currentNotebook.title, pageWidth / 2f, titleY, textPaint);
            textPaint.setTextSize(20f);
            int descY = titleY + 60;
            StaticLayout descLayout = StaticLayout.Builder.obtain(currentNotebook.description, 0, currentNotebook.description.length(), textPaint, pageWidth - 2 * margin)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).build();
            canvasCover.save();
            canvasCover.translate(margin, descY);
            descLayout.draw(canvasCover);
            canvasCover.restore();
            document.finishPage(pageCover);

            // --- Content Pages ---
            // The loop now runs correctly in the background
            for (int i = 0; i < currentPages.size(); i++) {
                Page pageData = currentPages.get(i);
                PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, i + 2).create();
                PdfDocument.Page pdfPage = document.startPage(pageInfo);
                Canvas canvas = pdfPage.getCanvas();
                textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);

                // Corrected variable names: screenshotPath and noteText
                if (pageData.screenshotPath != null && !pageData.screenshotPath.isEmpty()) {
                    File imgFile = new File(pageData.screenshotPath);
                    if (imgFile.exists()) {
                        BitmapFactory.Options options = new BitmapFactory.Options();
                        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
                        Bitmap originalBitmap = BitmapFactory.decodeFile(imgFile.getAbsolutePath(), options);

                        if (originalBitmap != null) {
                            pageWidth = pdfPage.getCanvas().getWidth();
                            pageHeight = pdfPage.getCanvas().getHeight();
                            float bitmapWidth = originalBitmap.getWidth();
                            float bitmapHeight = originalBitmap.getHeight();
                            float scale = Math.min((pageWidth - 80) / bitmapWidth, (pageHeight - 80) / bitmapHeight);
                            float scaledWidth = bitmapWidth * scale;
                            float scaledHeight = bitmapHeight * scale;
                            float left = (pageWidth - scaledWidth) / 2;
                            float top = 40; // Margin from top

                            canvas.drawBitmap(originalBitmap, null,
                                    new Rect((int) left, (int) top, (int) (left + scaledWidth), (int) (top + scaledHeight)),
                                    null);

                            // Draw note text below the image
                            if (pageData.noteText != null && !pageData.noteText.isEmpty()) {
                                textPaint.setTextSize(12f);
                                textPaint.setColor(android.graphics.Color.BLACK);
                                StaticLayout noteLayout = StaticLayout.Builder.obtain(pageData.noteText, 0, pageData.noteText.length(), textPaint, (int) pageWidth - 80).build();
                                canvas.save();
                                canvas.translate(40, top + scaledHeight + 20); // Position below image
                                noteLayout.draw(canvas);
                                canvas.restore();
                            }
                            originalBitmap.recycle();
                        }
                    }
                }
                document.finishPage(pdfPage);
            }
            // Save PDF
            ContentValues values = new ContentValues();
            String fileName = currentNotebook.title.replaceAll("[^a-zA-Z0-9.-]", "_") + ".pdf";

            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            // Save to the Downloads folder, which is standard for user-generated documents.
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

            Uri uri = getContentResolver().insert(MediaStore.Files.getContentUri("external"), values);

            if (uri != null) {
                finalFilePath = "/Downloads/" + fileName; // For display purposes in the Toast
                try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
                    document.writeTo(outputStream);
                    success = true;
                } catch (IOException e) {
                    Log.e("PDF_Error", "Error writing PDF file", e);
                    success = false;
                }
            }

            document.close(); // Close the document whether it succeeded or failed
            // --- END OF NEW SAVE LOGIC ---


            // Post the result back to the main thread to update the UI
            final boolean finalSuccess = success;
            final String resultPath = finalFilePath;
            handler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (finalSuccess) {
                    Toast.makeText(NotebookDetailActivity.this, "PDF saved to: " + resultPath, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(NotebookDetailActivity.this, "Error generating PDF.", Toast.LENGTH_LONG).show();
                }
            });
        });
    }
}