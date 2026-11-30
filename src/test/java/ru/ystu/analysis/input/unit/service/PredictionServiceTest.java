package ru.ystu.analysis.input.unit.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import ru.ystu.analysis.input.dto.prediction.request.PredictionRequestDto;
import ru.ystu.analysis.input.dto.prediction.response.PredictionTaskDto;
import ru.ystu.analysis.input.mapper.PredictionMapper;
import ru.ystu.analysis.input.model.output.AnalysisResults;
import ru.ystu.analysis.input.model.output.RequestType;
import ru.ystu.analysis.input.model.output.Status;
import ru.ystu.analysis.input.repository.AnalysisResultsRepository;
import ru.ystu.analysis.input.service.PredictionService;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PredictionServiceTest {

    @Mock
    private AnalysisResultsRepository analysisResultsRepository;

    @Mock
    private PredictionMapper predictionMapper;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private PredictionService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "exchangeName", "marketing.exchange");
        ReflectionTestUtils.setField(service, "routingKey", "predict.key");
    }

    @Test
    void initiatePredictionShouldCreateProcessingRecordAndPublishTask() {
        PredictionRequestDto request =
                new PredictionRequestDto(1L, new BigDecimal("100.00"));

        PredictionTaskDto task =
                new PredictionTaskDto(
                        UUID.randomUUID(),
                        "PREDICT",
                        "VK",
                        new BigDecimal("100.00")
                );

        when(predictionMapper.toPredictionTaskDto(
                eq(request),
                any(UUID.class)
        )).thenAnswer(invocation -> new PredictionTaskDto(
                invocation.getArgument(1),
                "PREDICT",
                "VK",
                new BigDecimal("100.00")
        ));

        UUID requestId = service.initiatePrediction(request, 42L);

        ArgumentCaptor<AnalysisResults> captor =
                ArgumentCaptor.forClass(AnalysisResults.class);

        verify(analysisResultsRepository).save(captor.capture());

        AnalysisResults placeholder = captor.getValue();

        assertEquals(requestId, placeholder.getRequestId());
        assertEquals(42L, placeholder.getUserId());
        assertEquals(Status.PROCESSING, placeholder.getStatus());
        assertEquals(RequestType.PREDICTION, placeholder.getRequestType());
        assertNotNull(placeholder.getCreatedAt());

        verify(rabbitTemplate).convertAndSend(
                eq("marketing.exchange"),
                eq("predict.key"),
                any(PredictionTaskDto.class)
        );
    }
}
