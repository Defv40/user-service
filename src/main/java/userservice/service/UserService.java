package userservice.service;

import org.springframework.stereotype.Service;
import userservice.dao.UserDao;
import userservice.entity.User;
import java.util.List;

// Service-слой делегируем операции DAO
@Service
public class UserService {
    private final UserDao userDao;

    public UserService(UserDao userDao) {
        this.userDao = userDao;
    }

    public void create(User user) {
        userDao.create(user);
    }

    public User findById(long id) {
        return userDao.findById(id);
    }

    public List<User> findAll() {
        return userDao.findAll();
    }

    public boolean update(long id, String name, String email, int age) {
        return userDao.update(id, name, email, age);
    }

    public boolean delete(long id) {
        return userDao.delete(id);
    }
}
