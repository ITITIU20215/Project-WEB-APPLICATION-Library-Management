package com.library.config;

import com.library.setting.service.SettingService;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * In-memory caches. The app runs as one instance, so a map per cache is enough; with several instances a
 * changed setting would stay stale on the others until restart.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        return new ConcurrentMapCacheManager(SettingService.CACHE);
    }
}
