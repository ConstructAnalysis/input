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
import ru.ystu.analysis.input.dto.analysis.AnalysisTaskDto;
import ru.ystu.analysis.input.mapper.AnalysisMapper;
import ru.ystu.analysis.input.model.MarketingData;
import ru.ystu.analysis.input.model.output.AnalysisResults;
import ru.ystu.analysis.input.model.output.RequestType;
import ru.ystu.analysis.input.model.output.Status;
import ru.ystu.analysis.input.repository.AnalysisResultsRepository;
import ru.ystu.analysis.input.repository.MarketingDataRepository;
import ru.ystu.analysis.input.service.AnalysisService;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalysisServiceTest {

    private static final Long USER_ID = 42L;
    private static final String EXCHANGE_NAME = "marketing.exchange";
    private static final String ROUTING_KEY = "analysis.key";

    @Mock
    private MarketingDataRepository marketingDataRepository;

    @Mock
    private AnalysisResultsRepository analysisResultsRepository;

    @Mock
    private AnalysisMapper analysisMapper;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private AnalysisService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
                service,
                "exchangeName",
                EXCHANGE_NAME
        );

        ReflectionTestUtils.setField(
                service,
                "routingKey",
                ROUTING_KEY
        );
    }

    @Test
    void runFullAnalysisShouldCreateProcessingRecordAndPublishTask() {
        MarketingData marketingData = new MarketingData();
        List<MarketingData> marketingDataList = List.of(marketingData);

        when(marketingDataRepository.findAllByUserId(USER_ID))
                .thenReturn(marketingDataList);

        when(analysisMapper.toAnalysisTaskDto(
                eq(marketingDataList),
                any(UUID.class),
                eq(USER_ID)
        )).thenAnswer(invocation -> {
            UUID requestId = invocation.getArgument(1);

            return new AnalysisTaskDto(
                    requestId,
                    USER_ID,
                    "FULL_ANALYSIS",
                    List.of()
            );
        });

        UUID requestId = service.runFullAnalysis(USER_ID);

        ArgumentCaptor<AnalysisResults> resultsCaptor =
                ArgumentCaptor.forClass(AnalysisResults.class);

        verify(analysisResultsRepository)
                .save(resultsCaptor.capture());

        AnalysisResults savedResult = resultsCaptor.getValue();

        assertEquals(requestId, savedResult.getRequestId());
        assertEquals(USER_ID, savedResult.getUserId());
        assertEquals(Status.PROCESSING, savedResult.getStatus());
        assertEquals(RequestType.ANALYSIS, savedResult.getRequestType());
        assertNotNull(savedResult.getCreatedAt());

        verify(marketingDataRepository)
                .findAllByUserId(USER_ID);

        verify(analysisMapper)
                .toAnalysisTaskDto(
                        eq(marketingDataList),
                        eq(requestId),
                        eq(USER_ID)
                );

        verify(rabbitTemplate)
                .convertAndSend(
                        eq(EXCHANGE_NAME),
                        eq(ROUTING_KEY),
                        any(AnalysisTaskDto.class)
                );
    }

    @Test
    void runFullAnalysisShouldReturnGeneratedRequestId() {
        List<MarketingData> marketingDataList = List.of();

        when(marketingDataRepository.findAllByUserId(USER_ID))
                .thenReturn(marketingDataList);

        when(analysisMapper.toAnalysisTaskDto(
                eq(marketingDataList),
                any(UUID.class),
                eq(USER_ID)
        )).thenAnswer(invocation -> {
            UUID requestId = invocation.getArgument(1);

            return new AnalysisTaskDto(
                    requestId,
                    USER_ID,
                    "FULL_ANALYSIS",
                    List.of()
            );
        });

        UUID requestId = service.runFullAnalysis(USER_ID);

        assertNotNull(requestId);

        verify(analysisResultsRepository)
                .save(any(AnalysisResults.class));

        verify(rabbitTemplate)
                .convertAndSend(
                        eq(EXCHANGE_NAME),
                        eq(ROUTING_KEY),
                        any(AnalysisTaskDto.class)
                );
    }
}