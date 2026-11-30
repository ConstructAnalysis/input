package ru.ystu.analysis.input.integration.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import ru.ystu.analysis.input.model.MarketingData;
import ru.ystu.analysis.input.model.Platform;
import ru.ystu.analysis.input.repository.MarketingDataRepository;
import ru.ystu.analysis.input.repository.PlatformRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MarketingDataRepositoryTest {

    @Container
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:15-alpine")
                    .withDatabaseName("input_integration_test")
                    .withUsername("test")
                    .withPassword("test");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.liquibase.enabled", () -> "true");
    }

    @Autowired
    private MarketingDataRepository marketingDataRepository;

    @Autowired
    private PlatformRepository platformRepository;

    @BeforeEach
    void prepareDatabase() {
        marketingDataRepository.deleteAll();
    }

    @Test
    void shouldSaveAndFindMarketingDataByUser() {
        Platform platform = createPlatform("VK");

        MarketingData data = createMarketingData(
                42L,
                platform,
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        marketingDataRepository.saveAndFlush(data);

        List<MarketingData> result =
                marketingDataRepository.findAllByUserId(42L);

        assertEquals(1, result.size());
        assertEquals(42L, result.get(0).getUserId());
        assertEquals(
                platform.getPlatformName(),
                result.get(0).getPlatform().getPlatformName()
        );
        assertEquals(
                new BigDecimal("100.00"),
                result.get(0).getCosts()
        );
        assertEquals(
                new BigDecimal("250.00"),
                result.get(0).getSalesVolume()
        );
    }

    @Test
    void shouldNotReturnDataOfAnotherUser() {
        Platform platform = createPlatform("TV");

        MarketingData firstUserData = createMarketingData(
                42L,
                platform,
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        MarketingData secondUserData = createMarketingData(
                99L,
                platform,
                new BigDecimal("200.00"),
                new BigDecimal("500.00")
        );

        marketingDataRepository.saveAllAndFlush(
                List.of(firstUserData, secondUserData)
        );

        List<MarketingData> result =
                marketingDataRepository.findAllByUserId(42L);

        assertEquals(1, result.size());
        assertEquals(42L, result.get(0).getUserId());
    }

    @Test
    void shouldDeleteMarketingDataByIdAndUserId() {
        Platform platform = createPlatform("NEWSPAPER");

        MarketingData data = createMarketingData(
                42L,
                platform,
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        MarketingData saved =
                marketingDataRepository.saveAndFlush(data);

        marketingDataRepository.deleteByIdAndUserId(
                saved.getId(),
                42L
        );

        marketingDataRepository.flush();

        assertTrue(
                marketingDataRepository
                        .findById(saved.getId())
                        .isEmpty()
        );
    }

    @Test
    void shouldPreserveDataWhenDeletingWithWrongUserId() {
        Platform platform = createPlatform("PROMOTIONAL");

        MarketingData data = createMarketingData(
                42L,
                platform,
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        MarketingData saved =
                marketingDataRepository.saveAndFlush(data);

        marketingDataRepository.deleteByIdAndUserId(
                saved.getId(),
                99L
        );

        marketingDataRepository.flush();

        assertTrue(
                marketingDataRepository
                        .findById(saved.getId())
                        .isPresent()
        );
    }

    private Platform createPlatform(String platformName) {
        String uniqueSuffix = UUID.randomUUID()
                .toString()
                .substring(0, 8);

        String uniquePlatformName =
                platformName + "_TEST_" + uniqueSuffix;

        Platform platform = new Platform();
        platform.setPlatformName(uniquePlatformName);

        return platformRepository.saveAndFlush(platform);
    }

    private MarketingData createMarketingData(
            Long userId,
            Platform platform,
            BigDecimal costs,
            BigDecimal salesVolume
    ) {
        MarketingData data = new MarketingData();

        data.setUserId(userId);
        data.setPlatform(platform);
        data.setReportingMonth(LocalDate.of(2026, 1, 1));
        data.setCosts(costs);
        data.setSalesVolume(salesVolume);

        return data;
    }
}