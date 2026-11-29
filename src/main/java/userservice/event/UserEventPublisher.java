package userservice.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

@Component
public class UserEventPublisher {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserEventPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String topic;

    public UserEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json,
                              @Value("${app.kafka.topic}") String topic) {
        this.kafka = kafka;
        this.json = json;
        this.topic = topic;
    }

    // Spring вызывает обработчик после успешного коммита PostgreSQL.
    @TransactionalEventListener
    public void publish(UserEvent event) {
        try {
            String message = json.writeValueAsString(event);
            kafka.send(topic, event.email(), message).exceptionally(error -> {
                LOGGER.error("Не удалось отправить событие {} в Kafka", event.operation(), error);
                return null;
            });
        } catch (RuntimeException error) {
            LOGGER.error("Не удалось отправить событие {} в Kafka", event.operation(), error);
        }
    }
}
