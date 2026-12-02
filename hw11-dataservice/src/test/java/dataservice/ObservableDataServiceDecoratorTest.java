package dataservice;

import dataservice.api.DataService;
import dataservice.core.InMemoryDataService;
import dataservice.event.DataEvent;
import dataservice.event.DataOperation;
import dataservice.event.DataServiceListener;
import dataservice.event.ObservableDataServiceDecorator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservableDataServiceDecoratorTest {

    @Test
    void shouldManageListenersWithoutDuplicates() {
        ObservableDataServiceDecorator service =
                new ObservableDataServiceDecorator(new InMemoryDataService());
        DataServiceListener listener = event -> { };

        assertTrue(service.addListener(listener));
        assertFalse(service.addListener(listener));
        assertTrue(service.removeListener(listener));
        assertFalse(service.removeListener(listener));

        assertThrows(NullPointerException.class, () -> service.addListener(null));
        assertThrows(NullPointerException.class, () -> service.removeListener(null));
    }

    @Test
    void shouldPublishEventsOnlyOnSaveAndSuccessfulDelete() {
        ObservableDataServiceDecorator service =
                new ObservableDataServiceDecorator(new InMemoryDataService());
        List<DataEvent> events = new ArrayList<>();
        service.addListener(events::add);

        service.findDataByKey("k1");
        assertFalse(service.deleteData("k1"));
        assertTrue(events.isEmpty());

        service.saveData("k1", "v1");
        assertTrue(service.deleteData("k1"));

        assertEquals(
                List.of(
                        new DataEvent(DataOperation.SAVED, "k1", Optional.of("v1")),
                        new DataEvent(DataOperation.DELETED, "k1", Optional.empty())
                ),
                events
        );
    }

    @Test
    void shouldNotPublishEventWhenDelegateThrows() {
        DataService failingDelegate = new DataService() {
            @Override
            public Optional<String> findDataByKey(String key) {
                return Optional.empty();
            }

            @Override
            public void saveData(String key, String data) {
                throw new RuntimeException("save failed");
            }

            @Override
            public boolean deleteData(String key) {
                throw new RuntimeException("delete failed");
            }
        };

        ObservableDataServiceDecorator service = new ObservableDataServiceDecorator(failingDelegate);
        List<DataEvent> events = new ArrayList<>();
        service.addListener(events::add);

        assertThrows(RuntimeException.class, () -> service.saveData("k1", "v1"));
        assertThrows(RuntimeException.class, () -> service.deleteData("k1"));
        assertTrue(events.isEmpty());
    }

    @Test
    void shouldNotifyInRegistrationOrderAndAllowModificationDuringCallback() {
        ObservableDataServiceDecorator service =
                new ObservableDataServiceDecorator(new InMemoryDataService());
        List<String> calls = new ArrayList<>();

        DataServiceListener second = event -> calls.add("second:" + event.key());
        DataServiceListener first = new DataServiceListener() {
            @Override
            public void onDataChanged(DataEvent event) {
                calls.add("first:" + event.key());
                service.removeListener(this);
            }
        };

        service.addListener(first);
        service.addListener(second);

        service.saveData("k1", "v1");
        service.saveData("k2", "v2");

        assertEquals(List.of("first:k1", "second:k1", "second:k2"), calls);
    }
}
