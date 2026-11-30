package ru.ystu.analysis.input.unit.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import ru.ystu.analysis.input.dto.data.request.MarketingDataRequestDto;
import ru.ystu.analysis.input.dto.data.response.TrainingTaskDto;
import ru.ystu.analysis.input.dto.marketing.MarketingDataResponseDto;
import ru.ystu.analysis.input.dto.marketing.PlatformResponseDto;
import ru.ystu.analysis.input.mapper.MarketingDataMapper;
import ru.ystu.analysis.input.model.MarketingData;
import ru.ystu.analysis.input.model.Platform;
import ru.ystu.analysis.input.repository.MarketingDataRepository;
import ru.ystu.analysis.input.repository.PlatformRepository;
import ru.ystu.analysis.input.service.MarketingService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarketingServiceTest {

    @Mock
    private MarketingDataRepository marketingDataRepository;

    @Mock
    private MarketingDataMapper marketingMapper;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private PlatformRepository platformRepository;

    @InjectMocks
    private MarketingService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "exchangeName", "marketing.exchange");
        ReflectionTestUtils.setField(service, "routingKey", "train.key");
    }

    @Test
    void saveAndProcessShouldSaveEntitiesAndPublishTrainingTask() {
        MarketingDataRequestDto dto = new MarketingDataRequestDto(
                1L,
                LocalDate.of(2026, 1, 1),
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        MarketingData entity = new MarketingData();
        TrainingTaskDto task = new TrainingTaskDto("TRAIN", List.of());

        when(marketingMapper.toEntityList(List.of(dto), 42L))
                .thenReturn(List.of(entity));
        when(marketingMapper.toTrainingTaskDto(List.of(dto)))
                .thenReturn(task);

        service.saveAndProcess(List.of(dto), 42L);

        verify(marketingDataRepository).saveAll(List.of(entity));
        verify(rabbitTemplate).convertAndSend(
                "marketing.exchange",
                "train.key",
                task
        );
    }

    @Test
    void getAllRecordsShouldMapRecordsOfRequestedUser() {
        MarketingData entity = new MarketingData();
        MarketingDataResponseDto dto = new MarketingDataResponseDto(
                10L,
                "VK",
                LocalDate.of(2026, 1, 1),
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        when(marketingDataRepository.findAllByUserId(42L))
                .thenReturn(List.of(entity));
        when(marketingMapper.toResponseDto(entity))
                .thenReturn(dto);

        List<MarketingDataResponseDto> result =
                service.getAllRecords(42L);

        assertEquals(List.of(dto), result);
        verify(marketingDataRepository).findAllByUserId(42L);
    }

    @Test
    void deleteShouldDeleteRecordOnlyForRequestedUser() {
        service.delete(10L, 42L);

        verify(marketingDataRepository)
                .deleteByIdAndUserId(10L, 42L);
    }

    @Test
    void getAllPlatformsShouldMapPlatforms() {
        Platform platform = new Platform();
        platform.setId(1L);
        platform.setPlatformName("VK");

        PlatformResponseDto dto =
                new PlatformResponseDto(1L, "VK");

        when(platformRepository.findAll())
                .thenReturn(List.of(platform));
        when(marketingMapper.toPlatformDto(platform))
                .thenReturn(dto);

        List<PlatformResponseDto> result =
                service.getAllPlatforms();

        assertEquals(List.of(dto), result);
        verify(platformRepository).findAll();
    }
}
