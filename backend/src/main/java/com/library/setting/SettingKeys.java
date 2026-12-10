package com.library.setting;

import com.library.setting.entity.SettingType;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * The six settings (F09) with their type and allowed range, in the order the API lists them. The rows are
 * in the {@code settings} table (V10); the ranges live here because the table has no columns for them.
 */
public enum SettingKeys {

    LOAN_PERIOD_DAYS("loan.period.days", SettingType.INT, 1, 90),
    LOAN_MAX_ACTIVE("loan.max.active", SettingType.INT, 1, 50),
    LOAN_MAX_RENEWALS("loan.max.renewals", SettingType.INT, 0, 10),
    FINE_PER_DAY("fine.per.day", SettingType.DECIMAL, 0, 1_000_000),
    FINE_BLOCK_THRESHOLD("fine.block.threshold", SettingType.DECIMAL, 0, 10_000_000),
    HOLD_PICKUP_DAYS("hold.pickup.days", SettingType.INT, 1, 14);

    private final String key;
    private final SettingType type;
    private final long min;
    private final long max;

    SettingKeys(String key, SettingType type, long min, long max) {
        this.key = key;
        this.type = type;
        this.min = min;
        this.max = max;
    }

    /** The key as stored and sent, e.g. {@code loan.period.days}. */
    public String key() {
        return key;
    }

    public SettingType type() {
        return type;
    }

    public long min() {
        return min;
    }

    public long max() {
        return max;
    }

    public static Optional<SettingKeys> of(String key) {
        return Arrays.stream(values()).filter(k -> k.key.equals(key)).findFirst();
    }

    public static List<String> keys() {
        return Arrays.stream(values()).map(SettingKeys::key).toList();
    }
}
