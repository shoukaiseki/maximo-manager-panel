package com.sks.server.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.noear.solon.Solon;
import org.noear.solon.annotation.Bean;
import org.noear.solon.annotation.Configuration;

import javax.sql.DataSource;

/**
 * MySQL 数据源配置（用于存储 Excel 配置方案等业务数据）
 */
@Configuration
public class MysqlDbConfig {

    @Bean(value = "mysql", typed = true)
    public DataSource dataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(Solon.cfg().get("mysql.url", "jdbc:mysql://localhost:3306/sks_mas_parent"));
        config.setUsername(Solon.cfg().get("mysql.username", "sks_mas_parent"));
        config.setPassword(Solon.cfg().get("mysql.password", "123456"));
        config.setDriverClassName(Solon.cfg().get("mysql.driverClassName", "com.mysql.cj.jdbc.Driver"));
        config.setMaximumPoolSize(Solon.cfg().getInt("mysql.maximumPoolSize", 5));
        config.setMinimumIdle(Solon.cfg().getInt("mysql.minimumIdle", 1));
        config.setConnectionTimeout(30000);
        config.setIdleTimeout(600000);
        config.setMaxLifetime(1800000);
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        // 确保建表
        ensureTableExists(config);

        HikariDataSource ds = new HikariDataSource(config);
        System.out.println("[MySQL] DataSource initialized: " + Solon.cfg().get("mysql.url", ""));
        return ds;
    }

    private void ensureTableExists(HikariConfig config) {
        String[] createTableSqls = {
            """
                CREATE TABLE IF NOT EXISTS excel_import_scheme (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    scheme_name VARCHAR(200) NOT NULL COMMENT '配置方案名称',
                    xml_config LONGTEXT NOT NULL COMMENT 'jxls XML 配置内容',
                    description VARCHAR(500) DEFAULT '' COMMENT '方案描述',
                    sheet_name VARCHAR(100) DEFAULT 'Sheet1' COMMENT '工作表名称',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Excel 导入配置方案'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_project (
                    id VARCHAR(36) PRIMARY KEY COMMENT '项目ID(UUID)',
                    name VARCHAR(200) NOT NULL COMMENT '项目名称',
                    description VARCHAR(500) DEFAULT '' COMMENT '项目描述',
                    type VARCHAR(20) NOT NULL DEFAULT 'user' COMMENT '类型: global/user',
                    user_name VARCHAR(100) NOT NULL DEFAULT 'default' COMMENT '所属用户',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 项目'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_folder (
                    id VARCHAR(36) PRIMARY KEY COMMENT '文件夹ID(UUID)',
                    project_id VARCHAR(36) NOT NULL COMMENT '所属项目ID',
                    parent_id VARCHAR(36) DEFAULT NULL COMMENT '父文件夹ID',
                    name VARCHAR(200) NOT NULL COMMENT '文件夹名称',
                    sort_order INT DEFAULT 0 COMMENT '排序',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 文件夹'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_request (
                    id VARCHAR(36) PRIMARY KEY COMMENT '请求ID(UUID)',
                    project_id VARCHAR(36) NOT NULL COMMENT '所属项目ID',
                    folder_id VARCHAR(36) DEFAULT NULL COMMENT '所属文件夹ID',
                    name VARCHAR(200) NOT NULL COMMENT '请求名称',
                    method VARCHAR(10) NOT NULL DEFAULT 'GET' COMMENT 'HTTP方法',
                    url TEXT COMMENT '请求URL',
                    sort_order INT DEFAULT 0 COMMENT '排序',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 请求'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_request_param (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '参数ID',
                    request_id VARCHAR(36) NOT NULL COMMENT '所属请求ID',
                    param_key VARCHAR(200) NOT NULL COMMENT '参数名',
                    param_value TEXT COMMENT '参数值',
                    enabled TINYINT(1) DEFAULT 1 COMMENT '是否启用',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 请求参数'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_request_header (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Header ID',
                    request_id VARCHAR(36) NOT NULL COMMENT '所属请求ID',
                    header_key VARCHAR(200) NOT NULL COMMENT 'Header名',
                    header_value TEXT COMMENT 'Header值',
                    enabled TINYINT(1) DEFAULT 1 COMMENT '是否启用',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 请求Header'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_request_body (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Body ID',
                    request_id VARCHAR(36) NOT NULL COMMENT '所属请求ID',
                    body_type VARCHAR(20) NOT NULL DEFAULT 'none' COMMENT 'Body类型: none/form-data/urlencoded/json',
                    body_content LONGTEXT COMMENT 'Body内容(JSON文本)',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 请求Body'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_request_body_param (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT 'Body参数ID',
                    body_id BIGINT NOT NULL COMMENT '所属Body ID',
                    param_key VARCHAR(200) NOT NULL COMMENT '参数名',
                    param_value TEXT COMMENT '参数值',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 请求Body参数(form-data/urlencoded)'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_environment (
                    id VARCHAR(36) PRIMARY KEY COMMENT '环境ID(UUID)',
                    name VARCHAR(100) NOT NULL COMMENT '环境名称',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 环境配置'
                """,
            """
                CREATE TABLE IF NOT EXISTS api_env_variable (
                    id VARCHAR(36) PRIMARY KEY COMMENT '变量ID(UUID)',
                    env_id VARCHAR(36) NOT NULL COMMENT '所属环境ID',
                    var_key VARCHAR(100) NOT NULL COMMENT '变量名',
                    var_value TEXT COMMENT '变量值',
                    var_value_type VARCHAR(20) DEFAULT 'default' COMMENT '值类型: default=直接值, system=系统预设',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='API 环境变量'
                """,
            """
                CREATE TABLE IF NOT EXISTS saved_query (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '查询ID',
                    app VARCHAR(50) NOT NULL COMMENT '所属应用(如 DOMAIN)',
                    queryname VARCHAR(200) NOT NULL COMMENT '查询名称',
                    whereclause TEXT COMMENT 'WHERE条件',
                    description VARCHAR(500) DEFAULT '' COMMENT '描述',
                    isdefault TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否默认查询(每app至多一条)',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_app_queryname (app, queryname)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='保存的查询'
                """,
            """
                CREATE TABLE IF NOT EXISTS cond_debug_record (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '记录ID',
                    record_name VARCHAR(200) NOT NULL COMMENT '记录名称',
                    mbo_name VARCHAR(100) NOT NULL COMMENT 'MBO对象名称',
                    mbo_where TEXT COMMENT 'MBO记录过滤条件',
                    cond_type VARCHAR(30) NOT NULL DEFAULT 'WORKFLOW' COMMENT '表达式类型: WORKFLOW=工作流 / SIGOPTION=签名',
                    parser_type VARCHAR(20) NOT NULL DEFAULT 'SYSTEM' COMMENT '解析器: SYSTEM=系统 / CUSTOM=自定义SQL',
                    expression LONGTEXT COMMENT '条件表达式内容',
                    fields TEXT COMMENT '附加输出字段',
                    max_rows INT DEFAULT 10 COMMENT '多条匹配候选条数',
                    description VARCHAR(500) DEFAULT '' COMMENT '描述',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_record_name (record_name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='条件表达式调试记录'
                """,
            """
                CREATE TABLE IF NOT EXISTS logger_level_config (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '配置ID',
                    logger_name VARCHAR(300) NOT NULL COMMENT '日志器名称(如 maximo.script)',
                    log_level VARCHAR(20) NOT NULL DEFAULT 'INFO' COMMENT '日志级别: DEBUG/INFO/WARN/ERROR',
                    ignored TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否忽略(更新到Maximo时跳过)',
                    description VARCHAR(500) DEFAULT '' COMMENT '描述',
                    sort_order INT DEFAULT 0 COMMENT '排序',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_logger_name (logger_name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日志级别配置'
                """,
            """
                CREATE TABLE IF NOT EXISTS logger_level_group (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '分组ID',
                    name VARCHAR(200) NOT NULL COMMENT '分组名称',
                    description VARCHAR(500) DEFAULT '' COMMENT '分组描述',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_name (name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日志级别分组'
                """,
            """
                CREATE TABLE IF NOT EXISTS logger_level_group_item (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '条目ID',
                    group_id BIGINT NOT NULL COMMENT '所属分组ID',
                    logger_name VARCHAR(300) NOT NULL COMMENT '日志器名称',
                    log_level VARCHAR(20) NOT NULL DEFAULT 'INFO' COMMENT '日志级别: DEBUG/INFO/WARN/ERROR',
                    ignored TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否忽略(更新到Maximo时跳过)',
                    description VARCHAR(500) DEFAULT '' COMMENT '描述',
                    sort_order INT DEFAULT 0 COMMENT '排序',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_group_logger (group_id, logger_name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='日志级别分组条目'
                """,
            """
                CREATE TABLE IF NOT EXISTS logger_mx_config (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '配置ID',
                    group_id BIGINT DEFAULT NULL COMMENT '所属组ID(为NULL为旧数据)',
                    parent_id BIGINT DEFAULT NULL COMMENT '父级ID(顶层为NULL)',
                    logger VARCHAR(300) NOT NULL COMMENT '日志器节点名称(如 sql)',
                    log_level VARCHAR(20) NOT NULL DEFAULT 'ERROR' COMMENT '日志级别: DEBUG/INFO/WARN/ERROR',
                    active TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用(active)',
                    remark VARCHAR(500) DEFAULT '' COMMENT '备注(sks:remark)',
                    sort_order INT DEFAULT 0 COMMENT '排序',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    KEY idx_group (group_id),
                    KEY idx_parent (parent_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='MXLogger日志管理配置'
                """,
            """
                CREATE TABLE IF NOT EXISTS logger_mx_group (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '组ID',
                    name VARCHAR(200) NOT NULL COMMENT '组名称',
                    description VARCHAR(500) DEFAULT '' COMMENT '组描述',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_name (name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='MXLogger日志管理组'
                """,
            """
                CREATE TABLE IF NOT EXISTS appauth_group_filter (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '方案ID',
                    name VARCHAR(200) NOT NULL COMMENT '方案名称',
                    hidden_groups TEXT COMMENT '隐藏的安全组名称(JSON数组)',
                    created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                    UNIQUE KEY uk_name (name)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='应用安全组授权隐藏安全组方案'
                """
        };

        try (HikariDataSource ds = new HikariDataSource(config)) {
            try (var conn = ds.getConnection(); var stmt = conn.createStatement()) {
                for (String sql : createTableSqls) {
                    stmt.execute(sql);
                }

                // 检查并添加 parent_id 列（兼容 MySQL 5.7+）
                try (var rs = stmt.executeQuery("SHOW COLUMNS FROM api_folder LIKE 'parent_id'")) {
                    if (!rs.next()) {
                        System.out.println("[MySQL] Adding parent_id column to api_folder...");
                        stmt.execute("ALTER TABLE api_folder ADD COLUMN parent_id VARCHAR(36) DEFAULT NULL COMMENT '父文件夹ID' AFTER project_id");
                    }
                }

                // 检查并添加 var_value_type 列
                try (var rs = stmt.executeQuery("SHOW COLUMNS FROM api_env_variable LIKE 'var_value_type'")) {
                    if (!rs.next()) {
                        System.out.println("[MySQL] Adding var_value_type column to api_env_variable...");
                        stmt.execute("ALTER TABLE api_env_variable ADD COLUMN var_value_type VARCHAR(20) DEFAULT 'default' COMMENT '值类型: default=直接值, system=系统预设' AFTER var_value");
                    }
                }

                // 检查并添加 saved_query.isdefault 列（兼容升级前已存在表）
                try (var rs = stmt.executeQuery("SHOW COLUMNS FROM saved_query LIKE 'isdefault'")) {
                    if (!rs.next()) {
                        System.out.println("[MySQL] Adding isdefault column to saved_query...");
                        stmt.execute("ALTER TABLE saved_query ADD COLUMN isdefault TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否默认查询(每app至多一条)' AFTER description");
                    }
                }

                // 检查并添加 logger_mx_config.group_id 列（兼容升级前已存在表）
                try (var rs = stmt.executeQuery("SHOW COLUMNS FROM logger_mx_config LIKE 'group_id'")) {
                    if (!rs.next()) {
                        System.out.println("[MySQL] Adding group_id column to logger_mx_config...");
                        stmt.execute("ALTER TABLE logger_mx_config ADD COLUMN group_id BIGINT DEFAULT NULL COMMENT '所属组ID(为NULL为旧数据)' AFTER id");
                        stmt.execute("ALTER TABLE logger_mx_config ADD KEY idx_group (group_id)");
                    }
                }

                // 检查并添加 cond_debug_record.parser_type 列（兼容升级前已存在表）
                try (var rs = stmt.executeQuery("SHOW COLUMNS FROM cond_debug_record LIKE 'parser_type'")) {
                    if (!rs.next()) {
                        System.out.println("[MySQL] Adding parser_type column to cond_debug_record...");
                        stmt.execute("ALTER TABLE cond_debug_record ADD COLUMN parser_type VARCHAR(20) NOT NULL DEFAULT 'SYSTEM' COMMENT '解析器: SYSTEM=系统 / CUSTOM=自定义SQL' AFTER cond_type");
                    }
                }

                System.out.println("[MySQL] All tables ensured (excel_import_scheme, api_project, etc.).");
            }
        } catch (Exception e) {
            System.err.println("[MySQL] Failed to ensure table: " + e.getMessage());
        }
    }
}
