package com.hustle.mark1.repository;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface PageDao {
    @Insert
    void insert(Page page);
    // Add this method to PageDao.java
    @Query("SELECT * FROM pages WHERE notebookId = :notebookId ORDER BY id ASC")
    LiveData<List<Page>> getPagesForNotebook(int notebookId);

    // Add this method to PageDao.java
    @Delete
    void delete(Page page);
}