package ru.ystu.analysis.input.unit.mapper;

import org.junit.jupiter.api.Test;
import ru.ystu.analysis.input.dto.analysis.AnalysisTaskDto;
import ru.ystu.analysis.input.mapper.AnalysisMapper;
import ru.ystu.analysis.input.model.MarketingData;
import ru.ystu.analysis.input.model.Platform;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnalysisMapperTest {

    @Test
    void toAnalysisTaskDtoShouldMapEveryMarketingRecord() {
        Platform platform = new Platform();
        platform.setPlatformName("VK");

        MarketingData data = new MarketingData();
        data.setPlatform(platform);
        data.setReportingMonth(LocalDate.of(2026, 1, 1));
        data.setCosts(new BigDecimal("100.00"));
        data.setSalesVolume(new BigDecimal("250.00"));

        UUID requestId = UUID.randomUUID();
        AnalysisMapper mapper = new AnalysisMapper();

        AnalysisTaskDto result =
                mapper.toAnalysisTaskDto(
                        List.of(data),
                        requestId,
                        42L
                );

        assertEquals(requestId, result.requestId());
        assertEquals(42L, result.userId());
        assertEquals("FULL_ANALYSIS", result.action());

        assertEquals("VK", result.data().get(0).platform());
        assertEquals("2026-01-01", result.data().get(0).month());
        assertEquals(new BigDecimal("100.00"), result.data().get(0).costs());
        assertEquals(new BigDecimal("250.00"), result.data().get(0).sales());
    }

    @Test
    void toAnalysisTaskDtoShouldReturnEmptyDataForEmptyHistory() {
        UUID requestId = UUID.randomUUID();

        AnalysisTaskDto result =
                new AnalysisMapper().toAnalysisTaskDto(
                        List.of(),
                        requestId,
                        42L
                );

        assertEquals(List.of(), result.data());
    }
}
