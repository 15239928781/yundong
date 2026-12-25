package com.yuedong.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class SchemaInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SchemaInitializer.class);

    private final JdbcTemplate jdbc;
    private final boolean initSchema;
    private final boolean seedIfEmpty;

    public SchemaInitializer(
            JdbcTemplate jdbc,
            @Value("${yuedong.init-schema:true}") boolean initSchema,
            @Value("${yuedong.seed-sample-if-empty:true}") boolean seedIfEmpty
    ) {
        this.jdbc = jdbc;
        this.initSchema = initSchema;
        this.seedIfEmpty = seedIfEmpty;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (initSchema) {
            runSqlResource("db/schema.sql");
            log.info("已检查并初始化数据库表结构");
        }
        if (seedIfEmpty) {
            Integer users = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
            if (users != null && users == 0) {
                runSqlResource("db/seed.sql");
                log.info("数据库为空，已写入示例数据（sample_data=1，仅供演示）");
            }
        }
    }

    private void runSqlResource(String path) throws Exception {
        ClassPathResource resource = new ClassPathResource(path);
        String sql = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
        for (String statement : splitStatements(sql)) {
            jdbc.execute(statement);
        }
    }

    static List<String> splitStatements(String sql) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String rawLine : sql.split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("--")) {
                continue;
            }
            current.append(rawLine).append('\n');
            if (line.endsWith(";")) {
                String statement = current.toString().trim();
                if (statement.endsWith(";")) {
                    statement = statement.substring(0, statement.length() - 1).trim();
                }
                if (!statement.isEmpty()) {
                    statements.add(statement);
                }
                current.setLength(0);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }
}
