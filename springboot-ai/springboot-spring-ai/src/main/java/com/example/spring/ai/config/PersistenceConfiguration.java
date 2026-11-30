package com.example.spring.ai.config;

import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;

/**
 * MySQL 与 PostgreSQL 双数据源配置。
 * JPA 只使用 MySQL；pgvector 使用独立的 JdbcTemplate，避免把向量 SQL 发到 MySQL。
 */
@Configuration
@Profile("persistent")
@EnableConfigurationProperties(PersistenceProperties.class)
public class PersistenceConfiguration
{
    @Bean
    @Primary
    public DataSource mysqlDataSource(PersistenceProperties properties)
    {
        PersistenceProperties.Mysql mysql = properties.getMysql();
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("spring-ai-mysql");
        dataSource.setJdbcUrl(mysql.getUrl());
        dataSource.setUsername(mysql.getUsername());
        dataSource.setPassword(mysql.getPassword());
        dataSource.setDriverClassName(mysql.getDriverClassName());
        dataSource.setMaximumPoolSize(5);
        return dataSource;
    }

    @Bean
    @Primary
    public JdbcTemplate jdbcTemplate(@Qualifier("mysqlDataSource") DataSource dataSource)
    {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public DataSource pgVectorDataSource(PersistenceProperties properties)
    {
        PersistenceProperties.Pgvector pgvector = properties.getPgvector();
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("spring-ai-pgvector");
        dataSource.setJdbcUrl(pgvector.getUrl());
        dataSource.setUsername(pgvector.getUsername());
        dataSource.setPassword(pgvector.getPassword());
        dataSource.setDriverClassName(pgvector.getDriverClassName());
        dataSource.setMaximumPoolSize(5);
        return dataSource;
    }

    @Bean
    public JdbcTemplate pgVectorJdbcTemplate(@Qualifier("pgVectorDataSource") DataSource dataSource)
    {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    public TransactionTemplate transactionTemplate(PlatformTransactionManager transactionManager)
    {
        return new TransactionTemplate(transactionManager);
    }

    @Bean
    public PgVectorStore pgVectorStore(
            @Qualifier("pgVectorJdbcTemplate") JdbcTemplate pgVectorJdbcTemplate,
            EmbeddingModel embeddingModel,
            PersistenceProperties properties,
            ObjectProvider<ObservationRegistry> observationRegistry)
    {
        PersistenceProperties.Pgvector pgvector = properties.getPgvector();
        return PgVectorStore.builder(pgVectorJdbcTemplate, embeddingModel)
                .idType(PgVectorStore.PgIdType.TEXT)
                .vectorTableName(pgvector.getTableName())
                .dimensions(pgvector.getDimensions())
                .distanceType(PgVectorStore.PgDistanceType.COSINE_DISTANCE)
                .initializeSchema(pgvector.isInitializeSchema())
                .observationRegistry(observationRegistry.getIfUnique(() -> ObservationRegistry.NOOP))
                .build();
    }
}
