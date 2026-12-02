package dataservice;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CachingDataServiceDecoratorTest {

    @Test
    void shouldCacheFoundValueAfterFirstLookup() {
        InMemoryDataService storage = new InMemoryDataService();
        storage.saveData("k1", "v1");
        CountingDataService spy = new CountingDataService(storage);
        DataService cached = new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly());

        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());
    }

    @Test
    void shouldNotCacheEmptyResultWithPresentResultsOnlyPolicy() {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService cached = new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly());

        assertEquals(Optional.empty(), cached.findDataByKey("missing"));
        assertEquals(Optional.empty(), cached.findDataByKey("missing"));
        assertEquals(2, spy.getFindCalls());
    }

    @Test
    void shouldCacheEmptyResultWithAllResultsPolicy() {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService cached = new CachingDataServiceDecorator(spy, CachePolicies.allResults());

        assertEquals(Optional.empty(), cached.findDataByKey("missing"));
        assertEquals(Optional.empty(), cached.findDataByKey("missing"));
        assertEquals(1, spy.getFindCalls());
    }

    @Test
    void shouldUpdateCacheOnSaveAndInvalidateOnDelete() {
        InMemoryDataService storage = new InMemoryDataService();
        storage.saveData("k1", "v1");
        CountingDataService spy = new CountingDataService(storage);
        DataService cached = new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly());

        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());

        cached.saveData("k1", "v2");
        assertEquals(Optional.of("v2"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());

        assertTrue(cached.deleteData("k1"));
        assertEquals(Optional.empty(), cached.findDataByKey("k1"));
        assertEquals(2, spy.getFindCalls());
    }

    @Test
    void shouldKeepPreviousCacheWhenSaveOrDeleteThrows() {
        InMemoryDataService storage = new InMemoryDataService();
        storage.saveData("k1", "v1");

        DataService failingOnMutation = new DataService() {
            @Override
            public Optional<String> findDataByKey(String key) {
                return storage.findDataByKey(key);
            }

            @Override
            public void saveData(String key, String data) {
                throw new IllegalStateException("save failed");
            }

            @Override
            public boolean deleteData(String key) {
                throw new IllegalStateException("delete failed");
            }
        };

        CountingDataService spy = new CountingDataService(failingOnMutation);
        DataService cached = new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly());

        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());

        assertThrows(IllegalStateException.class, () -> cached.saveData("k1", "v2"));
        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());

        assertThrows(IllegalStateException.class, () -> cached.deleteData("k1"));
        assertEquals(Optional.of("v1"), cached.findDataByKey("k1"));
        assertEquals(1, spy.getFindCalls());
    }

    @Test
    void shouldThrowNpeWhenDelegateReturnsNullOptional() {
        DataService brokenDelegate = new DataService() {
            @Override
            public Optional<String> findDataByKey(String key) {
                return null;
            }

            @Override
            public void saveData(String key, String data) {
            }

            @Override
            public boolean deleteData(String key) {
                return false;
            }
        };

        DataService cached = new CachingDataServiceDecorator(brokenDelegate, CachePolicies.allResults());
        assertThrows(NullPointerException.class, () -> cached.findDataByKey("k1"));
    }
}
