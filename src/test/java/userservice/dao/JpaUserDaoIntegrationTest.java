package userservice.dao;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import userservice.UserServiceApplication;
import userservice.entity.User;
import userservice.event.UserEvent;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class JpaUserDaoIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static ConfigurableApplicationContext context;
    private static UserDao dao;
    private static KafkaTemplate<String, String> kafka;

    @BeforeAll
    static void startSpring() {
        context = new SpringApplicationBuilder(UserServiceApplication.class, KafkaTestConfig.class)
                .web(WebApplicationType.NONE)
                .run(
                        "--spring.cloud.config.enabled=false",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--spring.jpa.hibernate.ddl-auto=create-drop",
                        "--app.kafka.topic=user-events"
                );
        dao = context.getBean(UserDao.class);
        kafka = context.getBean(KafkaTestConfig.class).kafkaTemplate();
    }

    @AfterAll
    static void closeSpring() {
        if (context != null) {
            context.close();
        }
    }

    // DAO фиксирует свои транзакции, перед каждым тестом очищаем таблицу
    @BeforeEach
    void clearUsers() {
        context.getBean(JdbcTemplate.class).update("delete from users");
        clearInvocations(kafka);
    }

    @Test
    void createsUserAndFindsItById() {
        User user = createUser("Maks", "maks@gmail.com", 27);

        assertNotNull(user.getId());
        User saved = dao.findById(user.getId());
        assertNotNull(saved);
        assertEquals(user.getId(), saved.getId());
        assertEquals("Maks", saved.getName());
        assertEquals("maks@gmail.com", saved.getEmail());
        assertEquals(27, saved.getAge());
        assertNotNull(saved.getCreatedAt());
        verifyEvent(UserEvent.Operation.CREATED, user.getEmail());
    }

    @Test
    void findsAllUsersInIdOrder() {
        assertTrue(dao.findAll().isEmpty());
        User first = createUser("Maks", "maks@gmail.com", 27);
        User second = createUser("German", "german@gmail.com", 32);

        assertEquals(List.of(first.getId(), second.getId()), dao.findAll().stream().map(User::getId).toList());
    }

    @Test
    void updatesUserWithoutChangingCreationDate() {
        User user = createUser("Maks", "maks@gmail.com", 27);
        var createdAt = dao.findById(user.getId()).getCreatedAt();
        String newName = "Dima";
        String newEmail = "dimon@gmail.com";

        assertTrue(dao.update(user.getId(), newName, newEmail, 28));

        User updated = dao.findById(user.getId());
        assertNotNull(updated);
        assertEquals(newName, updated.getName());
        assertEquals(newEmail, updated.getEmail());
        assertEquals(28, updated.getAge());
        assertEquals(createdAt, updated.getCreatedAt());
    }

    @Test
    void deletesUser() {
        User user = createUser("Maks", "maks@gmail.com", 27);

        assertTrue(dao.delete(user.getId()));
        assertNull(dao.findById(user.getId()));
        verifyEvent(UserEvent.Operation.DELETED, user.getEmail());
    }

    @Test
    void reportsMissingId() {
        assertNull(dao.findById(1L));
        assertFalse(dao.update(1L, "Maks", "maks@gmail.com", 27));
        assertFalse(dao.delete(1L));
        verifyNoInteractions(kafka);
    }

    @Test
    void rejectsDuplicateEmailAndKeepsExistingUser() {
        User user = createUser("Maks", "maks@gmail.com", 27);

        assertThrows(DataIntegrityViolationException.class,
                () -> dao.create(new User("German", user.getEmail(), 32)));

        // После отката неудачной вставки в базе должна остаться исходная запись
        List<User> users = dao.findAll();
        assertEquals(1, users.size());
        assertEquals(user.getId(), users.get(0).getId());
        assertEquals("Maks", users.get(0).getName());
        verifyEvent(UserEvent.Operation.CREATED, user.getEmail());
        verifyNoMoreInteractions(kafka);
    }

    @Test
    void skipsKafkaWhenTransactionRollsBack() {
        var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
        transaction.executeWithoutResult(status -> {
            createUser("Maks", "maks@example.com", 27);
            verifyNoInteractions(kafka);
            status.setRollbackOnly();
        });

        assertTrue(dao.findAll().isEmpty());
        verifyNoInteractions(kafka);
    }

    private void verifyEvent(UserEvent.Operation operation, String email) {
        var json = context.getBean(JsonMapper.class);
        String payload = json.writeValueAsString(new UserEvent(operation, email));
        verify(kafka).send("user-events", email, payload);
    }

    private User createUser(String name, String email, int age) {
        User user = new User(name, email, age);
        dao.create(user);
        return user;
    }

    @TestConfiguration
    static class KafkaTestConfig {
        @Bean
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate() {
            KafkaTemplate<String, String> template = mock(KafkaTemplate.class);
            when(template.send(anyString(), anyString(), anyString()))
                    .thenReturn(CompletableFuture.completedFuture(null));
            return template;
        }
    }
}
