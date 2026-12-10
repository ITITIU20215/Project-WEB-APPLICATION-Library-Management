package com.library.setting.repository;

import com.library.setting.entity.Setting;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SettingRepository extends JpaRepository<Setting, String> {

    /** Every setting with the user who changed it last. */
    @Query("select s from Setting s left join fetch s.updatedBy")
    List<Setting> findAllWithUpdatedBy();

    @Query("select s from Setting s left join fetch s.updatedBy where s.settingKey = :key")
    Optional<Setting> findWithUpdatedBy(@Param("key") String key);

    /** The setting row, locked until the transaction ends, so two updates do not both read the old value. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Setting s where s.settingKey = :key")
    Optional<Setting> lockByKey(@Param("key") String key);
}
