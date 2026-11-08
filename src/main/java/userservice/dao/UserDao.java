package userservice.dao;

import userservice.entity.User;
import java.util.List;

public interface UserDao {
    void create(User user);
    User findById(long id);
    List<User> findAll();
    boolean update(long id, String name, String email, int age);
    boolean delete(long id);
}
