package userservice.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;
import userservice.entity.User;
import userservice.service.UserService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {
    private static final String URL = "/api/users";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String USER_REQUEST =
            JSON.writeValueAsString(Map.of("name", "Maks", "email", "maks@gmail.com", "age", 27));
    private static final Map<String, Object> EXPECTED_USER = Map.of(
            "id", 1,
            "name", "Maks",
            "email", "maks@gmail.com",
            "age", 27,
            "createdAt", "2026-11-22T12:30:15"
    );

    private MockMvc mockMvc;


    @Mock
    private UserService userService;

    @BeforeEach
    void setUp() {
        mockMvc = standaloneSetup(new UserController(userService)).build();
    }

    @Test
    void returnsUserList() throws Exception {
        when(userService.findAll()).thenReturn(List.of(savedUser(new User("Maks", "maks@gmail.com", 27))));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().json(JSON.writeValueAsString(List.of(EXPECTED_USER)), JsonCompareMode.STRICT));
    }

    @Test
    void returnsUserById() throws Exception {
        when(userService.findById(1L)).thenReturn(savedUser(new User("Maks", "maks@gmail.com", 27)));

        mockMvc.perform(get(URL + "/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(content().json(JSON.writeValueAsString(EXPECTED_USER), JsonCompareMode.STRICT));
    }

    @Test
    void createsUserAndReturnsLocation() throws Exception {
        doAnswer(invocation -> {
            savedUser(invocation.getArgument(0, User.class));
            return null;
        }).when(userService).create(any(User.class));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(USER_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, URL + "/1"))
                .andExpect(content().json(JSON.writeValueAsString(EXPECTED_USER), JsonCompareMode.STRICT));
    }

    @Test
    void updatesUser() throws Exception {
        when(userService.update(1L, "German", "german@gmail.com", 30)).thenReturn(true);

        mockMvc.perform(put(URL + "/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("name", "German", "email", "german@gmail.com", "age", 30))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.msg").value("Пользователь успешно обновлён"));
        verify(userService).update(1L, "German", "german@gmail.com", 30);
    }

    @Test
    void deletesUser() throws Exception {
        when(userService.delete(1L)).thenReturn(true);

        mockMvc.perform(delete(URL + "/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.msg").value("Пользователь успешно удалён"));
        verify(userService).delete(1L);
    }

    @Test
    void returnsNotFoundWhenUserIsMissing() throws Exception {
        mockMvc.perform(get(URL + "/{id}", 99L))
                .andExpect(status().isNotFound());
        verify(userService).findById(99L);
    }

    @Test
    void returnsNotFoundWhenUpdatingMissingUser() throws Exception {
        mockMvc.perform(put(URL + "/{id}", 99L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(USER_REQUEST))
                .andExpect(status().isNotFound());
        verify(userService).update(99L, "Maks", "maks@gmail.com", 27);
    }

    @Test
    void returnsNotFoundWhenDeletingMissingUser() throws Exception {
        mockMvc.perform(delete(URL + "/{id}", 99L))
                .andExpect(status().isNotFound());
        verify(userService).delete(99L);
    }

    @Test
    void rejectsCreateWithoutAge() throws Exception {
        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("name", "Maks", "email", "maks@gmail.com"))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void rejectsUpdateWithInvalidAge() throws Exception {
        mockMvc.perform(put(URL + "/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("name", "Maks", "email", "maks@gmail.com", "age", 17))))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void returnsConflictForDuplicateEmail() throws Exception {
        doThrow(new DataIntegrityViolationException("Duplicate email"))
                .when(userService).create(any(User.class));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(USER_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    private User savedUser(User user) {

        ReflectionTestUtils.setField(user, "id", 1L);
        ReflectionTestUtils.setField(user, "createdAt", LocalDateTime.of(2026, 11, 22, 12, 30, 15));
        return user;
    }
}
