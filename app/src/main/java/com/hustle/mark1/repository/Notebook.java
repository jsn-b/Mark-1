package com.hustle.mark1.repository;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

// @Entity tells Room that this class represents a table in the database.
@Entity(tableName = "notebooks")
public class Notebook {

    // @PrimaryKey marks 'id' as the table's primary key.
    // autoGenerate = true tells Room to automatically assign an ID to each new notebook.
    @PrimaryKey(autoGenerate = true)
    public int id;

    // @ColumnInfo specifies the name of the column in the table.
    @ColumnInfo(name = "title")
    public String title;

    @ColumnInfo(name = "description")
    public String description;

    // A constructor that Room will use to create Notebook objects from database data.
    public Notebook(String title, String description) {
        this.title = title;
        this.description = description;
    }
}