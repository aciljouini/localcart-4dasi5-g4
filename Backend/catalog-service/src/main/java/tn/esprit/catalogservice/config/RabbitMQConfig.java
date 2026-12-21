package tn.esprit.catalogservice.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.esprit.catalogservice.event.EventTypes;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "localcart.events";
    /** Exchange de MS3 Commandes (order-service) : c'est là qu'il publie ses événements. */
    public static final String ORDER_EXCHANGE = "order.events";
    public static final String ORDER_CONFIRMED_KEY = "order.confirmed";
    public static final String ORDER_CANCELLED_KEY = "order.cancelled";

    public static final String DLX = "localcart.events.dlx";
    public static final String STOCK_QUEUE = "catalogue.stock.update";
    public static final String RATING_QUEUE = "catalogue.rating.update";
    public static final String DLQ = "catalogue.dlq";

    @Bean
    public TopicExchange eventsExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
    }

    /** Même nom, même type et durable comme chez MS3 : peu importe qui démarre en premier. */
    @Bean
    public TopicExchange orderEventsExchange() {
        return ExchangeBuilder.topicExchange(ORDER_EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DLX).durable(true).build();
    }

    @Bean
    public Queue stockQueue() {
        return QueueBuilder.durable(STOCK_QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
    }

    @Bean
    public Queue ratingQueue() {
        return QueueBuilder.durable(RATING_QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(DLQ).build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding orderConfirmedBinding() {
        return BindingBuilder.bind(stockQueue()).to(eventsExchange()).with(EventTypes.ORDER_CONFIRMED);
    }

    @Bean
    public Binding orderCancelledBinding() {
        return BindingBuilder.bind(stockQueue()).to(eventsExchange()).with(EventTypes.ORDER_CANCELLED);
    }

    /** order.confirmed (MS3) -> catalogue.stock.update */
    @Bean
    public Binding ms3OrderConfirmedBinding() {
        return BindingBuilder.bind(stockQueue()).to(orderEventsExchange()).with(ORDER_CONFIRMED_KEY);
    }

    /** order.cancelled (MS3) -> catalogue.stock.update (même file : l'ordre est gardé) */
    @Bean
    public Binding ms3OrderCancelledBinding() {
        return BindingBuilder.bind(stockQueue()).to(orderEventsExchange()).with(ORDER_CANCELLED_KEY);
    }

    @Bean
    public Binding reviewPostedBinding() {
        return BindingBuilder.bind(ratingQueue()).to(eventsExchange()).with(EventTypes.REVIEW_POSTED);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(DLQ);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}