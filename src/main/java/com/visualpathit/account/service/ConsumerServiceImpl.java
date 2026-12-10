package com.visualpathit.account.service;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class ConsumerServiceImpl implements ConsumerService {
    @Override
    @RabbitListener(queues = "vprofile.messages")
    public void consumerMessage(byte[] data) {
        // Demonstration consumer: acknowledge receipt without logging the message contents.
        org.slf4j.LoggerFactory.getLogger(getClass()).info("RabbitMQ message received ({} bytes)", data.length);
    }
}
