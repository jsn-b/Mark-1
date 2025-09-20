package com.hustle.mark1.repository;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import java.util.List;

// @Dao tells Room that this is a Data Access Object interface.
@Dao
public interface NotebookDAO {

    // The @Insert annotation is for adding data to the database.
    // Room will generate all the necessary code to insert a Notebook object.
    @Insert
    void insert(Notebook notebook);

    // The @Delete annotation is for deleting data.
    @Delete
    void delete(Notebook notebook);

    // Add this method to NotebookDao.java
    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    LiveData<Notebook> getNotebookById(int notebookId);

    // The @Query annotation lets us write our own custom SQL to read data.
    // This query says: "SELECT all columns FROM the 'notebooks' table
    // and ORDER them by ID in descending order (newest first)."
    @Query("SELECT * FROM notebooks ORDER BY id DESC")
    LiveData<List<Notebook>> getAllNotebooks(); // <-- This is special!
}