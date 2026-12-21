package tn.esprit.reviewservice.producer;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import tn.esprit.reviewservice.config.RabbitMQConfig;

/**
 * Producer RabbitMQ (comme JobProducer dans l'atelier) :
 * publie l'événement ReviewPosted, sous forme de texte, dans reviewQueue.
 */
@Service
public class ReviewProducer {

    private final RabbitTemplate rabbitTemplate;

    public ReviewProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void envoyerReviewPosted(String message) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.REVIEW_QUEUE, message);
        System.out.println("ReviewPosted envoyé à RabbitMQ : " + message);
    }
}
