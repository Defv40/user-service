package userservice.dao;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import userservice.entity.User;
import java.util.List;

public class HibernateUserDao implements UserDao {
    private static final Logger LOGGER = LoggerFactory.getLogger(HibernateUserDao.class);
    private final SessionFactory sessionFactory;

    public HibernateUserDao(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    @Override
    public void create(User user) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = null;
            try {
                transaction = session.beginTransaction();
                session.persist(user);
                transaction.commit();
                LOGGER.info("Пользователь {} создан", user.getId());
            } catch (RuntimeException e) {
                rollback(transaction);
                LOGGER.error("Ошибка создания пользователя", e);
                throw e;
            }
        }
    }

    @Override
    public User findById(long id) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = null;
            try {
                transaction = session.beginTransaction();
                User user = session.get(User.class, id);
                transaction.commit();
                return user;
            } catch (RuntimeException e) {
                rollback(transaction);
                LOGGER.error("Ошибка поиска пользователя с id={}", id, e);
                throw e;
            }
        }
    }

    @Override
    public List<User> findAll() {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = null;
            try {
                transaction = session.beginTransaction();
                List<User> users = session.createQuery("from User order by id", User.class).getResultList();
                transaction.commit();
                return users;
            } catch (RuntimeException e) {
                rollback(transaction);
                LOGGER.error("Ошибка получения списка пользователей", e);
                throw e;
            }
        }
    }

    @Override
    public boolean update(long id, String name, String email, int age) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = null;
            try {
                transaction = session.beginTransaction();
                User user = session.get(User.class, id);

                if (user == null) {
                    transaction.commit();
                    return false;
                }

                user.setName(name);
                user.setEmail(email);
                user.setAge(age);

                transaction.commit();
                LOGGER.info("Пользователь {} обновлён", id);
                return true;
            } catch (RuntimeException e) {
                rollback(transaction);
                LOGGER.error("Ошибка обновления пользователя с id={}", id, e);
                throw e;
            }
        }
    }

    @Override
    public boolean delete(long id) {
        try (Session session = sessionFactory.openSession()) {
            Transaction transaction = null;
            try {
                transaction = session.beginTransaction();
                User user = session.get(User.class, id);

                if (user == null) {
                    transaction.commit();
                    return false;
                }

                session.remove(user);
                transaction.commit();

                LOGGER.info("Пользователь {} удалён", id);
                return true;
            } catch (RuntimeException e) {
                rollback(transaction);
                LOGGER.error("Ошибка удаления пользователя с id={}", id, e);
                throw e;
            }
        }
    }

    private void rollback(Transaction transaction) {
        if (transaction != null) {
            try {
                if (transaction.isActive()) {
                    transaction.rollback();
                }
            } catch (RuntimeException e) {
                LOGGER.error("Ошибка отката транзакции", e);
            }
        }
    }
}
