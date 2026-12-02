package dataservice;

import dataservice.api.DataService;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.MetricsDataServiceDecorator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MetricsDataServiceDecoratorTest {

    private record MetricRecord(String operation, long elapsedNanos) {
    }

    @Test
    void shouldRecordOperationAndElapsedNanosOnSuccess() {
        long[] timestamps = {100L, 250L, 300L, 500L, 600L, 650L};
        int[] index = {0};
        LongSupplier clock = () -> timestamps[index[0]++];

        List<MetricRecord> metrics = new ArrayList<>();
        DataService service = new MetricsDataServiceDecorator(
                new InMemoryDataService(),
                clock,
                (op, elapsed) -> metrics.add(new MetricRecord(op, elapsed))
        );

        service.saveData("k1", "v1");
        assertEquals(Optional.of("v1"), service.findDataByKey("k1"));
        service.deleteData("k1");

        assertEquals(
                List.of(
                        new MetricRecord("save", 150L),
                        new MetricRecord("find", 200L),
                        new MetricRecord("delete", 50L)
                ),
                metrics
        );
    }

    @Test
    void shouldRecordMetricAndPropagateExceptionWhenDelegateFails() {
        long[] timestamps = {10L, 90L};
        int[] index = {0};
        LongSupplier clock = () -> timestamps[index[0]++];

        List<MetricRecord> metrics = new ArrayList<>();
        DataService failingDelegate = new DataService() {
            @Override
            public Optional<String> findDataByKey(String key) {
                throw new IllegalStateException("boom");
            }

            @Override
            public void saveData(String key, String data) {
                throw new IllegalStateException("boom");
            }

            @Override
            public boolean deleteData(String key) {
                throw new IllegalStateException("boom");
            }
        };

        DataService service = new MetricsDataServiceDecorator(
                failingDelegate,
                clock,
                (op, elapsed) -> metrics.add(new MetricRecord(op, elapsed))
        );

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> service.findDataByKey("k1")
        );
        assertEquals("boom", ex.getMessage());
        assertEquals(List.of(new MetricRecord("find", 80L)), metrics);
    }
}
