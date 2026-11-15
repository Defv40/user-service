package userservice.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import userservice.dao.UserDao;
import userservice.entity.User;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock
    private UserDao dao;

    @InjectMocks
    private UserService service;

    @Test
    void createsUser() {
        User user = new User("Maks", "maks@example.com", 27);

        service.create(user);

        verify(dao).create(user);
    }

    @Test
    void returnsUserFoundById() {
        User user = new User("Maks", "maks@example.com", 27);
        // when задаёт ответ DAO, а verify проверяет с каким ID сервис его вызвал
        when(dao.findById(10L)).thenReturn(user);

        assertSame(user, service.findById(10L));
        verify(dao).findById(10L);
    }

    @Test
    void returnsNullForMissingId() {
        assertNull(service.findById(10L));
        verify(dao).findById(10L);
    }

    @Test
    void returnsAllUsers() {
        List<User> users = List.of(new User("Maks", "maks@example.com", 27));
        when(dao.findAll()).thenReturn(users);

        assertEquals(users, service.findAll());
        verify(dao).findAll();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void returnsUpdateResult(boolean updated) {
        when(dao.update(10L, "Maks", "maks@example.com", 27)).thenReturn(updated);

        assertEquals(updated, service.update(10L, "Maks", "maks@example.com", 27));
        verify(dao).update(10L, "Maks", "maks@example.com", 27);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void returnsDeleteResult(boolean deleted) {
        when(dao.delete(10L)).thenReturn(deleted);

        assertEquals(deleted, service.delete(10L));
        verify(dao).delete(10L);
    }

    @Test
    void propagatesDaoExceptionToCaller() {
        User user = new User("Maks", "maks@example.com", 27);
        IllegalStateException failure = new IllegalStateException("DAO failure");
        doThrow(failure).when(dao).create(user);

        // Проверяем что вызывающий код получает тот же объект исключения
        assertSame(failure, assertThrows(IllegalStateException.class, () -> service.create(user)));
        verify(dao).create(user);
    }
}
