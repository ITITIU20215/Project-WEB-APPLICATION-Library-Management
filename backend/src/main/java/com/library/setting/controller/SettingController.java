package com.library.setting.controller;

import com.library.common.security.CurrentUser;
import com.library.setting.dto.SettingResponse;
import com.library.setting.dto.UpdateSettingRequest;
import com.library.setting.service.SettingService;
import com.library.setting.service.SettingWriteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * F09 settings. Reads are public: the rules page shows them (see {@code PublicEndpoints}). Only an Admin
 * changes them.
 */
@RestController
@RequestMapping("/api/v1/settings")
public class SettingController {

    private final SettingService settingService;
    private final SettingWriteService writeService;

    public SettingController(SettingService settingService, SettingWriteService writeService) {
        this.settingService = settingService;
        this.writeService = writeService;
    }

    @GetMapping
    public List<SettingResponse> list() {
        return settingService.list();
    }

    @GetMapping("/{key}")
    public SettingResponse get(@PathVariable String key) {
        return settingService.get(key);
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasRole('ADMIN')")
    public SettingResponse update(@PathVariable String key, @Valid @RequestBody UpdateSettingRequest request,
            @AuthenticationPrincipal CurrentUser me) {
        return writeService.update(key, request.value(), me);
    }
}
