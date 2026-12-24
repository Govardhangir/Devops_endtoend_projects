package com.visualpathit.account.controller;

import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class RabbitMqController {

    @Autowired
    private ConnectionFactory connectionFactory;

    @Autowired
    private com.visualpathit.account.service.ProducerService producer;

    @org.springframework.web.bind.annotation.PostMapping("/user/rabbit/publish")
    @org.springframework.web.bind.annotation.ResponseBody
    public String publish(@org.springframework.web.bind.annotation.RequestParam String message) {
        if (message.length() > 4096) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST);
        return producer.produceMessage(message);
    }

    @GetMapping("/user/rabbit")
    public ModelAndView checkRabbitMqStatus() {
        ModelAndView modelAndView = new ModelAndView();
        Connection connection = null;
        try {
            connection = connectionFactory.createConnection();
            modelAndView.setViewName(connection.isOpen() ? "rabbitmq" : "rabbitmq-error");
        } catch (RuntimeException e) {
            modelAndView.setViewName("rabbitmq-error");
        } finally {
            if (connection != null) {
                try {
                    connection.close();
                } catch (RuntimeException ignored) {
                    // Connection cleanup failure does not affect health status rendering.
                }
            }
        }
        return modelAndView;
    }
}
