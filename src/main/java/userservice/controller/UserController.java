package userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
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

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Пользователи")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    @Operation(summary = "Получить список пользователей")
    public CollectionModel<EntityModel<UserResponse>> findAll() {
        List<EntityModel<UserResponse>> users = userService.findAll().stream().map(this::toResponse).toList();
        return CollectionModel.of(users, usersLink().withSelfRel());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить пользователя по ID")
    @ApiResponse(responseCode = "200", description = "Пользователь найден")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
    public EntityModel<UserResponse> findById(@PathVariable long id) {
        User user = userService.findById(id);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        return toResponse(user);
    }

    @PostMapping
    @Operation(summary = "Создать пользователя")
    @ApiResponse(responseCode = "201", description = "Пользователь создан",
            headers = @Header(name = "Location", description = "Путь к новому пользователю"))
    @ApiResponse(responseCode = "400", description = "Некорректные данные", content = @Content)
    @ApiResponse(responseCode = "409", description = "Нарушение ограничения базы данных", content = @Content)
    public ResponseEntity<EntityModel<UserResponse>> create(@Valid @RequestBody UserRequest request) {
        User user = new User(request.name().trim(), request.email().trim(), request.age());
        userService.create(user);

        URI location = URI.create("/api/users/" + user.getId());
        return ResponseEntity.created(location).body(toResponse(user));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Обновить пользователя")
    @ApiResponse(responseCode = "200", description = "Пользователь обновлён")
    @ApiResponse(responseCode = "400", description = "Некорректные данные", content = @Content)
    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
    @ApiResponse(responseCode = "409", description = "Нарушение ограничения базы данных", content = @Content)
    public EntityModel<MessageResponse> update(@PathVariable long id, @Valid @RequestBody UserRequest request) {
        if (!userService.update(id, request.name().trim(), request.email().trim(), request.age())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return EntityModel.of(new MessageResponse("Пользователь успешно обновлён"), userLink(id), usersLink());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить пользователя")
    @ApiResponse(responseCode = "200", description = "Пользователь удалён")
    @ApiResponse(responseCode = "404", description = "Пользователь не найден", content = @Content)
    public EntityModel<MessageResponse> delete(@PathVariable long id) {
        if (!userService.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return EntityModel.of(new MessageResponse("Пользователь успешно удалён"), usersLink());
    }


    // возвращаем 409 ответ, например когда телефон/почта и т.д. заняты другим пользователем
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleConstraintViolation() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Нарушение ограничения базы данных");
    }

    private EntityModel<UserResponse> toResponse(User user) {
        UserResponse response = new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getAge(), user.getCreatedAt());
        return EntityModel.of(response, userLink(user.getId()), usersLink());
    }

    private Link userLink(long id) {
        return linkTo(methodOn(UserController.class).findById(id)).withSelfRel();
    }

    private Link usersLink() {
        return linkTo(methodOn(UserController.class).findAll()).withRel("users");
    }
}
