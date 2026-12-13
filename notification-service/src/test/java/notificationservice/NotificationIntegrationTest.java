package notificationservice;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

@Testcontainers
class NotificationIntegrationTest {
    private static final String TOPIC = "user-events";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Container
    private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.1.2");

    @Container
    private static final GenericContainer<?> MAILPIT = new GenericContainer<>("axllent/mailpit:v1.27.8")
            .withEnv("MP_SMTP_DISABLE_RDNS", "true")
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/api/v1/messages").forPort(8025));

    private static ConfigurableApplicationContext context;
    private static RestClient http;
    private static String apiUrl;
    private static String mailpitUrl;

    @BeforeAll
    static void startSpring() {
        context = SpringApplication.run(NotificationServiceApplication.class,
                "--spring.cloud.config.enabled=false",
                "--server.address=127.0.0.1",
                "--server.port=0",
                "--spring.kafka.bootstrap-servers=" + KAFKA.getBootstrapServers(),
                "--spring.kafka.consumer.group-id=notification-test",
                "--spring.kafka.consumer.auto-offset-reset=earliest",
                "--app.kafka.topic=" + TOPIC,
                "--spring.mail.host=" + MAILPIT.getHost(),
                "--spring.mail.port=" + MAILPIT.getMappedPort(1025),
                "--spring.mail.username=",
                "--spring.mail.password=",
                "--spring.mail.properties[mail.smtp.auth]=false",
                "--spring.mail.properties[mail.smtp.starttls.enable]=false",
                "--app.mail.from=no-reply@example.com",
                "--app.site-name=");
        String port = context.getEnvironment().getRequiredProperty("local.server.port");
        apiUrl = "http://127.0.0.1:" + port + "/api/notifications";
        mailpitUrl = "http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + "/api/v1";

        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        http = RestClient.builder().requestFactory(requestFactory).build();
    }

    @AfterAll
    static void closeSpring() {
        if (context != null) {
            context.close();
        }
    }

    @ParameterizedTest
    @CsvSource({
            "CREATED, Здравствуйте! Ваш аккаунт на сайте ваш сайт был успешно создан.",
            "DELETED, Здравствуйте! Ваш аккаунт был удалён."
    })
    void sendsEmailFromKafka(String operation, String expectedText) throws Exception {
        String email = "kafka-" + operation + "@example.com";
        String event = JSON.writeValueAsString(Map.of("operation", operation, "email", email));
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafka = context.getBean(KafkaTemplate.class);
        kafka.send(TOPIC, email, event).get(10, TimeUnit.SECONDS);

        assertEmailReceived(email, expectedText);
    }

    @ParameterizedTest
    @CsvSource({
            "CREATED, Здравствуйте! Ваш аккаунт на сайте ваш сайт был успешно создан.",
            "DELETED, Здравствуйте! Ваш аккаунт был удалён."
    })
    void sendsEmailFromApi(String operation, String expectedText) throws Exception {
        String email = "api-" + operation + "@example.com";
        var response = http.post()
                .uri(apiUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("operation", operation, "email", email))
                .retrieve()
                .toBodilessEntity();

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertEmailReceived(email, expectedText);
    }

    private void assertEmailReceived(String email, String expectedText) throws Exception {

        Instant deadline = Instant.now().plusSeconds(20);
        while (Instant.now().isBefore(deadline)) {
            for (JsonNode message : getMailpit("/messages").path("messages")) {
                if (email.equals(message.path("To").path(0).path("Address").asString())) {
                    JsonNode details = getMailpit("/message/" + message.path("ID").asString());
                    assertEquals("Уведомление об аккаунте", details.path("Subject").asString());
                    assertEquals(expectedText, details.path("Text").asString().strip());
                    return;
                }
            }
            Thread.sleep(200);
        }

        fail("Mailpit не получил письмо для " + email);
    }

    private JsonNode getMailpit(String path) {
        return http.get().uri(mailpitUrl + path).retrieve().body(JsonNode.class);
    }
}
