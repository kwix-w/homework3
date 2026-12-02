package dataservice;

import dataservice.api.DataService;
import dataservice.core.InMemoryDataService;
import dataservice.decorator.ValidationDataServiceDecorator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidationDataServiceDecoratorTest {

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void shouldRejectBlankKeyWithoutCallingDelegate(String invalidKey) {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService service = new ValidationDataServiceDecorator(spy);

        assertThrows(IllegalArgumentException.class, () -> service.findDataByKey(invalidKey));
        assertThrows(IllegalArgumentException.class, () -> service.saveData(invalidKey, "valid"));
        assertThrows(IllegalArgumentException.class, () -> service.deleteData(invalidKey));
        assertEquals(0, spy.getTotalCalls());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t\n"})
    void shouldRejectBlankDataWithoutCallingDelegate(String invalidData) {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService service = new ValidationDataServiceDecorator(spy);

        assertThrows(IllegalArgumentException.class, () -> service.saveData("key", invalidData));
        assertEquals(0, spy.getTotalCalls());
    }

    @Test
    void shouldRejectNullArgumentsWithoutCallingDelegate() {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService service = new ValidationDataServiceDecorator(spy);

        assertThrows(NullPointerException.class, () -> service.findDataByKey(null));
        assertThrows(NullPointerException.class, () -> service.saveData(null, "valid"));
        assertThrows(NullPointerException.class, () -> service.saveData("key", null));
        assertThrows(NullPointerException.class, () -> service.deleteData(null));
        assertEquals(0, spy.getTotalCalls());
    }

    @Test
    void shouldAllow1000CharsAndReject1001Chars() {
        CountingDataService spy = new CountingDataService(new InMemoryDataService());
        DataService service = new ValidationDataServiceDecorator(spy);

        String validData = "a".repeat(1000);
        String tooLongData = "a".repeat(1001);

        service.saveData("key", validData);
        assertEquals(1, spy.getSaveCalls());
        assertEquals(Optional.of(validData), service.findDataByKey("key"));

        assertThrows(IllegalArgumentException.class, () -> service.saveData("key2", tooLongData));
        assertEquals(1, spy.getSaveCalls());
    }
}
