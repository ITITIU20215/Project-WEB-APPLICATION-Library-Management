package com.library.setting.dto;

import com.library.setting.SettingKeys;
import com.library.setting.entity.Setting;
import com.library.setting.entity.SettingType;
import com.library.user.entity.User;
import java.time.Instant;
import java.time.ZoneOffset;

/**
 * A setting as {@code /settings} returns it (F09). The value is a string so one DTO fits every type.
 *
 * @param updatedBy who changed it last; {@code null} for the migration defaults
 */
public record SettingResponse(String key, String value, SettingType type, String description, long min,
        long max, Instant updatedAt, UpdatedBy updatedBy) {

    /** {@code { id, fullName }} of the Admin who changed the setting. */
    public record UpdatedBy(Long id, String fullName) {
    }

    public static SettingResponse from(Setting setting, SettingKeys definition) {
        User by = setting.getUpdatedBy();
        return new SettingResponse(setting.getSettingKey(), setting.getSettingValue(), definition.type(),
                setting.getDescription(), definition.min(), definition.max(),
                setting.getUpdatedAt() == null ? null : setting.getUpdatedAt().toInstant(ZoneOffset.UTC),
                by == null ? null : new UpdatedBy(by.getId(), by.getFullName()));
    }
}
