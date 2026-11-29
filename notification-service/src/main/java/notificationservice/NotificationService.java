package notificationservice;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {
    private final JavaMailSender mailSender;
    private final String from;
    private final String siteName;

    public NotificationService(JavaMailSender mailSender, @Value("${app.mail.from}") String from, @Value("${app.site-name}") String siteName) {
        this.mailSender = mailSender;
        this.from = from;
        this.siteName = siteName.isBlank() ? "ваш сайт" : siteName;
    }

    public void send(NotificationRequest request) {
        String text = switch (request.operation()) {
            case CREATED -> "Здравствуйте! Ваш аккаунт на сайте " + siteName + " был успешно создан.";
            case DELETED -> "Здравствуйте! Ваш аккаунт был удалён.";
        };

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(request.email());
        message.setSubject("Уведомление об аккаунте");
        message.setText(text);
        mailSender.send(message);
    }
}
