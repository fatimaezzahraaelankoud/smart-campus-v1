package ma.smartcampus.auth.service;

import ma.smartcampus.auth.domain.OutboxEvent;
import ma.smartcampus.auth.repository.OutboxEventRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "campus.kafka.enabled", havingValue = "true")
public class OutboxPublisher {

    private final OutboxEventRepository outbox;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outbox, KafkaTemplate<String, String> kafkaTemplate) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${campus.kafka.outbox-poll-interval:1000}")
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : outbox.findPending(PageRequest.of(0, 100))) {
            publish(event);
            event.markPublished();
        }
    }

    private void publish(OutboxEvent event) {
        try {
            kafkaTemplate.send(event.getTopic(), event.getAggregateKey(), event.getPayload())
                    .get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Publication Kafka interrompue", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Publication Kafka échouée pour " + event.getTopic(), e);
        }
    }
}
