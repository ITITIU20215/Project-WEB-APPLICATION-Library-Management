package com.library.setting.service;

import com.library.audit.service.AuditService;
import com.library.common.ApiException;
import com.library.common.ValidationException;
import com.library.common.security.CurrentUser;
import com.library.setting.SettingKeys;
import com.library.setting.dto.SettingResponse;
import com.library.setting.entity.Setting;
import com.library.setting.entity.SettingType;
import com.library.setting.repository.SettingRepository;
import com.library.user.repository.UserRepository;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * F09 update of one setting by an Admin. The value is checked against the key's type and range (BR-3),
 * stored in a canonical form ({@code "21"}, {@code "7000"}, {@code "7000.5"}), audited as
 * {@code SETTING_CHANGED {key, from, to}} (BR-5) and dropped from the {@link SettingService#CACHE} once the
 * transaction commits, so a checkout running meanwhile cannot put the old value back.
 */
@Service
@Transactional
public class SettingWriteService {

    static final String NUMBER = "must be a number";
    static final String INTEGER = "must be an integer";
    static final String DECIMALS = "must have at most 2 decimal places";

    private final SettingRepository settings;
    private final UserRepository users;
    private final AuditService audit;
    private final CacheManager cacheManager;

    public SettingWriteService(SettingRepository settings, UserRepository users, AuditService audit,
            CacheManager cacheManager) {
        this.settings = settings;
        this.users = users;
        this.audit = audit;
        this.cacheManager = cacheManager;
    }

    /**
     * @throws ApiException        {@code 404 SETTING_NOT_FOUND} for a key that is not one of the six
     * @throws ValidationException on {@code value} when it is not a number of the key's type and range
     */
    public SettingResponse update(String key, String value, CurrentUser admin) {
        SettingKeys definition = SettingService.definition(key);
        BigDecimal parsed = parse(definition, value);
        Setting setting = settings.lockByKey(definition.key()).orElseThrow(() -> ApiException.notFound(
                "SETTING_NOT_FOUND", "Setting not found: " + definition.key(), Map.of("key", definition.key())));
        String previous = setting.getSettingValue();
        if (sameNumber(previous, parsed)) {
            return SettingResponse.from(setting, definition);
        }
        String stored = parsed.toPlainString();
        setting.setSettingValue(stored);
        setting.setUpdatedBy(users.getReferenceById(admin.id()));
        settings.saveAndFlush(setting);
        audit.record("SETTING_CHANGED", "SETTING", null,
                Map.of("key", definition.key(), "from", previous, "to", stored));
        evictAfterCommit(definition.key());
        return SettingResponse.from(setting, definition);
    }

    /** The value as a number with no trailing zeros, checked against BR-1. */
    static BigDecimal parse(SettingKeys definition, String value) {
        BigDecimal number;
        try {
            number = new BigDecimal(value.trim()).stripTrailingZeros();
        } catch (NumberFormatException | NullPointerException e) {
            throw ValidationException.of("value", NUMBER);
        }
        if (definition.type() == SettingType.INT && number.scale() > 0) {
            throw ValidationException.of("value", INTEGER);
        }
        if (number.scale() > 2) {
            throw ValidationException.of("value", DECIMALS);
        }
        if (number.compareTo(BigDecimal.valueOf(definition.min())) < 0
                || number.compareTo(BigDecimal.valueOf(definition.max())) > 0) {
            throw ValidationException.of("value",
                    "must be between " + definition.min() + " and " + definition.max());
        }
        // In range, so "1E+3" becomes a small "1000" and never a huge number.
        return number.scale() < 0 ? number.setScale(0) : number;
    }

    private static boolean sameNumber(String stored, BigDecimal value) {
        try {
            return new BigDecimal(stored.trim()).compareTo(value) == 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private void evictAfterCommit(String key) {
        Cache cache = cacheManager.getCache(SettingService.CACHE);
        if (cache == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cache.evict(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cache.evict(key);
            }
        });
    }
}
