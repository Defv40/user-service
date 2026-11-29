package notificationservice;

import jakarta.validation.Validator;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class UserEventListener {
    private final NotificationService notifications;
    private final JsonMapper json;
    private final Validator validator;

    public UserEventListener(NotificationService notifications, JsonMapper json, Validator validator) {
        this.notifications = notifications;
        this.json = json;
        this.validator = validator;
    }

    @KafkaListener(topics = "${app.kafka.topic}")
    public void receive(String message) {
        NotificationRequest request;
        try {
            request = json.readValue(message, NotificationRequest.class);
        } catch (JacksonException error) {
            throw new MessageConversionException("Событие пользователя содержит некорректный JSON", error);
        }

        if (request == null || !validator.validate(request).isEmpty()) {
            throw new MessageConversionException("Событие пользователя должно содержать операцию и корректный email");
        }

        notifications.send(request);
    }
}
