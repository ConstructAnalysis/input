package ru.ystu.analysis.input.unit.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.ystu.analysis.input.controller.MarketingController;
import ru.ystu.analysis.input.security.JwtUtils;
import ru.ystu.analysis.input.service.AnalysisService;
import ru.ystu.analysis.input.service.MarketingService;
import ru.ystu.analysis.input.service.PredictionService;

import java.util.Collections;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MarketingController.class)
@AutoConfigureMockMvc(addFilters = false)
class MarketingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MarketingService marketingService;

    @MockitoBean
    private AnalysisService analysisService;

    @MockitoBean
    private PredictionService predictionService;

    @MockitoBean
    private JwtUtils jwtUtils;

    @Test
    void runAnalysisShouldReturnAcceptedAndRequestId() throws Exception {
        UUID requestId = UUID.randomUUID();

        when(analysisService.runFullAnalysis(42L))
                .thenReturn(requestId);

        mockMvc.perform(post("/api/marketing/analyze")
                        .principal(authenticationFor(42L)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.requestId").value(requestId.toString()));
    }

    @Test
    void predictShouldReturnAcceptedAndRequestId() throws Exception {
        UUID requestId = UUID.randomUUID();

        when(predictionService.initiatePrediction(any(), eq(42L)))
                .thenReturn(requestId);

        mockMvc.perform(post("/api/marketing/predict")
                        .principal(authenticationFor(42L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "platformId": 1,
                                  "costs": 100.00
                                }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.requestId").value(requestId.toString()));
    }

    @Test
    void addMarketingDataShouldReturnCreated() throws Exception {
        mockMvc.perform(post("/api/marketing/data")
                        .principal(authenticationFor(42L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {
                                    "platformId": 1,
                                    "reportingMonth": "2026-01-01",
                                    "costs": 100.00,
                                    "salesVolume": 250.00
                                  }
                                ]
                                """))
                .andExpect(status().isCreated());

        verify(marketingService)
                .saveAndProcess(any(), eq(42L));
    }

    @Test
    void getAllDataShouldReturnOk() throws Exception {
        mockMvc.perform(get("/api/marketing/all/data")
                        .principal(authenticationFor(42L)))
                .andExpect(status().isOk());

        verify(marketingService).getAllRecords(42L);
    }

    @Test
    void deleteDataShouldReturnNoContent() throws Exception {
        mockMvc.perform(delete("/api/marketing/all/data/10")
                        .principal(authenticationFor(42L)))
                .andExpect(status().isNoContent());

        verify(marketingService).delete(10L, 42L);
    }

    @Test
    void getPlatformsShouldReturnOk() throws Exception {
        mockMvc.perform(get("/api/marketing/platforms"))
                .andExpect(status().isOk());

        verify(marketingService).getAllPlatforms();
    }

    private UsernamePasswordAuthenticationToken authenticationFor(Long userId) {
        return new UsernamePasswordAuthenticationToken(
                userId.toString(),
                null,
                Collections.emptyList()
        );
    }
}