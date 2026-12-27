package ma.smartcampus.student.messaging;

import ma.smartcampus.common.event.Topics;
import ma.smartcampus.student.service.UserCreatedEventHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "campus.kafka.enabled", havingValue = "true")
public class UserCreatedListener {

    private final UserCreatedEventHandler handler;

    public UserCreatedListener(UserCreatedEventHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(topics = {Topics.USER_CREATED, Topics.USER_ROLE_CHANGED}, groupId = "student-service")
    public void onUserCreated(String message) {
        handler.handle(message);
    }
}
