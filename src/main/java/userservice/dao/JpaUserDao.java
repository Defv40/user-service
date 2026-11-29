package userservice.dao;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import userservice.entity.User;
import userservice.event.UserEvent;
import java.util.List;

@Repository
public class JpaUserDao implements UserDao {
    private final UserRepository repository;
    private final ApplicationEventPublisher events;

    public JpaUserDao(UserRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    @Override
    @Transactional
    public void create(User user) {
        repository.save(user);
        events.publishEvent(new UserEvent(UserEvent.Operation.CREATED, user.getEmail()));
    }

    @Override
    public User findById(long id) {
        return repository.findById(id).orElse(null);
    }

    @Override
    public List<User> findAll() {
        return repository.findAll(Sort.by("id"));
    }

    @Override
    @Transactional
    public boolean update(long id, String name, String email, int age) {
        User user = findById(id);

        if (user == null) {
            return false;
        }

        user.setName(name);
        user.setEmail(email);
        user.setAge(age);
        return true;
    }

    @Override
    @Transactional
    public boolean delete(long id) {
        User user = findById(id);

        if (user == null) {
            return false;
        }

        repository.delete(user);
        events.publishEvent(new UserEvent(UserEvent.Operation.DELETED, user.getEmail()));
        return true;
    }
}
