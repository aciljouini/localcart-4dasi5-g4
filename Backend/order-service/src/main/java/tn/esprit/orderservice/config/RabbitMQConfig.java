package tn.esprit.orderservice.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ pour MS3 order-service.
 *
 * Exchange principal : order.events (topic)
 *
 * Routing keys publiées :
 *   order.confirmed        → OrderConfirmed
 *   order.shipped          → OrderShipped
 *   order.cancelled        → OrderCancelled
 *   payment.completed      → PaymentCompleted
 *   payment.failed         → PaymentFailed
 *
 * Queues durables créées pour faciliter les tests locaux
 * (chaque consommateur crée ses propres en production).
 */
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "order.events";

    // Routing keys
    public static final String RK_ORDER_CONFIRMED   = "order.confirmed";
    public static final String RK_ORDER_SHIPPED     = "order.shipped";
    public static final String RK_ORDER_CANCELLED   = "order.cancelled";
    public static final String RK_PAYMENT_COMPLETED = "payment.completed";
    public static final String RK_PAYMENT_FAILED    = "payment.failed";

    // Queues de démonstration / test
    public static final String Q_ORDER_CONFIRMED   = "order.confirmed.queue";
    public static final String Q_ORDER_SHIPPED     = "order.shipped.queue";
    public static final String Q_ORDER_CANCELLED   = "order.cancelled.queue";
    public static final String Q_PAYMENT_COMPLETED = "payment.completed.queue";
    public static final String Q_PAYMENT_FAILED    = "payment.failed.queue";

    // ── Exchange ────────────────────────────────────────────────────────────

    @Bean
    public TopicExchange orderEventsExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
    }

    // ── Queues durables ─────────────────────────────────────────────────────

    @Bean public Queue orderConfirmedQueue()   { return QueueBuilder.durable(Q_ORDER_CONFIRMED).build();   }
    @Bean public Queue orderShippedQueue()     { return QueueBuilder.durable(Q_ORDER_SHIPPED).build();     }
    @Bean public Queue orderCancelledQueue()   { return QueueBuilder.durable(Q_ORDER_CANCELLED).build();   }
    @Bean public Queue paymentCompletedQueue() { return QueueBuilder.durable(Q_PAYMENT_COMPLETED).build(); }
    @Bean public Queue paymentFailedQueue()    { return QueueBuilder.durable(Q_PAYMENT_FAILED).build();    }

    // ── Bindings ────────────────────────────────────────────────────────────

    @Bean
    public Binding bindOrderConfirmed(Queue orderConfirmedQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderConfirmedQueue).to(orderEventsExchange).with(RK_ORDER_CONFIRMED);
    }

    @Bean
    public Binding bindOrderShipped(Queue orderShippedQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderShippedQueue).to(orderEventsExchange).with(RK_ORDER_SHIPPED);
    }

    @Bean
    public Binding bindOrderCancelled(Queue orderCancelledQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderCancelledQueue).to(orderEventsExchange).with(RK_ORDER_CANCELLED);
    }

    @Bean
    public Binding bindPaymentCompleted(Queue paymentCompletedQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(paymentCompletedQueue).to(orderEventsExchange).with(RK_PAYMENT_COMPLETED);
    }

    @Bean
    public Binding bindPaymentFailed(Queue paymentFailedQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(paymentFailedQueue).to(orderEventsExchange).with(RK_PAYMENT_FAILED);
    }

    // ── Jackson converter ────────────────────────────────────────────────────

    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }
}
