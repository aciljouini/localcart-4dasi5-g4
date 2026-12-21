package tn.esprit.orderservice.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.orderservice.config.RabbitMQConfig;
import tn.esprit.orderservice.entity.OutboxEvent;
import tn.esprit.orderservice.repository.OutboxEventRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduler qui lit les lignes PENDING/FAILED de outbox_events,
 * les publie vers RabbitMQ, puis les marque PUBLISHED ou FAILED.
 *
 * Si RabbitMQ est indisponible, les lignes restent PENDING et seront
 * retraitées au prochain tick. La commande n'est jamais bloquée.
 *
 * Après MAX_RETRIES tentatives consécutives, la ligne passe à DEAD
 * pour inspection manuelle.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxScheduler {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Value("${order.outbox.scheduler.interval-ms:5000}")
    private long intervalMs;

    @Scheduled(fixedDelayString = "${order.outbox.scheduler.interval-ms:5000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events = outboxEventRepository
                .findPendingOrRetryable(OutboxEvent.MAX_RETRIES);

        if (events.isEmpty()) return;

        log.debug("Outbox: {} event(s) to publish", events.size());

        for (OutboxEvent event : events) {
            try {
                rabbitTemplate.convertAndSend(
                        RabbitMQConfig.EXCHANGE,
                        event.getRoutingKey(),
                        event.getPayload()
                );

                event.setStatus(OutboxEvent.OutboxStatus.PUBLISHED);
                event.setPublishedAt(LocalDateTime.now());
                event.setLastError(null);
                log.info("Outbox PUBLISHED: type={}, eventId={}, routingKey={}",
                        event.getEventType(), event.getEventId(), event.getRoutingKey());

            } catch (Exception e) {
                int retries = event.getRetryCount() + 1;
                event.setRetryCount(retries);
                event.setLastError(e.getMessage());

                if (retries >= OutboxEvent.MAX_RETRIES) {
                    event.setStatus(OutboxEvent.OutboxStatus.DEAD);
                    log.error("Outbox DEAD after {} retries: type={}, eventId={}, error={}",
                            retries, event.getEventType(), event.getEventId(), e.getMessage());
                } else {
                    event.setStatus(OutboxEvent.OutboxStatus.FAILED);
                    log.warn("Outbox FAILED (attempt {}/{}): type={}, eventId={}, error={}",
                            retries, OutboxEvent.MAX_RETRIES,
                            event.getEventType(), event.getEventId(), e.getMessage());
                }
            }

            outboxEventRepository.save(event);
        }
    }
}
