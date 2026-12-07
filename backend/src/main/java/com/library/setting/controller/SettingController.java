package com.library.setting.controller;

import com.library.setting.dto.SettingResponse;
import com.library.setting.service.SettingService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** F09 settings. Reads are public: the rules page shows them (see {@code PublicEndpoints}). */
@RestController
@RequestMapping("/api/v1/settings")
public class SettingController {

    private final SettingService settingService;

    public SettingController(SettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public List<SettingResponse> list() {
        return settingService.list();
    }

    @GetMapping("/{key}")
    public SettingResponse get(@PathVariable String key) {
        return settingService.get(key);
    }
}
