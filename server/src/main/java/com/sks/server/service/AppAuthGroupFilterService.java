package com.sks.server.service;

import com.alibaba.fastjson.JSON;
import org.noear.solon.annotation.Component;
import org.noear.solon.annotation.Inject;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

/**
 * 应用安全组授权查询 - 隐藏安全组方案（MySQL，按方案名称唯一）
 */
@Component
public class AppAuthGroupFilterService {

    @Inject("mysql")
    private DataSource mysqlDataSource;

    /**
     * 查询全部隐藏方案
     */
    public List<Map<String, Object>> listSchemes() {
        List<Map<String, Object>> list = new ArrayList<>();
        String sql = "SELECT id, name, hidden_groups, updated_at FROM appauth_group_filter ORDER BY name";
        try (Connection conn = mysqlDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(toRow(rs));
            }
        } catch (Exception e) {
            throw new RuntimeException("查询隐藏安全组方案失败: " + e.getMessage(), e);
        }
        return list;
    }

    /**
     * 保存方案：存在同名则更新，否则新增
     */
    public Map<String, Object> saveScheme(String name, List<String> hiddenGroups) {
        if (name == null || name.trim().isEmpty()) {
            throw new RuntimeException("方案名称不能为空");
        }
        String nameTrim = name.trim();
        if (nameTrim.length() > 200) {
            throw new RuntimeException("方案名称不能超过200个字符");
        }
        List<String> groups = normalizeGroups(hiddenGroups);
        String groupsJson = JSON.toJSONString(groups);

        Long existingId = findIdByName(nameTrim);
        try (Connection conn = mysqlDataSource.getConnection()) {
            if (existingId != null) {
                try (PreparedStatement ps = conn.prepareStatement("UPDATE appauth_group_filter SET hidden_groups = ? WHERE id = ?")) {
                    ps.setString(1, groupsJson);
                    ps.setLong(2, existingId);
                    ps.executeUpdate();
                }
                return getScheme(existingId);
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO appauth_group_filter (name, hidden_groups) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, nameTrim);
                ps.setString(2, groupsJson);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (keys.next()) {
                        return getScheme(keys.getLong(1));
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("保存隐藏安全组方案失败: " + e.getMessage(), e);
        }
        return null;
    }

    /**
     * 删除方案
     */
    public boolean deleteScheme(Long id) {
        if (id == null || id <= 0) {
            throw new RuntimeException("方案ID不能为空");
        }
        try (Connection conn = mysqlDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM appauth_group_filter WHERE id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (Exception e) {
            throw new RuntimeException("删除隐藏安全组方案失败: " + e.getMessage(), e);
        }
    }

    private Map<String, Object> getScheme(Long id) {
        String sql = "SELECT id, name, hidden_groups, updated_at FROM appauth_group_filter WHERE id = ?";
        try (Connection conn = mysqlDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return toRow(rs);
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("查询隐藏安全组方案失败: " + e.getMessage(), e);
        }
        return null;
    }

    private Long findIdByName(String name) {
        try (Connection conn = mysqlDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT id FROM appauth_group_filter WHERE name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("id");
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("查询隐藏安全组方案失败: " + e.getMessage(), e);
        }
        return null;
    }

    private Map<String, Object> toRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", rs.getLong("id"));
        row.put("name", rs.getString("name"));
        List<String> groups = parseGroups(rs.getString("hidden_groups"));
        row.put("hiddenGroups", groups);
        row.put("hiddenCount", groups.size());
        Timestamp updatedAt = rs.getTimestamp("updated_at");
        row.put("updatedAt", updatedAt == null ? null : updatedAt.toString());
        return row;
    }

    private List<String> parseGroups(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<String> list = JSON.parseArray(text, String.class);
            return list == null ? new ArrayList<>() : normalizeGroups(list);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private List<String> normalizeGroups(List<String> groups) {
        List<String> list = new ArrayList<>();
        if (groups == null) {
            return list;
        }
        for (String g : groups) {
            if (g == null) {
                continue;
            }
            String name = g.trim();
            if (!name.isEmpty() && !list.contains(name)) {
                list.add(name);
            }
        }
        Collections.sort(list);
        return list;
    }
}
