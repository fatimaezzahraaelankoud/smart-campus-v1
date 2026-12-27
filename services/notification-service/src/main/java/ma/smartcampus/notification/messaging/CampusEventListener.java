package ma.smartcampus.notification.messaging;

import ma.smartcampus.common.event.Topics;
import ma.smartcampus.notification.service.CampusEventNotificationHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "campus.kafka.enabled", havingValue = "true")
public class CampusEventListener {

    private final CampusEventNotificationHandler handler;

    public CampusEventListener(CampusEventNotificationHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(topics = {Topics.USER_CREATED, Topics.EVENT_REGISTRATION_PROMOTED,
            Topics.COURSE_ANNOUNCEMENT},
            groupId = "notification-service")
    public void onCampusEvent(String message) {
        handler.handle(message);
    }
}
