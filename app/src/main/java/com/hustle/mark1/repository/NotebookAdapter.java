package com.hustle.mark1.repository;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.hustle.mark1.R;

public class NotebookAdapter extends ListAdapter<Notebook, NotebookAdapter.NotebookViewHolder> {

    // Constructor for the Adapter
    public NotebookAdapter() {
        super(DIFF_CALLBACK);
    }

    // This DiffUtil helps the RecyclerView figure out what changed in the list,
    // making updates very efficient.
    private static final DiffUtil.ItemCallback<Notebook> DIFF_CALLBACK = new DiffUtil.ItemCallback<Notebook>() {
        @Override
        public boolean areItemsTheSame(@NonNull Notebook oldItem, @NonNull Notebook newItem) {
            return oldItem.id == newItem.id;
        }

        @Override
        public boolean areContentsTheSame(@NonNull Notebook oldItem, @NonNull Notebook newItem) {
            return oldItem.title.equals(newItem.title) &&
                    oldItem.description.equals(newItem.description);
        }
    };

    // Called by RecyclerView when it needs a new ViewHolder to represent an item.
    @NonNull
    @Override
    public NotebookViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.notebook_item, parent, false);
        return new NotebookViewHolder(itemView);
    }

    // Called by RecyclerView to display the data at a specific position.
    // This method updates the contents of the ViewHolder to reflect the item.
    @Override
    public void onBindViewHolder(@NonNull NotebookViewHolder holder, int position) {
        Notebook currentNotebook = getItem(position);
        holder.textViewTitle.setText(currentNotebook.title);
        holder.textViewDescription.setText(currentNotebook.description);
    }

    // Add this method inside NotebookAdapter.java
    public Notebook getNotebookAt(int position) {
        return getItem(position);
    }


    // ...after the onBindViewHolder method
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(Notebook notebook);
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }



    // The ViewHolder describes an item view and metadata about its place within the RecyclerView.
    // It holds the actual views (TextViews, etc.) for a single list item.
    class NotebookViewHolder extends RecyclerView.ViewHolder {
        private final TextView textViewTitle;
        private final TextView textViewDescription;

        public NotebookViewHolder(@NonNull View itemView) {
            super(itemView);
            textViewTitle = itemView.findViewById(R.id.text_view_title);
            textViewDescription = itemView.findViewById(R.id.text_view_description);
            itemView.setOnClickListener(v -> {
                int position = getAdapterPosition();
                if (listener != null && position != RecyclerView.NO_POSITION) {
                    listener.onItemClick(getItem(position));
                }
            });

        }

    }
}