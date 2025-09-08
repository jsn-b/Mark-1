package com.hustle.mark1.repository;

import androidx.room.Dao;
import androidx.room.Insert;

@Dao
public interface PageDao {
    @Insert
    void insert(Page page);


}