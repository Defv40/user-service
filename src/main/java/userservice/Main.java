package userservice;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.CannotCreateTransactionException;
import userservice.entity.User;
import userservice.service.UserService;
import java.util.List;
import java.util.Scanner;

public class Main {
    private static final Logger LOGGER = LoggerFactory.getLogger(Main.class);
    private final Scanner scanner;
    private final UserService userService;

    public Main(Scanner scanner, UserService userService) {
        this.scanner = scanner;
        this.userService = userService;
    }

    public static void main(String[] args) {
        try (var context = new SpringApplicationBuilder(UserServiceApplication.class)
                .web(WebApplicationType.NONE)
                .run(args);
             Scanner scanner = new Scanner(System.in)) {
            new Main(scanner, context.getBean(UserService.class)).run();
        } catch (RuntimeException e) {
            LOGGER.error("Не удалось запустить приложение", e);
            System.err.println("Ошибка запуска. Проверьте PostgreSQL и настройки подключения.");
        }
    }

    private void run() {
        boolean running = true;
        while (running) {
            System.out.println("\n--- USER SERVICE ---");
            System.out.println("1. Создать пользователя");
            System.out.println("2. Найти по ID");
            System.out.println("3. Показать всех");
            System.out.println("4. Изменить пользователя");
            System.out.println("5. Удалить пользователя");
            System.out.println("0. Выход");
            System.out.print("Выберите пункт: ");

            String choice = scanner.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> createUser();
                    case "2" -> findUser();
                    case "3" -> showAllUsers();
                    case "4" -> updateUser();
                    case "5" -> deleteUser();
                    case "0" -> running = false;
                    default -> System.out.println("Нет такого пункта меню.");
                }
            } catch (DataIntegrityViolationException e) {
                System.out.println("Нарушено ограничение базы данных. Возможно, такой email уже используется.");
            } catch (DataAccessResourceFailureException | CannotCreateTransactionException e) {
                System.out.println("Не удалось связаться с PostgreSQL. Проверьте, что сервер работает.");
            } catch (DataAccessException e) {
                LOGGER.error("Ошибка работы с базой данных", e);
                System.out.println("Ошибка работы с базой данных. Подробности записаны в лог.");
            }
        }
        System.out.println("Программа завершена.");
    }

    private void createUser() {
        String name = readNonEmpty("Имя: ");
        String email = readNonEmpty("Email: ");
        int age = readAge();
        User user = new User(name, email, age);
        userService.create(user);
        System.out.println("Создан пользователь с ID: " + user.getId());
    }

    private void findUser() {
        long id = readId();
        User user = userService.findById(id);
        System.out.println(user == null ? "Пользователь не найден." : user);
    }

    private void showAllUsers() {
        List<User> users = userService.findAll();
        if (users.isEmpty()) {
            System.out.println("Пользователей пока нет.");
            return;
        }
        users.forEach(System.out::println);
    }

    private void updateUser() {
        long id = readId();
        if (userService.findById(id) == null) {
            System.out.println("Пользователь не найден.");
            return;
        }
        String name = readNonEmpty("Новое имя: ");
        String email = readNonEmpty("Новый email: ");
        int age = readAge();
        boolean updated = userService.update(id, name, email, age);
        System.out.println(updated ? "Пользователь обновлён." : "Пользователь не найден.");
    }

    private void deleteUser() {
        long id = readId();
        boolean deleted = userService.delete(id);
        System.out.println(deleted ? "Пользователь удалён." : "Пользователь не найден.");
    }

    private String readNonEmpty(String message) {
        while (true) {
            System.out.print(message);
            String value = scanner.nextLine().trim();
            if (!value.isEmpty()) return value;
            System.out.println("Поле не может быть пустым.");
        }
    }

    private long readId() {
        while (true) {
            System.out.print("ID пользователя: ");
            try {
                long id = Long.parseLong(scanner.nextLine().trim());
                if (id > 0) return id;
            } catch (NumberFormatException ignored) {
                // Ниже выведем сообщение и повторим ввод
            }
            System.out.println("Введите положительный числовой ID.");
        }
    }

    private int readAge() {
        while (true) {
            System.out.print("Возраст (18-100): ");
            try {
                int age = Integer.parseInt(scanner.nextLine().trim());
                if (age >= 18 && age <= 100) return age;
            } catch (NumberFormatException ignored) {
                // Ниже выведем сообщение и повторим ввод
            }
            System.out.println("Возраст должен быть числом от 18 до 100.");
        }
    }
}
