package com.visualpathit.account.config;
import org.springframework.amqp.core.*;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;

@Configuration
@EnableRabbit
public class MessagingConfig {
    @Value("${rabbitmq.tls:false}")
    private boolean tls;

    @Bean public CachingConnectionFactory connectionFactory(@Value("${rabbitmq.address}") String host,
            @Value("${rabbitmq.port}") int port, @Value("${rabbitmq.username}") String username,
            @Value("${rabbitmq.password}") String password) {
        var factory = new CachingConnectionFactory(host, port);
        factory.setUsername(username); factory.setPassword(password);
        factory.setConnectionTimeout(5000);

        if (tls) {
            try {
                var rabbit = factory.getRabbitConnectionFactory();
                rabbit.useSslProtocol(
                    javax.net.ssl.SSLContext.getDefault()
                );
                rabbit.enableHostnameVerification();
            } catch (java.security.GeneralSecurityException ex) {
                throw new IllegalStateException(
                    "Cannot initialize RabbitMQ TLS", ex
                );
            }
        }
        factory.setPublisherConfirmType(CachingConnectionFactory.ConfirmType.CORRELATED);
        factory.setPublisherReturns(true);
        return factory;
    }
    @Bean public RabbitAdmin rabbitAdmin(CachingConnectionFactory factory) { return new RabbitAdmin(factory); }
    @Bean public RabbitTemplate amqpTemplate(CachingConnectionFactory factory) {
        var template = new RabbitTemplate(factory); template.setMandatory(true); return template;
    }
    @Bean public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(CachingConnectionFactory factory) {
        var listener = new SimpleRabbitListenerContainerFactory(); listener.setConnectionFactory(factory);
        listener.setConcurrentConsumers(1); listener.setMaxConcurrentConsumers(3); listener.setPrefetchCount(10);
        return listener;
    }
    @Bean public FanoutExchange messagesExchange() { return new FanoutExchange("messages", true, false); }
    @Bean public Queue messagesQueue() { return new Queue("vprofile.messages", true); }
    @Bean public Binding messagesBinding(Queue messagesQueue, FanoutExchange messagesExchange) {
        return BindingBuilder.bind(messagesQueue).to(messagesExchange);
    }
}
