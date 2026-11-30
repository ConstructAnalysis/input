package ru.ystu.analysis.input.unit.mapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.ystu.analysis.input.dto.prediction.request.PredictionRequestDto;
import ru.ystu.analysis.input.dto.prediction.response.PredictionTaskDto;
import ru.ystu.analysis.input.mapper.PredictionMapper;
import ru.ystu.analysis.input.model.Platform;
import ru.ystu.analysis.input.repository.PlatformRepository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PredictionMapperTest {

    @Mock
    private PlatformRepository platformRepository;

    @InjectMocks
    private PredictionMapper mapper;

    @Test
    void toPredictionTaskDtoShouldResolvePlatformName() {
        Platform platform = new Platform();
        platform.setId(1L);
        platform.setPlatformName("VK");

        when(platformRepository.findById(1L))
                .thenReturn(Optional.of(platform));

        PredictionRequestDto request =
                new PredictionRequestDto(1L, new BigDecimal("100.00"));

        UUID requestId = UUID.randomUUID();

        PredictionTaskDto result =
                mapper.toPredictionTaskDto(request, requestId);

        assertEquals(requestId, result.requestId());
        assertEquals("PREDICT", result.action());
        assertEquals("VK", result.platformName());
        assertEquals(new BigDecimal("100.00"), result.costs());

        verify(platformRepository).findById(1L);
    }

    @Test
    void toPredictionTaskDtoShouldThrowForUnknownPlatform() {
        when(platformRepository.findById(999L))
                .thenReturn(Optional.empty());

        PredictionRequestDto request =
                new PredictionRequestDto(999L, new BigDecimal("100.00"));

        assertThrows(
                RuntimeException.class,
                () -> mapper.toPredictionTaskDto(request, UUID.randomUUID())
        );
    }
}
