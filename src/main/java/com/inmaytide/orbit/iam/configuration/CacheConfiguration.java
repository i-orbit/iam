package com.inmaytide.orbit.iam.configuration;

import com.inmaytide.orbit.iam.module.organization.domain.Organization;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.ObjectMapper;

import java.io.Serializable;
import java.util.List;

@EnableCaching
@Configuration(proxyBeanMethods = false)
public class CacheConfiguration implements CachingConfigurer {

    public static final String ORGANIZATION_CACHE = "orbit:organization:all";
    public static final String AREA_CACHE = "orbit:area:all";

    /**
     * Registers the tenant organization cache with typed JSON values.
     *
     * @param connectionFactory The application's Redis connection factory.
     * @param objectMapper      The application's JSON mapper.
     * @return The cache manager with the organization cache registered at startup.
     */
    @Bean
    RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        var listType = objectMapper.getTypeFactory().constructCollectionType(List.class, Organization.class);
        var serializer = new JacksonJsonRedisSerializer<List<Organization>>(objectMapper, listType);
        var organizationCache = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues();
        var areaCache = RedisCacheConfiguration.defaultCacheConfig()
                .serializeValuesWith(SerializationPair.fromSerializer(serializer))
                .disableCachingNullValues();
        return RedisCacheManager.builder(connectionFactory)
                .withCacheConfiguration(ORGANIZATION_CACHE, organizationCache)
                .withCacheConfiguration(AREA_CACHE, areaCache)
                .disableCreateOnMissingCache()
                .build();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

}
