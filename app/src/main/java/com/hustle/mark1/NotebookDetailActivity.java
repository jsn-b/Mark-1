package com.hustle.mark1;

import android.Manifest;
import android.content.ContentValues;
import android.content.pm.ActivityInfo;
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
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.hustle.mark1.repository.Notebook;
import com.hustle.mark1.repository.NotebookViewModel;
import com.hustle.mark1.repository.Page;
import com.hustle.mark1.repository.PageAdapter;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NotebookDetailActivity extends AppCompatActivity {
    public static final String EXTRA_NOTEBOOK_ID = "com.example.notetaker.EXTRA_NOTEBOOK_ID";
    private static final int PERMISSION_REQUEST_CODE = 100;

    // UI Elements for Progress Overlay
    private View progressOverlay;
    private ProgressBar horizontalProgressBar;
    private TextView tvProgressStatus;

    private NotebookViewModel viewModel;
    private PageAdapter adapter;
    private int currentNotebookId = -1;
    private List<Page> currentPages = new ArrayList<>();
    private Notebook currentNotebook;

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    // Handler not strictly needed if we use runOnUiThread, but keeping for compatibility
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notebook_detail);

        // 1. Setup Views
        RecyclerView recyclerView = findViewById(R.id.page_recycler_view);
        progressOverlay = findViewById(R.id.progress_overlay);
        horizontalProgressBar = findViewById(R.id.pdf_progress_bar_horizontal);
        tvProgressStatus = findViewById(R.id.tv_progress_status);

        // 2. Setup RecyclerView (Grid Layout)
        adapter = new PageAdapter();
        recyclerView.setAdapter(adapter);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 2));

        // 3. Setup Detail Click Listener
        adapter.setOnItemClickListener(this::showDetailDialog);

        // 4. Load Data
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

        // 5. Setup FAB
        FloatingActionButton fabExportPdf = findViewById(R.id.fab_export_pdf);
        fabExportPdf.setOnClickListener(v -> checkPermissionAndGeneratePdf());

        // 6. Setup Swipe to Delete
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

    private void showDetailDialog(Page page) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_page_detail, null);

        ImageView fullImage = dialogView.findViewById(R.id.detail_image);
        TextView fullText = dialogView.findViewById(R.id.detail_text);

        if (page.screenshotPath != null) {
            // Load higher resolution for detail view (e.g., 1024 width)
            Bitmap b = PageAdapter.decodeSampledBitmapFromFile(page.screenshotPath, 1024, 1024);
            fullImage.setImageBitmap(b);
        }

        if (page.noteText != null && !page.noteText.isEmpty()) {
            fullText.setText(page.noteText);
            fullText.setVisibility(View.VISIBLE);
        } else {
            fullText.setVisibility(View.GONE);
        }

        builder.setView(dialogView);
        builder.setPositiveButton("Close", null);
        builder.show();
    }

    private void checkPermissionAndGeneratePdf() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, PERMISSION_REQUEST_CODE);
        } else {
            generatePdf();
        }
    }

    private void generatePdf() {
        if (currentNotebook == null || currentPages == null || currentPages.isEmpty()) {
            Toast.makeText(this, "No pages to export", Toast.LENGTH_SHORT).show();
            return;
        }

        // 1. Lock Orientation & Show UI
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
        progressOverlay.setVisibility(View.VISIBLE);

        int totalPages = currentPages.size();
        horizontalProgressBar.setMax(totalPages);
        horizontalProgressBar.setProgress(0);
        tvProgressStatus.setText("Starting PDF export...");

        executorService.execute(() -> {
            boolean success = false;
            String finalFilePath = "";
            PdfDocument document = new PdfDocument();

            // A4 Size in PostScript points: 595 x 842
            int pageWidth = 595;
            int pageHeight = 842;
            int margin = 40;
            int contentWidth = pageWidth - (2 * margin);

            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create();
            PdfDocument.Page page = document.startPage(pageInfo);
            Canvas canvas = page.getCanvas();

            TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            Paint linePaint = new Paint();
            linePaint.setColor(Color.LTGRAY);
            linePaint.setStrokeWidth(1);

            int yPos = margin + 20;

            // --- Draw Header ---
            textPaint.setColor(Color.BLACK);
            textPaint.setTextSize(24f);
            textPaint.setFakeBoldText(true);
            canvas.drawText(currentNotebook.title, margin, yPos, textPaint);
            yPos += 30;

            textPaint.setTextSize(14f);
            textPaint.setFakeBoldText(false);
            textPaint.setColor(Color.DKGRAY);
            if(currentNotebook.description != null) {
                canvas.drawText(currentNotebook.description, margin, yPos, textPaint);
                yPos += 40;
            }
            canvas.drawLine(margin, yPos, pageWidth - margin, yPos, linePaint);
            yPos += 20;

            // --- Loop Through Notebook Pages ---
            for (int i = 0; i < totalPages; i++) {
                Page notePage = currentPages.get(i);

                // ** UPDATE PROGRESS BAR **
                int currentProgress = i + 1;
                runOnUiThread(() -> {
                    horizontalProgressBar.setProgress(currentProgress);
                    tvProgressStatus.setText("Processing page " + currentProgress + " of " + totalPages + "...");
                });

                // 1. Process Image
                if (notePage.screenshotPath != null) {
                    File imgFile = new File(notePage.screenshotPath);
                    if (imgFile.exists()) {
                        Bitmap bitmap = BitmapFactory.decodeFile(imgFile.getAbsolutePath());
                        if (bitmap != null) {
                            float scale = (float) contentWidth / bitmap.getWidth();
                            float drawHeight = bitmap.getHeight() * scale;

                            if (yPos + drawHeight > pageHeight - margin) {
                                document.finishPage(page);
                                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1).create();
                                page = document.startPage(pageInfo);
                                canvas = page.getCanvas();
                                yPos = margin;
                            }

                            Rect destRect = new Rect(margin, yPos, margin + contentWidth, (int)(yPos + drawHeight));
                            canvas.drawBitmap(bitmap, null, destRect, null);
                            yPos += drawHeight + 10;
                            bitmap.recycle();
                        }
                    }
                }

                // 2. Process Text with PAGINATION LOGIC
                if (notePage.noteText != null && !notePage.noteText.isEmpty()) {
                    textPaint.setColor(Color.BLACK);
                    textPaint.setTextSize(12f);

                    String remainingText = notePage.noteText;

                    while (remainingText.length() > 0) {
                        StaticLayout layout = StaticLayout.Builder.obtain(
                                        remainingText, 0, remainingText.length(), textPaint, contentWidth)
                                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                .setLineSpacing(0, 1.0f)
                                .setIncludePad(false)
                                .build();

                        float availableHeight = pageHeight - margin - yPos;

                        if (layout.getHeight() <= availableHeight) {
                            canvas.save();
                            canvas.translate(margin, yPos);
                            layout.draw(canvas);
                            canvas.restore();
                            yPos += layout.getHeight() + 20;
                            remainingText = "";
                        } else {
                            int lineIndex = layout.getLineForVertical((int) availableHeight);
                            if (layout.getLineBottom(lineIndex) > availableHeight) {
                                lineIndex = Math.max(0, lineIndex - 1);
                            }

                            if (lineIndex < 0) {
                                document.finishPage(page);
                                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1).create();
                                page = document.startPage(pageInfo);
                                canvas = page.getCanvas();
                                yPos = margin;
                                continue;
                            }

                            int charSplitIndex = layout.getLineEnd(lineIndex);
                            String textForThisPage = remainingText.substring(0, charSplitIndex);

                            StaticLayout pageLayout = StaticLayout.Builder.obtain(
                                            textForThisPage, 0, textForThisPage.length(), textPaint, contentWidth)
                                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                                    .setLineSpacing(0, 1.0f)
                                    .setIncludePad(false)
                                    .build();

                            canvas.save();
                            canvas.translate(margin, yPos);
                            pageLayout.draw(canvas);
                            canvas.restore();

                            remainingText = remainingText.substring(charSplitIndex);

                            document.finishPage(page);
                            pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1).create();
                            page = document.startPage(pageInfo);
                            canvas = page.getCanvas();
                            yPos = margin;
                        }
                    }
                }

                // Separator line
                yPos += 10;
                if (yPos > pageHeight - margin) {
                    document.finishPage(page);
                    pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, document.getPages().size() + 1).create();
                    page = document.startPage(pageInfo);
                    canvas = page.getCanvas();
                    yPos = margin;
                } else {
                    canvas.drawLine(margin, yPos, pageWidth - margin, yPos, linePaint);
                    yPos += 20;
                }
            }

            document.finishPage(page);

            // --- Save File ---
            ContentValues values = new ContentValues();
            String fileName = "Notebook_" + currentNotebook.title.replaceAll("[^a-zA-Z0-9]", "_") + "_" + System.currentTimeMillis() + ".pdf";
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);

            Uri uri = getContentResolver().insert(MediaStore.Files.getContentUri("external"), values);
            if (uri != null) {
                try (OutputStream outputStream = getContentResolver().openOutputStream(uri)) {
                    document.writeTo(outputStream);
                    success = true;
                    finalFilePath = "/Downloads/" + fileName;
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            document.close();

            // --- Final UI Update ---
            boolean finalSuccess = success;
            String resultPath = finalFilePath;

            runOnUiThread(() -> {
                // 1. Hide Overlay
                progressOverlay.setVisibility(View.GONE);

                // 2. Unlock Orientation
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);

                // 3. Show Result
                if (finalSuccess) {
                    Toast.makeText(NotebookDetailActivity.this, "PDF Saved: " + resultPath, Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(NotebookDetailActivity.this, "PDF Generation Failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                generatePdf();
            } else {
                Toast.makeText(this, "Permission Required to Save PDF", Toast.LENGTH_SHORT).show();
            }
        }
    }
}