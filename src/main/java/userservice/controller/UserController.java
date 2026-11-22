package userservice.controller;

import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import userservice.dto.MessageResponse;
import userservice.dto.UserRequest;
import userservice.dto.UserResponse;
import userservice.entity.User;
import userservice.service.UserService;
import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserResponse> findAll() {
        return userService.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable long id) {
        User user = userService.findById(id);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return toResponse(user);
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        User user = new User(request.name().trim(), request.email().trim(), request.age());
        userService.create(user);

        URI location = URI.create("/api/users/" + user.getId());
        return ResponseEntity.created(location).body(toResponse(user));
    }

    @PutMapping("/{id}")
    public MessageResponse update(@PathVariable long id, @Valid @RequestBody UserRequest request) {
        if (!userService.update(id, request.name().trim(), request.email().trim(), request.age())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return new MessageResponse("Пользователь успешно обновлён");
    }

    @DeleteMapping("/{id}")
    public MessageResponse delete(@PathVariable long id) {
        if (!userService.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return new MessageResponse("Пользователь успешно удалён");
    }


    // возвращаем 409 ответ, например когда телефон/почта и т.д. заняты другим пользователем
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleConstraintViolation() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Нарушение ограничения базы данных");
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getAge(), user.getCreatedAt());
    }
}
