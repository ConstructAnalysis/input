package ru.ystu.analysis.input.integration.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ystu.analysis.input.dto.data.request.MarketingDataRequestDto;
import ru.ystu.analysis.input.dto.data.response.TrainingTaskDto;
import ru.ystu.analysis.input.model.Platform;
import ru.ystu.analysis.input.repository.MarketingDataRepository;
import ru.ystu.analysis.input.repository.PlatformRepository;
import ru.ystu.analysis.input.service.MarketingService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Testcontainers
@Import(MarketingServiceIntegrationTest.RabbitTestConfiguration.class)
class MarketingServiceIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:15-alpine")
                    .withDatabaseName("input_integration_test")
                    .withUsername("test")
                    .withPassword("test");

    @Container
    static RabbitMQContainer rabbit =
            new RabbitMQContainer("rabbitmq:3-management-alpine");

    @DynamicPropertySource
    static void integrationProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);

        registry.add("spring.rabbitmq.host", rabbit::getHost);
        registry.add("spring.rabbitmq.port", rabbit::getAmqpPort);
        registry.add("spring.rabbitmq.username", rabbit::getAdminUsername);
        registry.add("spring.rabbitmq.password", rabbit::getAdminPassword);

        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.liquibase.enabled", () -> "true");
        registry.add("jwt.secret", () ->
                "integration-test-secret-at-least-32-characters-long"
        );
    }

    @Autowired
    private MarketingService marketingService;

    @Autowired
    private MarketingDataRepository marketingDataRepository;

    @Autowired
    private PlatformRepository platformRepository;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    private static final String EXCHANGE = "marketing.exchange";
    private static final String ROUTING_KEY = "train.key";
    private static final String QUEUE = "test.train.queue";

    @TestConfiguration(proxyBeanMethods = false)
    static class RabbitTestConfiguration {

        @Bean
        RabbitAdmin rabbitAdmin(
                org.springframework.amqp.rabbit.connection.ConnectionFactory connectionFactory
        ) {
            return new RabbitAdmin(connectionFactory);
        }
    }

    @BeforeEach
    void prepareEnvironment() {
        marketingDataRepository.deleteAll();
        platformRepository.deleteAll();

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
    void shouldSaveDataAndPublishTrainingMessage() {
        Platform platform = new Platform();
        platform.setPlatformName("TEST_VK");
        platform = platformRepository.saveAndFlush(platform);

        MarketingDataRequestDto request =
                new MarketingDataRequestDto(
                        platform.getId(),
                        LocalDate.of(2026, 1, 1),
                        new BigDecimal("100.00"),
                        new BigDecimal("250.00")
                );

        marketingService.saveAndProcess(
                List.of(request),
                42L
        );

        assertEquals(
                1,
                marketingDataRepository
                        .findAllByUserId(42L)
                        .size()
        );

        TrainingTaskDto task =
                (TrainingTaskDto) rabbitTemplate.receiveAndConvert(
                        QUEUE,
                        TimeUnit.SECONDS.toMillis(5)
                );

        assertNotNull(task);
        assertEquals("TRAIN", task.action());
        assertEquals(1, task.data().size());
        assertEquals(
                platform.getPlatformName(),
                task.data().get(0).platformName()
        );
        assertEquals(
                new BigDecimal("100.00"),
                task.data().get(0).costs()
        );
        assertEquals(
                new BigDecimal("250.00"),
                task.data().get(0).sales()
        );
    }
}