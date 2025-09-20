package com.hustle.mark1.repository;
import android.app.Application;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import java.util.List;

// We extend AndroidViewModel to get access to the application context.
public class NotebookViewModel extends AndroidViewModel {

    private NotebookRepository mRepository;
    private final LiveData<List<Notebook>> mAllNotebooks;

    public NotebookViewModel (Application application) {
        super(application);
        // The ViewModel creates the Repository.
        mRepository = new NotebookRepository(application);
        // It gets the LiveData list from the Repository.
        mAllNotebooks = mRepository.getAllNotebooks();
    }

    // The UI will use this method to get the list of notebooks.
    public LiveData<List<Notebook>> getAllNotebooks() {
        return mAllNotebooks;
    }

    // The ViewModel provides insert() and delete() methods that
    // simply call the corresponding methods in the Repository.
    public void insert(Notebook notebook) {
        mRepository.insert(notebook);
    }

    public void delete(Notebook notebook) {
        mRepository.delete(notebook);
    }

    public void insert(Page page) {
        mRepository.insert(page);
    }

    // Add this method to NotebookViewModel.java
    public LiveData<List<Page>> getPagesForNotebook(int notebookId) {
        return mRepository.getPagesForNotebook(notebookId);
    }

    // Add this method to NotebookViewModel.java
    public void delete(Page page) {
        mRepository.delete(page);
    }

    // Add this method to NotebookViewModel.java
    public LiveData<Notebook> getNotebookById(int notebookId) {
        return mRepository.getNotebookById(notebookId);
    }

}