package com.visualpathit.account.service;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.stereotype.Service;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class ProducerServiceImpl implements ProducerService {
    private final RabbitTemplate rabbit;
    public ProducerServiceImpl(RabbitTemplate rabbit) { this.rabbit = rabbit; }
    @Override public String produceMessage(String message) {
        var correlation = new CorrelationData(UUID.randomUUID().toString());
        rabbit.convertAndSend("messages", "", message, correlation);
        try {
            if (!correlation.getFuture().get(5, TimeUnit.SECONDS).ack() || correlation.getReturned() != null)
                throw new IllegalStateException("Broker did not accept message");
            return "Message accepted";
        } catch (Exception ex) { throw new IllegalStateException("Message delivery failed"); }
    }
}
