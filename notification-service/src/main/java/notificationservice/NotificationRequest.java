package notificationservice;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record NotificationRequest(@NotNull Operation operation, @NotBlank @Email String email) {
    public enum Operation {
        CREATED,
        DELETED
    }
}
