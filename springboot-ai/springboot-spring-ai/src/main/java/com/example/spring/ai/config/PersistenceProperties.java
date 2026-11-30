package com.example.spring.ai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 双数据源配置。
 * 密码不写入配置文件，运行时通过 APP_PERSISTENCE_MYSQL_PASSWORD
 * 和 APP_PERSISTENCE_PGVECTOR_PASSWORD 注入。
 */
@ConfigurationProperties(prefix = "app.persistence")
public class PersistenceProperties
{
    private Mysql mysql = new Mysql();

    private Pgvector pgvector = new Pgvector();

    public Mysql getMysql()
    {
        return mysql;
    }

    public void setMysql(Mysql mysql)
    {
        this.mysql = mysql;
    }

    public Pgvector getPgvector()
    {
        return pgvector;
    }

    public void setPgvector(Pgvector pgvector)
    {
        this.pgvector = pgvector;
    }

    public static class Mysql
    {
        private String url;

        private String username;

        private String password;

        private String driverClassName = "com.mysql.cj.jdbc.Driver";

        public String getUrl()
        {
            return url;
        }

        public void setUrl(String url)
        {
            this.url = url;
        }

        public String getUsername()
        {
            return username;
        }

        public void setUsername(String username)
        {
            this.username = username;
        }

        public String getPassword()
        {
            return password;
        }

        public void setPassword(String password)
        {
            this.password = password;
        }

        public String getDriverClassName()
        {
            return driverClassName;
        }

        public void setDriverClassName(String driverClassName)
        {
            this.driverClassName = driverClassName;
        }
    }

    public static class Pgvector
    {
        private String url;

        private String username;

        private String password;

        private String driverClassName = "org.postgresql.Driver";

        private String tableName = "spring_ai_knowledge_vector";

        private int dimensions = 1024;

        private boolean initializeSchema = true;

        public String getUrl()
        {
            return url;
        }

        public void setUrl(String url)
        {
            this.url = url;
        }

        public String getUsername()
        {
            return username;
        }

        public void setUsername(String username)
        {
            this.username = username;
        }

        public String getPassword()
        {
            return password;
        }

        public void setPassword(String password)
        {
            this.password = password;
        }

        public String getDriverClassName()
        {
            return driverClassName;
        }

        public void setDriverClassName(String driverClassName)
        {
            this.driverClassName = driverClassName;
        }

        public String getTableName()
        {
            return tableName;
        }

        public void setTableName(String tableName)
        {
            this.tableName = tableName;
        }

        public int getDimensions()
        {
            return dimensions;
        }

        public void setDimensions(int dimensions)
        {
            this.dimensions = dimensions;
        }

        public boolean isInitializeSchema()
        {
            return initializeSchema;
        }

        public void setInitializeSchema(boolean initializeSchema)
        {
            this.initializeSchema = initializeSchema;
        }
    }
}
