package com.hustle.mark1.repository;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

// @Database annotation marks this class as the main Room database.
// 'entities' lists all the table classes (we only have Notebook for now).
// 'version' is for database schema migrations. We start at 1.
@Database(entities = {Notebook.class, Page.class}, version = 2)
public abstract class AppDatabase extends RoomDatabase {

    // This abstract method will be implemented by Room to give us our DAO.
    public abstract NotebookDAO notebookDao();
    public abstract PageDao pageDao();

    // 'volatile' means that writes to this field are immediately visible to other threads.
    private static volatile AppDatabase INSTANCE;

    // Add this inside the AppDatabase class, below the INSTANCE variable.
    private static final int NUMBER_OF_THREADS = 4;
    static final java.util.concurrent.ExecutorService databaseWriteExecutor =
            java.util.concurrent.Executors.newFixedThreadPool(NUMBER_OF_THREADS);

    // This method ensures we only ever have one instance of the database (Singleton pattern).
    static AppDatabase getDatabase(final Context context) {
        if (INSTANCE == null) {
            // 'synchronized' means only one thread can execute this block at a time,
            // which prevents accidentally creating two database instances.
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    // This is where the database is actually built.
                    // 'note-database' is the name of the physical database file on the device.
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(),
                                    AppDatabase.class, "note-database")
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}