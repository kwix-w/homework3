package dataservice;

import dataservice.api.DataService;

import java.util.Optional;

public class CountingDataService implements DataService {
    private final DataService delegate;
    private int findCalls;
    private int saveCalls;
    private int deleteCalls;

    public CountingDataService(DataService delegate) {
        this.delegate = delegate;
    }

    @Override
    public Optional<String> findDataByKey(String key) {
        findCalls++;
        return delegate.findDataByKey(key);
    }

    @Override
    public void saveData(String key, String data) {
        saveCalls++;
        delegate.saveData(key, data);
    }

    @Override
    public boolean deleteData(String key) {
        deleteCalls++;
        return delegate.deleteData(key);
    }

    public int getFindCalls() {
        return findCalls;
    }

    public int getSaveCalls() {
        return saveCalls;
    }

    public int getDeleteCalls() {
        return deleteCalls;
    }

    public int getTotalCalls() {
        return findCalls + saveCalls + deleteCalls;
    }
}
