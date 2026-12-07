package com.library.setting.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.library.common.ApiException;
import com.library.common.ValidationException;
import com.library.common.security.CurrentUser;
import com.library.setting.dto.SettingResponse;
import com.library.setting.entity.SettingType;
import com.library.setting.service.SettingService;
import com.library.setting.service.SettingWriteService;
import com.library.support.ImportSecurityConfig;
import com.library.support.WithLibraryUser;
import com.library.user.entity.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** R-05 and F09: settings are public to read (the rules page); only an Admin changes them. */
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

    @MockitoBean
    private SettingWriteService writeService;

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

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void anAdminChangesASetting() throws Exception {
        when(writeService.update("loan.period.days", "21", new CurrentUser(1L, Role.ADMIN))).thenReturn(PERIOD);

        mockMvc.perform(put("/api/v1/settings/loan.period.days").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \"21\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value("21"))
                .andExpect(jsonPath("$.updatedBy.id").value(1));
    }

    @Test
    @WithLibraryUser(id = 1, role = Role.ADMIN)
    void badValuesAndUnknownKeysAreRefused() throws Exception {
        when(writeService.update(eq("loan.period.days"), eq("0"), any()))
                .thenThrow(ValidationException.of("value", "must be between 1 and 90"));
        when(writeService.update(eq("nope"), any(), any())).thenThrow(ApiException.notFound("SETTING_NOT_FOUND",
                "Setting not found: nope", Map.of("key", "nope")));

        mockMvc.perform(put("/api/v1/settings/loan.period.days").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("value"));
        mockMvc.perform(put("/api/v1/settings/loan.period.days").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \"0\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("value"))
                .andExpect(jsonPath("$.fieldErrors[0].message").value("must be between 1 and 90"));
        mockMvc.perform(put("/api/v1/settings/nope").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \"3\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SETTING_NOT_FOUND"));
    }

    @Test
    @WithLibraryUser(id = 2, role = Role.LIBRARIAN)
    void aLibrarianIs403() throws Exception {
        mockMvc.perform(put("/api/v1/settings/loan.period.days").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \"21\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(writeService);
    }

    @Test
    void aGuestIs401() throws Exception {
        mockMvc.perform(put("/api/v1/settings/loan.period.days").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\": \"21\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(writeService);
    }
}
