package com.visualpathit.account.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.visualpathit.account.controller.RabbitMqController;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.test.util.ReflectionTestUtils;

class MessagingConfigTest {

    @Test
    void configuresTlsAndPublisherConfirmsWhenEnabled() {
        var config = new MessagingConfig();
        ReflectionTestUtils.setField(config, "tls", true);

        CachingConnectionFactory factory = config.connectionFactory(
            "broker.example.invalid", 5671, "vprofile", "synthetic-password"
        );
        try {
            assertTrue(factory.getRabbitConnectionFactory().isSSL());
            assertTrue(factory.isPublisherReturns());
            assertTrue(factory.isPublisherConfirms());
            assertEquals("broker.example.invalid", factory.getHost());
            assertEquals(5671, factory.getPort());
        } finally {
            factory.destroy();
        }
    }

    @Test
    void disablesTlsWhenFalseForLocalStack() {
        var config = new MessagingConfig();
        ReflectionTestUtils.setField(config, "tls", false);

        CachingConnectionFactory factory = config.connectionFactory(
            "rmq01", 5672, "vprofile", "synthetic-password"
        );
        try {
            assertFalse(factory.getRabbitConnectionFactory().isSSL());
        } finally {
            factory.destroy();
        }
    }

    @Test
    void rabbitMqControllerUsesManagedConnectionFactoryAndHandlesErrors() {
        ConnectionFactory factory = mock(ConnectionFactory.class);
        Connection openConnection = mock(Connection.class);
        when(openConnection.isOpen()).thenReturn(true);
        when(factory.createConnection()).thenReturn(openConnection);

        var controller = new RabbitMqController();
        ReflectionTestUtils.setField(controller, "connectionFactory", factory);

        var okView = controller.checkRabbitMqStatus();
        assertEquals("rabbitmq", okView.getViewName());
        verify(openConnection).close();

        when(factory.createConnection()).thenThrow(new AmqpConnectException(new RuntimeException("broker down")));
        var errView = controller.checkRabbitMqStatus();
        assertEquals("rabbitmq-error", errView.getViewName());
    }
}

