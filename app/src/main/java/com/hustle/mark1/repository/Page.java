package com.hustle.mark1.repository;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.PrimaryKey;

@Entity(tableName = "pages",
        foreignKeys = @ForeignKey(entity = Notebook.class,
                parentColumns = "id",
                childColumns = "notebookId",
                onDelete = ForeignKey.CASCADE))
public class Page {
    @PrimaryKey(autoGenerate = true)
    public int id;

    public String noteText;
    public String screenshotPath;
    public int notebookId; // This links the page to a notebook

    public Page(String noteText, String screenshotPath, int notebookId) {
        this.noteText = noteText;
        this.screenshotPath = screenshotPath;
        this.notebookId = notebookId;
    }
}