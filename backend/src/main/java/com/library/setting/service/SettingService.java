package com.library.setting.service;

import com.library.common.ApiException;
import com.library.setting.SettingKeys;
import com.library.setting.dto.SettingResponse;
import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * F09 settings (R-05): the API reads, and typed values for other features ({@code getInt}, {@code getDecimal})
 * cached in {@code "settings"} so a checkout does not read the table each time. The update (F09-01) evicts
 * the cache.
 */
@Service
@Transactional(readOnly = true)
public class SettingService {

    /** The cache of typed values; one instance, so an in-memory cache is enough. */
    public static final String CACHE = "settings";

    private final SettingRepository settings;

    public SettingService(SettingRepository settings) {
        this.settings = settings;
    }

    /** The six settings, in {@link SettingKeys} order. */
    public List<SettingResponse> list() {
        Map<String, Setting> byKey = settings.findAllWithUpdatedBy().stream()
                .collect(Collectors.toMap(Setting::getSettingKey, Function.identity()));
        return Arrays.stream(SettingKeys.values())
                .filter(k -> byKey.containsKey(k.key()))
                .map(k -> SettingResponse.from(byKey.get(k.key()), k))
                .toList();
    }

    /** @throws ApiException {@code 404 SETTING_NOT_FOUND} for a key that is not one of the six */
    public SettingResponse get(String key) {
        SettingKeys definition = definition(key);
        return SettingResponse.from(require(definition), definition);
    }

    /** The value of an {@code INT} setting, e.g. {@code getInt(SettingKeys.LOAN_PERIOD_DAYS)}. */
    @Cacheable(cacheNames = CACHE, key = "#key.key()")
    public int getInt(SettingKeys key) {
        return Integer.parseInt(require(key).getSettingValue().trim());
    }

    /** The value of a {@code DECIMAL} setting, e.g. {@code getDecimal(SettingKeys.FINE_PER_DAY)}. */
    @Cacheable(cacheNames = CACHE, key = "#key.key()")
    public BigDecimal getDecimal(SettingKeys key) {
        return new BigDecimal(require(key).getSettingValue().trim());
    }

    static SettingKeys definition(String key) {
        return SettingKeys.of(key).orElseThrow(() -> ApiException.notFound("SETTING_NOT_FOUND",
                "Setting not found: " + key, Map.of("key", String.valueOf(key))));
    }

    private Setting require(SettingKeys definition) {
        return settings.findWithUpdatedBy(definition.key()).orElseThrow(() -> ApiException.notFound(
                "SETTING_NOT_FOUND", "Setting not found: " + definition.key(), Map.of("key", definition.key())));
    }
}
