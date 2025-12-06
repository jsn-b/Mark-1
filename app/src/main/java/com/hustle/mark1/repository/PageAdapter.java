package com.hustle.mark1.repository;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.hustle.mark1.R;

import java.io.File;

public class PageAdapter extends ListAdapter<Page, PageAdapter.PageViewHolder> {

    // 1. Define the Listener Interface for Clicks
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(Page page);
    }

    // Method to set the listener from the Activity
    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public PageAdapter() {
        super(DIFF_CALLBACK);
    }

    private static final DiffUtil.ItemCallback<Page> DIFF_CALLBACK = new DiffUtil.ItemCallback<Page>() {
        @Override
        public boolean areItemsTheSame(@NonNull Page oldItem, @NonNull Page newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull Page oldItem, @NonNull Page newItem) {
            // Check if content matches (handle nulls if necessary, but DB usually keeps them non-null)
            return (oldItem.noteText != null && oldItem.noteText.equals(newItem.noteText)) &&
                    (oldItem.screenshotPath != null && oldItem.screenshotPath.equals(newItem.screenshotPath));
        }
    };

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // INFLATE THE NEW GRID LAYOUT HERE
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_page_grid, parent, false);
        return new PageViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
        Page currentPage = getItem(position);

        // Bind Text: Show snippet or hide if empty
        if (currentPage.noteText != null && !currentPage.noteText.isEmpty()) {
            holder.textViewNote.setText(currentPage.noteText);
            holder.textViewNote.setVisibility(View.VISIBLE);
        } else {
            holder.textViewNote.setVisibility(View.GONE);
        }

        // Bind Image: Load efficiently!
        if (currentPage.screenshotPath != null) {
            File imgFile = new File(currentPage.screenshotPath);
            if (imgFile.exists()) {
                // Resize to ~300x300px for the grid thumbnail.
                // This makes scrolling smooth and prevents OutOfMemory errors.
                Bitmap bitmap = decodeSampledBitmapFromFile(imgFile.getAbsolutePath(), 300, 300);
                holder.imageViewScreenshot.setImageBitmap(bitmap);
            } else {
                // Fallback icon if file is missing
                holder.imageViewScreenshot.setImageResource(android.R.drawable.ic_menu_report_image);
            }
        }
    }

    public Page getPageAt(int position) {
        return getItem(position);
    }

    // --- ViewHolder Inner Class ---
    class PageViewHolder extends RecyclerView.ViewHolder {
        final TextView textViewNote;
        final ImageView imageViewScreenshot;

        public PageViewHolder(View itemView) {
            super(itemView);
            // Match these IDs with your res/layout/item_page_grid.xml
            textViewNote = itemView.findViewById(R.id.tv_page_note);
            imageViewScreenshot = itemView.findViewById(R.id.iv_page_screenshot);

            // Set the click listener on the whole card
            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (listener != null && position != RecyclerView.NO_POSITION) {
                    listener.onItemClick(getItem(position));
                }
            });
        }
    }

    // --- Static Helper Methods for Efficient Image Loading ---

    // 1. Main method to decode a file into a scaled Bitmap
    public static Bitmap decodeSampledBitmapFromFile(String path, int reqWidth, int reqHeight) {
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

    // 2. Math logic to find the power of 2 reduction
    public static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        // Raw height and width of image
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;

            // Calculate the largest inSampleSize value that is a power of 2 and keeps both
            // height and width larger than the requested height and width.
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }
}