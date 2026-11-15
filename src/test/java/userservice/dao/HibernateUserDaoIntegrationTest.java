package userservice.dao;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import userservice.entity.User;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@Execution(ExecutionMode.SAME_THREAD)
class HibernateUserDaoIntegrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static SessionFactory sessionFactory;
    private static UserDao dao;

    @BeforeAll
    static void configureHibernate() {
        // Hibernate создаёт схему по разметке User
        sessionFactory = new Configuration()
                .addAnnotatedClass(User.class)
                .setProperty("hibernate.connection.url", POSTGRES.getJdbcUrl())
                .setProperty("hibernate.connection.username", POSTGRES.getUsername())
                .setProperty("hibernate.connection.password", POSTGRES.getPassword())
                .setProperty("hibernate.hbm2ddl.auto", "create-drop")
                .buildSessionFactory();
        dao = new HibernateUserDao(sessionFactory);
    }

    @AfterAll
    static void closeHibernate() {
        if (sessionFactory != null) {
            sessionFactory.close();
        }
    }

    // DAO фиксирует свои транзакции, перед каждым тестом очищаем таблицу
    @BeforeEach
    void clearUsers() {
        sessionFactory.inTransaction(session -> session.createMutationQuery("delete from User").executeUpdate());
    }

    @Test
    void createsUserAndFindsItById() {
        User user = createUser("Maks", "maks@example.com", 27);

        assertNotNull(user.getId());
        User saved = dao.findById(user.getId());
        assertNotNull(saved);
        assertEquals(user.getId(), saved.getId());
        assertEquals("Maks", saved.getName());
        assertEquals("maks@example.com", saved.getEmail());
        assertEquals(27, saved.getAge());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void findsAllUsersInIdOrder() {
        assertTrue(dao.findAll().isEmpty());
        User first = createUser("Maks", "maks@example.com", 27);
        User second = createUser("German", "german@example.com", 32);

        assertEquals(List.of(first.getId(), second.getId()), dao.findAll().stream().map(User::getId).toList());
    }

    @Test
    void updatesUserWithoutChangingCreationDate() {
        User user = createUser("Maks", "maks@example.com", 27);
        var createdAt = dao.findById(user.getId()).getCreatedAt();
        String newName = "Dima";
        String newEmail = "dimon@example.com";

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
        User user = createUser("Maks", "maks@example.com", 27);

        assertTrue(dao.delete(user.getId()));
        assertNull(dao.findById(user.getId()));
    }

    @Test
    void reportsMissingId() {
        assertNull(dao.findById(1L));
        assertFalse(dao.update(1L, "Maks", "maks@example.com", 27));
        assertFalse(dao.delete(1L));
    }

    @Test
    void rejectsDuplicateEmailAndKeepsExistingUser() {
        User user = createUser("Maks", "maks@example.com", 27);

        assertThrows(ConstraintViolationException.class,
                () -> dao.create(new User("German", user.getEmail(), 32)));

        // После отката неудачной вставки в базе должна остаться исходная запись
        List<User> users = dao.findAll();
        assertEquals(1, users.size());
        assertEquals(user.getId(), users.get(0).getId());
        assertEquals("Maks", users.get(0).getName());
    }

    private User createUser(String name, String email, int age) {
        User user = new User(name, email, age);
        dao.create(user);
        return user;
    }
}
