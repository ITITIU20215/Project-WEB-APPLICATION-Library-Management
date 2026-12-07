package com.library.setting.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.setting.dto.SettingResponse;
import com.library.setting.entity.SettingType;
import com.library.setting.service.SettingService;
import com.library.support.ImportSecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** R-05: settings are public to read (the rules page). */
@WebMvcTest(SettingController.class)
@ImportSecurityConfig
class SettingControllerTest {

    private static final SettingResponse PERIOD = new SettingResponse("loan.period.days", "21", SettingType.INT,
            "Number of days a loan lasts", 1, 90, Instant.parse("2026-12-03T02:00:00Z"),
            new SettingResponse.UpdatedBy(1L, "System Administrator"));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SettingService settingService;

    @Test
    void aGuestListsTheSettings() throws Exception {
        when(settingService.list()).thenReturn(List.of(PERIOD));

        mockMvc.perform(get("/api/v1/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].key").value("loan.period.days"))
                .andExpect(jsonPath("$[0].value").value("21"))
                .andExpect(jsonPath("$[0].type").value("INT"))
                .andExpect(jsonPath("$[0].min").value(1))
                .andExpect(jsonPath("$[0].max").value(90))
                .andExpect(jsonPath("$[0].updatedBy.fullName").value("System Administrator"));
    }

    @Test
    void aGuestReadsOneSettingWithDotsInItsKey() throws Exception {
        when(settingService.get("loan.period.days")).thenReturn(PERIOD);
        when(settingService.get("nope")).thenThrow(ApiException.notFound("SETTING_NOT_FOUND",
                "Setting not found: nope", Map.of("key", "nope")));

        mockMvc.perform(get("/api/v1/settings/loan.period.days"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedAt").value("2026-12-03T02:00:00Z"));
        mockMvc.perform(get("/api/v1/settings/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SETTING_NOT_FOUND"));
    }
}
