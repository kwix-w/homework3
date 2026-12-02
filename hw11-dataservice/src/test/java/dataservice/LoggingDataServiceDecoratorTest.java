package dataservice;

import dataservice.api.DataService;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.LoggingDataServiceDecorator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoggingDataServiceDecoratorTest {

    @Test
    void shouldLogExactMessagesForAllOperations() {
        List<String> logs = new ArrayList<>();
        DataService service = new LoggingDataServiceDecorator(new InMemoryDataService(), logs::add);

        service.findDataByKey("k1");
        service.saveData("k1", "v1");
        service.findDataByKey("k1");
        service.deleteData("k1");
        service.deleteData("k1");

        assertEquals(
                List.of(
                        "find key=k1 found=false",
                        "save key=k1",
                        "find key=k1 found=true",
                        "delete key=k1 deleted=true",
                        "delete key=k1 deleted=false"
                ),
                logs
        );
    }

    @Test
    void shouldNotLogWhenDelegateThrowsException() {
        List<String> logs = new ArrayList<>();
        DataService failingDelegate = new DataService() {
            @Override
            public Optional<String> findDataByKey(String key) {
                throw new RuntimeException("find error");
            }

            @Override
            public void saveData(String key, String data) {
                throw new RuntimeException("save error");
            }

            @Override
            public boolean deleteData(String key) {
                throw new RuntimeException("delete error");
            }
        };

        DataService service = new LoggingDataServiceDecorator(failingDelegate, logs::add);

        assertThrows(RuntimeException.class, () -> service.findDataByKey("k1"));
        assertThrows(RuntimeException.class, () -> service.saveData("k1", "v1"));
        assertThrows(RuntimeException.class, () -> service.deleteData("k1"));
        assertTrue(logs.isEmpty());
    }
}
