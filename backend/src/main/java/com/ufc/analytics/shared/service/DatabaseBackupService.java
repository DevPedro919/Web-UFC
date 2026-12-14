package com.ufc.analytics.shared.service;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.stereotype.Service;

/**
 * Automated database backup & isolated restore verification (API-38).
 */
@Service
public class DatabaseBackupService {
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);
    private final DataSource dataSource;

    public DatabaseBackupService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public Map<String, Object> createBackup(String dirPath) {
        File dir = new File(dirPath == null || dirPath.isBlank() ? "./data/backups" : dirPath);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IllegalStateException("Não foi possível criar diretório de backup: " + dir.getAbsolutePath());
        }
        String fileName = "ufcdb-backup-" + TS_FMT.format(Instant.now()) + ".sql";
        File target = new File(dir, fileName);
        String sqlPath = target.getAbsolutePath().replace("\\", "/");

        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("SCRIPT TO '" + sqlPath + "'");
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao gerar backup: " + e.getMessage(), e);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "OK");
        out.put("filePath", target.getAbsolutePath());
        out.put("sizeBytes", target.length());
        out.put("createdAt", Instant.now().toString());
        return out;
    }

    public Map<String, Object> verifyRestore(String backupFilePath) {
        File file = new File(backupFilePath);
        if (!file.exists()) {
            throw new IllegalArgumentException("Arquivo de backup não encontrado: " + backupFilePath);
        }
        String sqlPath = file.getAbsolutePath().replace("\\", "/");
        String memUrl = "jdbc:h2:mem:restore_verify_" + UUID.randomUUID().toString().replace("-", "");

        try (Connection conn = DriverManager.getConnection(memUrl, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("RUNSCRIPT FROM '" + sqlPath + "'");
            long athletes = queryCount(st, "SELECT COUNT(*) FROM athletes");
            long fights = queryCount(st, "SELECT COUNT(*) FROM fight_records");
            long events = queryCount(st, "SELECT COUNT(*) FROM real_events");

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "RESTORE_VERIFIED");
            out.put("backupFile", file.getAbsolutePath());
            out.put("restoredAthletes", athletes);
            out.put("restoredFights", fights);
            out.put("restoredEvents", events);
            out.put("verifiedAt", Instant.now().toString());
            return out;
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao testar restauração do backup: " + e.getMessage(), e);
        }
    }

    private long queryCount(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }
}
