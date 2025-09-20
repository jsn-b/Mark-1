package com.hustle.mark1.repository;

import android.app.Application;
import androidx.lifecycle.LiveData;
import java.util.List;

class NotebookRepository {

    private NotebookDAO mNotebookDao;
    private LiveData<List<Notebook>> mAllNotebooks;
    private PageDao mPageDao;

    // The constructor gets a handle to the database and initializes the list of notebooks.
    NotebookRepository(Application application) {
        AppDatabase db = AppDatabase.getDatabase(application);
        mNotebookDao = db.notebookDao();
        mAllNotebooks = mNotebookDao.getAllNotebooks();
        mPageDao = db.pageDao();
    }

    // A simple getter for the cached list of notebooks.
    LiveData<List<Notebook>> getAllNotebooks() {
        return mAllNotebooks;
    }

    // This method uses the background executor to insert a notebook
    // so we don't block the main UI thread.
    void insert(Notebook notebook) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            mNotebookDao.insert(notebook);
        });
    }

    // This method uses the background executor to delete a notebook.
    void delete(Notebook notebook) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            mNotebookDao.delete(notebook);
        });
    }

    void insert(Page page) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            mPageDao.insert(page); // You'll need to get mPageDao in the constructor
        });
    }

    // Add this method to NotebookRepository.java
    LiveData<List<Page>> getPagesForNotebook(int notebookId) {
        return mPageDao.getPagesForNotebook(notebookId);
    }

    // Add this method to NotebookRepository.java
    void delete(Page page) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            mPageDao.delete(page);
        });
    }

    // Add this method to NotebookRepository.java
    LiveData<Notebook> getNotebookById(int notebookId) {
        return mNotebookDao.getNotebookById(notebookId);
    }


}