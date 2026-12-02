package dataservice;

import dataservice.api.DataService;
import dataservice.cache.CachePolicies;
import dataservice.cache.CachingDataServiceDecorator;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.LoggingDataServiceDecorator;
import dataservice.decorator.MetricsDataServiceDecorator;
import dataservice.decorator.ValidationDataServiceDecorator;
import dataservice.event.DataEvent;
import dataservice.event.DataOperation;
import dataservice.event.ObservableDataServiceDecorator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataServiceIntegrationTest {

    private record MetricRecord(String operation, long elapsedNanos) {
    }

    @Test
    void shouldProcessValidSaveThroughFullChain() {
        List<String> logs = new ArrayList<>();
        List<MetricRecord> metrics = new ArrayList<>();
        List<DataEvent> events = new ArrayList<>();
        long[] tick = {1000L};
        LongSupplier clock = () -> {
            long current = tick[0];
            tick[0] += 50L;
            return current;
        };

        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        observable.addListener(events::add);

        DataService service = new ValidationDataServiceDecorator(
                new LoggingDataServiceDecorator(
                        new MetricsDataServiceDecorator(
                                observable,
                                clock,
                                (op, elapsed) -> metrics.add(new MetricRecord(op, elapsed))
                        ),
                        logs::add
                )
        );

        service.saveData("user:1", "Alice");

        assertEquals(List.of("save key=user:1"), logs);
        assertEquals(List.of(new MetricRecord("save", 50L)), metrics);
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "user:1", Optional.of("Alice"))), events);
        assertEquals(Optional.of("Alice"), storage.findDataByKey("user:1"));
    }

    @Test
    void shouldRejectInvalidCallBeforeLoggingMetricsAndEvents() {
        List<String> logs = new ArrayList<>();
        List<MetricRecord> metrics = new ArrayList<>();
        List<DataEvent> events = new ArrayList<>();

        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        observable.addListener(events::add);

        DataService service = new ValidationDataServiceDecorator(
                new LoggingDataServiceDecorator(
                        new MetricsDataServiceDecorator(
                                observable,
                                () -> 100L,
                                (op, elapsed) -> metrics.add(new MetricRecord(op, elapsed))
                        ),
                        logs::add
                )
        );

        assertThrows(IllegalArgumentException.class, () -> service.saveData("   ", "Alice"));
        assertThrows(IllegalArgumentException.class, () -> service.saveData("user:1", "a".repeat(1001)));

        assertTrue(logs.isEmpty());
        assertTrue(metrics.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void shouldInvalidateCacheAndPublishEventOnDelete() {
        List<DataEvent> events = new ArrayList<>();

        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        observable.addListener(events::add);

        DataService service = new ValidationDataServiceDecorator(
                new LoggingDataServiceDecorator(
                        new MetricsDataServiceDecorator(
                                observable,
                                () -> 100L,
                                (op, elapsed) -> { }
                        ),
                        msg -> { }
                )
        );

        service.saveData("k1", "v1");
        assertEquals(Optional.of("v1"), service.findDataByKey("k1"));

        assertTrue(service.deleteData("k1"));
        assertEquals(Optional.empty(), service.findDataByKey("k1"));
        assertEquals(
                List.of(
                        new DataEvent(DataOperation.SAVED, "k1", Optional.of("v1")),
                        new DataEvent(DataOperation.DELETED, "k1", Optional.empty())
                ),
                events
        );
    }
}
