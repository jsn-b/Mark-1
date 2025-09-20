package com.hustle.mark1.repository;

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

public class PageAdapter extends ListAdapter<Page, PageAdapter.PageViewHolder> {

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
            return oldItem.noteText.equals(newItem.noteText) &&
                    oldItem.screenshotPath.equals(newItem.screenshotPath);
        }
    };

    @NonNull
    @Override
    public PageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.page_item, parent, false);
        return new PageViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull PageViewHolder holder, int position) {
        Page currentPage = getItem(position);
        holder.noteTextView.setText(currentPage.noteText);
        // Load the bitmap from the file path
        holder.screenshotImageView.setImageBitmap(BitmapFactory.decodeFile(currentPage.screenshotPath));
    }

    class PageViewHolder extends RecyclerView.ViewHolder {
        private final ImageView screenshotImageView;
        private final TextView noteTextView;

        public PageViewHolder(@NonNull View itemView) {
            super(itemView);
            screenshotImageView = itemView.findViewById(R.id.screenshot_image_view);
            noteTextView = itemView.findViewById(R.id.note_text_view);
        }
    }

    // Add this method inside PageAdapter.java
    public Page getPageAt(int position) {
        return getItem(position);
    }

}