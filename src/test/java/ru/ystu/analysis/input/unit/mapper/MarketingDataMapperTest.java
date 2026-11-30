package ru.ystu.analysis.input.unit.mapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ystu.analysis.input.dto.data.request.MarketingDataRequestDto;
import ru.ystu.analysis.input.dto.data.response.TrainingTaskDto;
import ru.ystu.analysis.input.mapper.MarketingDataMapper;
import ru.ystu.analysis.input.model.MarketingData;
import ru.ystu.analysis.input.model.Platform;
import ru.ystu.analysis.input.repository.PlatformRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MarketingDataMapperTest {

    @Mock
    private PlatformRepository platformRepository;

    @InjectMocks
    private MarketingDataMapper mapper;

    @Test
    void toTrainingTaskDtoShouldResolvePlatformName() {
        Platform platform = new Platform();
        platform.setId(1L);
        platform.setPlatformName("VK");

        when(platformRepository.findAll())
                .thenReturn(List.of(platform));

        MarketingDataRequestDto dto = new MarketingDataRequestDto(
                1L,
                LocalDate.of(2026, 1, 1),
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        TrainingTaskDto result =
                mapper.toTrainingTaskDto(List.of(dto));

        assertEquals("TRAIN", result.action());
        assertEquals("VK", result.data().get(0).platformName());
        assertEquals(new BigDecimal("100.00"), result.data().get(0).costs());
        assertEquals(new BigDecimal("250.00"), result.data().get(0).sales());
    }

    @Test
    void toTrainingTaskDtoShouldUseUnknownForMissingPlatform() {
        when(platformRepository.findAll())
                .thenReturn(List.of());

        MarketingDataRequestDto dto = new MarketingDataRequestDto(
                999L,
                LocalDate.of(2026, 1, 1),
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        TrainingTaskDto result =
                mapper.toTrainingTaskDto(List.of(dto));

        assertEquals("Unknown", result.data().get(0).platformName());
    }

    @Test
    void toEntityShouldSetAllFieldsAndUserId() {
        Platform platform = new Platform();
        platform.setId(1L);
        platform.setPlatformName("VK");

        when(platformRepository.getReferenceById(1L))
                .thenReturn(platform);

        MarketingDataRequestDto dto = new MarketingDataRequestDto(
                1L,
                LocalDate.of(2026, 1, 1),
                new BigDecimal("100.00"),
                new BigDecimal("250.00")
        );

        MarketingData entity =
                mapper.toEntity(dto, 42L);

        assertEquals(42L, entity.getUserId());
        assertEquals(platform, entity.getPlatform());
        assertEquals(dto.reportingMonth(), entity.getReportingMonth());
        assertEquals(dto.costs(), entity.getCosts());
        assertEquals(dto.salesVolume(), entity.getSalesVolume());

        verify(platformRepository).getReferenceById(1L);
    }
}
