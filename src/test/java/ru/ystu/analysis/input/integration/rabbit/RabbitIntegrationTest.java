package ru.ystu.analysis.input.integration.rabbit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ystu.analysis.input.dto.data.response.TrainRecordDto;
import ru.ystu.analysis.input.dto.data.response.TrainingTaskDto;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@Testcontainers
@SpringJUnitConfig(RabbitIntegrationTest.RabbitTestConfiguration.class)
class RabbitIntegrationTest {

    @Container
    static RabbitMQContainer rabbit =
            new RabbitMQContainer("rabbitmq:3-management-alpine");

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    private static final String EXCHANGE = "marketing.integration.exchange";
    private static final String ROUTING_KEY = "train.integration.key";
    private static final String QUEUE = "train.integration.queue";

    @Configuration
    static class RabbitTestConfiguration {

        @Bean
        ConnectionFactory connectionFactory() {
            CachingConnectionFactory factory =
                    new CachingConnectionFactory(
                            rabbit.getHost(),
                            rabbit.getAmqpPort()
                    );

            factory.setUsername(rabbit.getAdminUsername());
            factory.setPassword(rabbit.getAdminPassword());

            return factory;
        }

        @Bean
        RabbitTemplate rabbitTemplate(
                ConnectionFactory connectionFactory
        ) {
            RabbitTemplate template =
                    new RabbitTemplate(connectionFactory);

            template.setMessageConverter(
                    new Jackson2JsonMessageConverter()
            );

            return template;
        }

        @Bean
        RabbitAdmin rabbitAdmin(
                ConnectionFactory connectionFactory
        ) {
            return new RabbitAdmin(connectionFactory);
        }
    }

    @BeforeEach
    void declareExchangeQueueAndBinding() {
        DirectExchange exchange =
                new DirectExchange(EXCHANGE, true, false);

        Queue queue =
                new Queue(QUEUE, true, false, false);

        rabbitAdmin.declareExchange(exchange);
        rabbitAdmin.declareQueue(queue);

        rabbitAdmin.declareBinding(
                BindingBuilder.bind(queue)
                        .to(exchange)
                        .with(ROUTING_KEY)
        );
    }

    @Test
    void shouldPublishAndReceiveTrainingTaskAsJson() {
        TrainingTaskDto message = new TrainingTaskDto(
                "TRAIN",
                List.of(
                        new TrainRecordDto(
                                "VK",
                                new BigDecimal("100.00"),
                                new BigDecimal("250.00")
                        )
                )
        );

        rabbitTemplate.convertAndSend(
                EXCHANGE,
                ROUTING_KEY,
                message
        );

        TrainingTaskDto received =
                (TrainingTaskDto) rabbitTemplate.receiveAndConvert(
                        QUEUE,
                        TimeUnit.SECONDS.toMillis(5)
                );

        assertNotNull(received);
        assertEquals("TRAIN", received.action());
        assertEquals(1, received.data().size());
        assertEquals("VK", received.data().get(0).platformName());
        assertEquals(
                new BigDecimal("100.00"),
                received.data().get(0).costs()
        );
    }
}