package com.sks.server.service;

import org.noear.solon.annotation.Component;
import org.noear.solon.annotation.Inject;

import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

@Component
public class AutoScriptService {

    @Inject
    private DataSource dataSource;

    /**
     * 查询自动化脚本列表（支持查询模式/诊断模式）
     */
    public Map<String, Object> queryAutoScriptList(
            String autoscript, String description, String objectname,
            String attributename, String launchpointname, String varbindingvalue, String source,
            String mode, int pageNum, int pageSize, boolean sourceCaseSensitive, String where) {

        boolean isDiagMode = !"query".equalsIgnoreCase(mode);

        StringBuilder whereSql = new StringBuilder();
        List<Object> params = new ArrayList<>();

        if (isDiagMode) {
            // 诊断模式
            if (objectname != null && !objectname.trim().isEmpty()) {
                String objUpper = objectname.trim().toUpperCase();
                whereSql.append(" WHERE (");
                // 条件1: 启动点 OBJECTNAME 匹配
                whereSql.append("EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl WHERE sl.AUTOSCRIPT = a.AUTOSCRIPT AND sl.OBJECTNAME = ?)");
                params.add(objUpper);
                // 条件2: 脚本名为 <OBJECTNAME>.NEW
                whereSql.append(" OR a.AUTOSCRIPT = ?");
                params.add(objUpper + ".NEW");
                // 条件3: 如果 ATTRIBUTENAME 也有值，SOURCE 包含 ATTRIBUTENAME（CLOB 不支持 UPPER，直接用 LIKE）
                if (attributename != null && !attributename.trim().isEmpty()) {
                    whereSql.append(" OR a.SOURCE LIKE ?");
                    params.add("%" + attributename.trim() + "%");
                }
                whereSql.append(")");
            }
            // 追加其他过滤条件
            if (autoscript != null && !autoscript.trim().isEmpty()) {
                whereSql.append(whereSql.length() == 0 ? " WHERE " : " AND ");
                whereSql.append("a.AUTOSCRIPT LIKE ?");
                params.add("%" + autoscript.trim().toUpperCase() + "%");
            }
            if (description != null && !description.trim().isEmpty()) {
                whereSql.append(" AND ");
                whereSql.append("a.DESCRIPTION LIKE ?");
                params.add("%" + description.trim() + "%");
            }
            if (launchpointname != null && !launchpointname.trim().isEmpty()) {
                whereSql.append(" AND ");
                whereSql.append("EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl2 WHERE sl2.AUTOSCRIPT = a.AUTOSCRIPT AND sl2.LAUNCHPOINTNAME LIKE ?)");
                params.add("%" + launchpointname.trim().toUpperCase() + "%");
            }
            // 变量绑定值过滤（AUTOSCRIPTVARS.VARBINDINGVALUE，不区分大小写）
            appendVarBindingFilter(whereSql, params, varbindingvalue);
        } else {
            // 查询模式: 所有条件都要匹配
            whereSql.append(" WHERE 1=1");
            if (objectname != null && !objectname.trim().isEmpty()) {
                whereSql.append(" AND EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl WHERE sl.AUTOSCRIPT = a.AUTOSCRIPT AND sl.OBJECTNAME = ?)");
                params.add(objectname.trim().toUpperCase());
            }
            if (attributename != null && !attributename.trim().isEmpty()) {
                whereSql.append(" AND EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl3 WHERE sl3.AUTOSCRIPT = a.AUTOSCRIPT AND sl3.ATTRIBUTENAME = ?)");
                params.add(attributename.trim().toUpperCase());
            }
            if (autoscript != null && !autoscript.trim().isEmpty()) {
                whereSql.append(" AND a.AUTOSCRIPT LIKE ?");
                params.add("%" + autoscript.trim().toUpperCase() + "%");
            }
            if (description != null && !description.trim().isEmpty()) {
                whereSql.append(" AND a.DESCRIPTION LIKE ?");
                params.add("%" + description.trim() + "%");
            }
            if (launchpointname != null && !launchpointname.trim().isEmpty()) {
                whereSql.append(" AND EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl4 WHERE sl4.AUTOSCRIPT = a.AUTOSCRIPT AND sl4.LAUNCHPOINTNAME LIKE ?)");
                params.add("%" + launchpointname.trim().toUpperCase() + "%");
            }
            // 变量绑定值过滤（AUTOSCRIPTVARS.VARBINDINGVALUE，不区分大小写）
            appendVarBindingFilter(whereSql, params, varbindingvalue);
            // source 区分大小写时在 SQL 中用 LIKE 过滤（快），不区分大小写在 Java 层过滤
            if (!isDiagMode && source != null && !source.trim().isEmpty() && sourceCaseSensitive) {
                whereSql.append(" AND a.SOURCE LIKE ?");
                params.add("%" + source.trim() + "%");
            }
        }

        // 用户自定义 where：查询模式下前端已拼好完整条件，直接使用；诊断模式追加到现有条件
        String customWhere = (where != null && !where.trim().isEmpty()) ? where.trim() : null;
        if (customWhere != null) {
            if (isDiagMode) {
                if (whereSql.length() == 0) {
                    whereSql.append(" WHERE ").append(customWhere);
                } else {
                    whereSql.append(" AND (").append(customWhere).append(")");
                }
            } else {
                whereSql = new StringBuilder(" WHERE (").append(customWhere).append(")");
                // 查询模式下自定义 where 完全替换表单条件，清空已收集的参数，避免参数与占位符数量不匹配
                params.clear();
            }
        }

        String whereStr = whereSql.toString();

        // 总数查询
        String countSql = "SELECT COUNT(*) AS total FROM AUTOSCRIPT a" + whereStr;
        int total = 0;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(countSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    total = rs.getInt("total");
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询 AUTOSCRIPT 总数失败: " + e.getMessage(), e);
        }

        // 分页数据查询（不包含 SOURCE 大字段）
        String dataSql = "SELECT a.AUTOSCRIPT, a.DESCRIPTION, a.SCRIPTLANGUAGE, a.VERSION, " +
                "a.ACTIVE, a.USERDEFINED, a.LOGLEVEL, a.STATUS, a.OWNERID, a.OWNERNAME, " +
                "a.CREATEDBYID, a.CREATEDBYNAME, a.CREATEDDATE, a.CHANGEDATE, a.CHANGEBY, " +
                "a.COMMENTS, a.CATEGORY, a.INTERFACE, a.IBM_PACKAGEPATH " +
                "FROM AUTOSCRIPT a " +
                whereStr +
                " ORDER BY a.AUTOSCRIPT " +
                "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        int offset = (pageNum - 1) * pageSize;
        List<Map<String, Object>> rows = new ArrayList<>();
        // 诊断模式下需要在 Java 层做源码包含过滤（CLOB 不能在 SQL 中 UPPER）
        boolean needSourceFilter = isDiagMode && objectname != null && !objectname.trim().isEmpty()
                && attributename != null && !attributename.trim().isEmpty();
        // 查询模式下 SOURCE 内容不区分大小写在 Java 层过滤
        boolean needSourceJavaFilter = !isDiagMode && source != null && !source.trim().isEmpty() && !sourceCaseSensitive;

        if (needSourceJavaFilter) {
            // Step 1: 查询所有匹配的脚本名称
            String nameSql = "SELECT a.AUTOSCRIPT FROM AUTOSCRIPT a " + whereStr + " ORDER BY a.AUTOSCRIPT";
            List<String> allNames = new ArrayList<>();
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(nameSql)) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        allNames.add(rs.getString("AUTOSCRIPT"));
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("查询脚本名称列表失败: " + e.getMessage(), e);
            }

            // Step 2: 读取 SOURCE 内容做不区分大小写过滤（去掉所有 % 通配符）
            String srcKeyword = source.trim().replace("%", "");
            List<String> filteredNames = new ArrayList<>();
            for (String name : allNames) {
                String src = getSourceContent(name);
                if (src != null && src.toLowerCase().contains(srcKeyword.toLowerCase())) {
                    filteredNames.add(name);
                }
            }

            total = filteredNames.size();

            // Step 3: 分页
            int fromIndex = Math.min(offset, filteredNames.size());
            int toIndex = Math.min(offset + pageSize, filteredNames.size());
            List<String> pageNames = filteredNames.subList(fromIndex, toIndex);

            // Step 4: 查询分页后的完整数据
            if (!pageNames.isEmpty()) {
                StringJoiner sj = new StringJoiner(",");
                for (int i = 0; i < pageNames.size(); i++) sj.add("?");
                String fullSql = "SELECT a.AUTOSCRIPT, a.DESCRIPTION, a.SCRIPTLANGUAGE, a.VERSION, " +
                        "a.ACTIVE, a.USERDEFINED, a.LOGLEVEL, a.STATUS, a.OWNERID, a.OWNERNAME, " +
                        "a.CREATEDBYID, a.CREATEDBYNAME, a.CREATEDDATE, a.CHANGEDATE, a.CHANGEBY, " +
                        "a.COMMENTS, a.CATEGORY, a.INTERFACE, a.IBM_PACKAGEPATH " +
                        "FROM AUTOSCRIPT a WHERE a.AUTOSCRIPT IN (" + sj.toString() + ") ORDER BY a.AUTOSCRIPT";
                try (Connection conn = dataSource.getConnection();
                     PreparedStatement ps = conn.prepareStatement(fullSql)) {
                    for (int i = 0; i < pageNames.size(); i++) {
                        ps.setString(i + 1, pageNames.get(i));
                    }
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            rows.add(rowToMap(rs));
                        }
                    }
                } catch (SQLException e) {
                    throw new RuntimeException("查询脚本分页数据失败: " + e.getMessage(), e);
                }
            }
        } else {
            // 原始分页查询
            try (Connection conn = dataSource.getConnection();
                 PreparedStatement ps = conn.prepareStatement(dataSql)) {
                for (int i = 0; i < params.size(); i++) {
                    ps.setObject(i + 1, params.get(i));
                }
                ps.setInt(params.size() + 1, offset);
                ps.setInt(params.size() + 2, pageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Map<String, Object> row = rowToMap(rs);
                        // 诊断模式下查询匹配类型
                        if (isDiagMode && objectname != null && !objectname.trim().isEmpty()) {
                            String scriptName = (String) row.get("AUTOSCRIPT");
                            List<String> matchTypes = new ArrayList<>();
                            String objUpper = objectname.trim().toUpperCase();

                            // 检查对象匹配
                            if (hasLaunchPointWithObject(conn, scriptName, objUpper)) {
                                matchTypes.add("对象匹配");
                            }
                            // 检查脚本名匹配
                            if ((objUpper + ".NEW").equals(scriptName)) {
                                matchTypes.add("脚本名匹配");
                            }
                            // 检查源码包含（Java 层读取 CLOB）
                            if (needSourceFilter) {
                                if (sourceContainsAttribute(conn, scriptName, attributename.trim())) {
                                    matchTypes.add("源码包含");
                                }
                            }
                            row.put("_matchType", String.join(", ", matchTypes));
                        }
                        rows.add(row);
                    }
                }
            } catch (SQLException e) {
                throw new RuntimeException("查询 AUTOSCRIPT 列表失败: " + e.getMessage(), e);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("total", total);
        result.put("pageNum", pageNum);
        result.put("pageSize", pageSize);
        // 本次实际执行的 where 条件（字面量，供前端保存查询预填）
        result.put("where", buildWhereLiteral(autoscript, description, objectname, attributename, launchpointname, varbindingvalue, source, isDiagMode, customWhere, sourceCaseSensitive));
        return result;
    }

    /**
     * 由查询参数构建可复用的 where 字面量片段（用于保存查询预填）
     */
    private String buildWhereLiteral(String autoscript, String description, String objectname,
                                     String attributename, String launchpointname, String varbindingvalue,
                                     String source,
                                     boolean isDiagMode, String customWhere, boolean sourceCaseSensitive) {
        if (customWhere != null) {
            return customWhere;
        }
        if (isDiagMode) {
            return "";
        }
        List<String> conds = new ArrayList<>();
        if (autoscript != null && !autoscript.trim().isEmpty()) {
            conds.add("a.AUTOSCRIPT LIKE '%" + esc(autoscript.trim().toUpperCase()) + "%'");
        }
        if (description != null && !description.trim().isEmpty()) {
            conds.add("a.DESCRIPTION LIKE '%" + esc(description.trim()) + "%'");
        }
        if (objectname != null && !objectname.trim().isEmpty()) {
            conds.add("EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl WHERE sl.AUTOSCRIPT = a.AUTOSCRIPT AND sl.OBJECTNAME = '" + esc(objectname.trim().toUpperCase()) + "')");
        }
        if (attributename != null && !attributename.trim().isEmpty()) {
            conds.add("EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl3 WHERE sl3.AUTOSCRIPT = a.AUTOSCRIPT AND sl3.ATTRIBUTENAME = '" + esc(attributename.trim().toUpperCase()) + "')");
        }
        if (launchpointname != null && !launchpointname.trim().isEmpty()) {
            conds.add("EXISTS (SELECT 1 FROM SCRIPTLAUNCHPOINT sl2 WHERE sl2.AUTOSCRIPT = a.AUTOSCRIPT AND sl2.LAUNCHPOINTNAME LIKE '%" + esc(launchpointname.trim().toUpperCase()) + "%')");
        }
        if (varbindingvalue != null && !varbindingvalue.trim().isEmpty()) {
            String varVal = varbindingvalue.trim();
            if (varVal.startsWith("=")) {
                conds.add("EXISTS (SELECT 1 FROM AUTOSCRIPTVARS av WHERE av.AUTOSCRIPT = a.AUTOSCRIPT AND UPPER(av.VARBINDINGVALUE) = '" + esc(varVal.substring(1).trim().toUpperCase(Locale.ROOT)) + "')");
            } else {
                String pattern = (varVal.contains("%") || varVal.contains("_")) ? varVal : "%" + varVal + "%";
                conds.add("EXISTS (SELECT 1 FROM AUTOSCRIPTVARS av WHERE av.AUTOSCRIPT = a.AUTOSCRIPT AND UPPER(av.VARBINDINGVALUE) LIKE '" + esc(pattern.toUpperCase(Locale.ROOT)) + "')");
            }
        }
        if (source != null && !source.trim().isEmpty() && sourceCaseSensitive) {
            conds.add("a.SOURCE LIKE '%" + esc(source.trim()) + "%'");
        }
        return String.join(" AND ", conds);
    }

    private String esc(String v) {
        return v == null ? "" : v.replace("'", "''");
    }

    /**
     * 追加变量绑定值过滤（EXISTS 子查询 AUTOSCRIPTVARS）
     * 规则：= 开头精确匹配；含 % 或 _ 按通配符原样 LIKE；否则按 %值% 模糊匹配
     * VARBINDINGVALUE 不区分大小写（两侧统一 UPPER）
     */
    private void appendVarBindingFilter(StringBuilder whereSql, List<Object> params, String varbindingvalue) {
        if (varbindingvalue == null || varbindingvalue.trim().isEmpty()) {
            return;
        }
        String v = varbindingvalue.trim();
        String existsPrefix = "EXISTS (SELECT 1 FROM AUTOSCRIPTVARS av WHERE av.AUTOSCRIPT = a.AUTOSCRIPT AND ";
        whereSql.append(whereSql.length() == 0 ? " WHERE " : " AND ");
        if (v.startsWith("=")) {
            whereSql.append(existsPrefix).append("UPPER(av.VARBINDINGVALUE) = ?)");
            params.add(v.substring(1).trim().toUpperCase(Locale.ROOT));
        } else {
            whereSql.append(existsPrefix).append("UPPER(av.VARBINDINGVALUE) LIKE ?)");
            String like = (v.contains("%") || v.contains("_")) ? v : "%" + v + "%";
            params.add(like.toUpperCase(Locale.ROOT));
        }
    }

    /**
     * 检查脚本是否有匹配对象的启动点
     */
    private boolean hasLaunchPointWithObject(Connection conn, String autoscript, String objectname) {
        String sql = "SELECT 1 FROM SCRIPTLAUNCHPOINT WHERE AUTOSCRIPT = ? AND OBJECTNAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript);
            ps.setString(2, objectname);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * 检查脚本源码是否包含指定属性名
     */
    private boolean sourceContainsAttribute(Connection conn, String autoscript, String attributename) {
        String sql = "SELECT SOURCE FROM AUTOSCRIPT WHERE AUTOSCRIPT = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String src = rs.getString("SOURCE");
                    return src != null && src.toUpperCase().contains(attributename.toUpperCase());
                }
            }
        } catch (SQLException e) {
            return false;
        }
        return false;
    }

    /**
     * 获取脚本源码内容
     */
    private String getSourceContent(String autoscript) {
        String sql = "SELECT SOURCE FROM AUTOSCRIPT WHERE AUTOSCRIPT = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("SOURCE");
                }
            }
        } catch (SQLException e) {
            // ignore
        }
        return null;
    }

    /**
     * 查询脚本详情（主表全字段，排除 SOURCE/BINARYSCRIPTSOURCE）
     */
    public Map<String, Object> queryAutoScriptDetail(String autoscript) {
        String sql = "SELECT a.AUTOSCRIPT, a.DESCRIPTION, a.SCRIPTLANGUAGE, a.VERSION, " +
                "a.ACTIVE, a.USERDEFINED, a.LOGLEVEL, a.STATUS, a.SCHEDULEDSTATUS, " +
                "a.OWNERID, a.OWNERNAME, a.OWNERPHONE, a.OWNEREMAIL, " +
                "a.CREATEDBYID, a.CREATEDBYNAME, a.CREATEDBYPHONE, a.CREATEDBYEMAIL, " +
                "a.CREATEDBY, a.CREATEDDATE, a.CHANGEBY, a.CHANGEDATE, a.STATUSDATE, " +
                "a.COMMENTS, a.CATEGORY, a.INTERFACE, a.ORGID, a.SITEID, a.ACTION, " +
                "a.HASLD, a.LANGCODE, a.IBM_PACKAGEPATH, a.AUTOSCRIPTID " +
                "FROM AUTOSCRIPT a " +
                "WHERE a.AUTOSCRIPT = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rowToMap(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本详情失败: " + e.getMessage(), e);
        }
        return Collections.emptyMap();
    }

    /**
     * 查询脚本源码
     */
    public Map<String, Object> queryAutoScriptSource(String autoscript) {
        String sql = "SELECT AUTOSCRIPT, SOURCE, SCRIPTLANGUAGE FROM AUTOSCRIPT WHERE AUTOSCRIPT = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rowToMap(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本源码失败: " + e.getMessage(), e);
        }
        return Collections.emptyMap();
    }

    /**
     * 查询启动点列表（含 LAUNCHPOINTVARS）
     */
    public List<Map<String, Object>> queryLaunchPoints(String autoscript) {
        String sql = "SELECT sl.* " +
                "FROM SCRIPTLAUNCHPOINT sl " +
                "WHERE sl.AUTOSCRIPT = ? ORDER BY sl.LAUNCHPOINTNAME";

        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> lp = rowToMap(rs);
                    // 查询启动点变量
                    String lpName = (String) lp.get("LAUNCHPOINTNAME");
                    lp.put("_VARS", queryLaunchPointVars(conn, autoscript, lpName));
                    result.add(lp);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询启动点失败: " + e.getMessage(), e);
        }
        return result;
    }

    /**
     * 查询启动点变量
     */
    private List<Map<String, Object>> queryLaunchPointVars(Connection conn, String autoscript, String launchpointname) {
        String sql = "SELECT * FROM LAUNCHPOINTVARS WHERE AUTOSCRIPT = ? AND LAUNCHPOINTNAME = ? ORDER BY VARNAME";
        List<Map<String, Object>> result = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript.trim().toUpperCase());
            ps.setString(2, launchpointname);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rowToMap(rs));
                }
            }
        } catch (SQLException e) {
            // 不抛出异常，返回空列表
        }
        return result;
    }

    /**
     * 查询脚本历史记录
     */
    /**
     * 查询脚本历史记录列表（支持脚本名/描述/创建人模糊过滤 + 分页）
     */
    public Map<String, Object> queryAutoScriptHistory(String autoscript, String description, String createperson, String source,
                                                      String historyType, int pageNum, int pageSize, String where) {
        StringBuilder whereSql = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        // 历史类型: crontask=定时任务备份(ALIASNAME='_crontask_'), manual=修改历史(其余, 含 NULL)
        // 用 UPPER(TRIM()) 兼容大小写与首尾空格
        if ("crontask".equalsIgnoreCase(historyType)) {
            whereSql.append(" AND UPPER(TRIM(H.ALIASNAME)) = '_CRONTASK_'");
        } else if ("manual".equalsIgnoreCase(historyType)) {
            whereSql.append(" AND (H.ALIASNAME IS NULL OR UPPER(TRIM(H.ALIASNAME)) <> '_CRONTASK_')");
        }

        if (autoscript != null && !autoscript.trim().isEmpty()) {
            // 支持 =APPBEAN.IBM_RL 精确匹配, 否则模糊搜索
            String scriptName = autoscript.trim();
            if (scriptName.startsWith("=")) {
                // 精确匹配: 兼容 CHAR 补空格/大小写
                whereSql.append(" AND UPPER(TRIM(H.AUTOSCRIPT)) = ?");
                params.add(scriptName.substring(1).trim().toUpperCase());
            } else {
                whereSql.append(" AND H.AUTOSCRIPT LIKE ?");
                params.add("%" + scriptName.toUpperCase() + "%");
            }
        }
        if (description != null && !description.trim().isEmpty()) {
            whereSql.append(" AND H.DESCRIPTION LIKE ?");
            params.add("%" + description.trim() + "%");
        }
        if (createperson != null && !createperson.trim().isEmpty()) {
            whereSql.append(" AND H.CREATEPERSON LIKE ?");
            params.add("%" + createperson.trim() + "%");
        }
        if (source != null && !source.trim().isEmpty()) {
            whereSql.append(" AND H.SOURCE LIKE ?");
            params.add("%" + source.trim() + "%");
        }

        // 用户自定义 where(保存查询): 与表单过滤条件用 AND 组合, 保留已收集的参数
        String customWhere = (where != null && !where.trim().isEmpty()) ? where.trim() : null;
        if (customWhere != null) {
            whereSql.append(" AND (").append(customWhere).append(")");
        }

        String whereStr = whereSql.toString();

        // 总数查询
        String countSql = "SELECT COUNT(*) AS total FROM IBM_AUTOSCRIPT_HISTORY H" + whereStr;
        int total = 0;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(countSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    total = rs.getInt("total");
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本历史总数失败: " + e.getMessage(), e);
        }

        // 分页数据查询（不包含 SOURCE 大字段）
        String dataSql = "SELECT H.IBM_AUTOSCRIPT_HISTORYID, H.AUTOSCRIPT, H.VERSION, H.DESCRIPTION, " +
                "H.ALIASNAME, H.HOSTNAME, H.CREATEPERSON, H.CREATETIME, H.HASLD " +
                "FROM IBM_AUTOSCRIPT_HISTORY H " +
                whereStr +
                " ORDER BY H.IBM_AUTOSCRIPT_HISTORYID DESC " +
                "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        int offset = (pageNum - 1) * pageSize;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(dataSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            ps.setInt(params.size() + 1, offset);
            ps.setInt(params.size() + 2, pageSize);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(rowToMap(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本历史列表失败: " + e.getMessage(), e);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("total", total);
        result.put("pageNum", pageNum);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 查询脚本历史记录详情（含 SOURCE）
     */
    public Map<String, Object> queryAutoScriptHistoryDetail(Long historyId) {
        String sql = "SELECT H.* FROM IBM_AUTOSCRIPT_HISTORY H WHERE H.IBM_AUTOSCRIPT_HISTORYID = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, historyId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rowToMap(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本历史详情失败: " + e.getMessage(), e);
        }
        return Collections.emptyMap();
    }

    /**
     * 查询脚本变量
     */
    public List<Map<String, Object>> queryAutoScriptVars(String autoscript) {
        String sql = "SELECT av.* " +
                "FROM AUTOSCRIPTVARS av " +
                "WHERE av.AUTOSCRIPT = ? ORDER BY av.VARTYPE, av.VARNAME";

        List<Map<String, Object>> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, autoscript.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(rowToMap(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询脚本变量失败: " + e.getMessage(), e);
        }
        return result;
    }

    // ========== A_AUTOSCRIPT 审计记录 ==========

    /**
     * 查询脚本审计记录列表（按审计时间 EAUDITTIMESTAMP 倒序，支持 AUTOSCRIPT/SOURCE 模糊过滤）
     */
    public Map<String, Object> queryAuditList(String autoscript, String source, int pageNum, int pageSize) {
        StringBuilder whereSql = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (autoscript != null && !autoscript.trim().isEmpty()) {
            // 支持 =APPBEAN.IBM_RL 精确匹配(比较页面按脚本名取全部记录), 否则模糊搜索
            String scriptName = autoscript.trim();
            if (scriptName.startsWith("=")) {
                whereSql.append(" AND UPPER(TRIM(a.AUTOSCRIPT)) = ?");
                params.add(scriptName.substring(1).trim().toUpperCase());
            } else {
                whereSql.append(" AND a.AUTOSCRIPT LIKE ?");
                params.add("%" + scriptName.toUpperCase() + "%");
            }
        }
        if (source != null && !source.trim().isEmpty()) {
            whereSql.append(" AND a.SOURCE LIKE ?");
            params.add("%" + source.trim() + "%");
        }

        String whereStr = whereSql.toString();

        // 总数查询
        String countSql = "SELECT COUNT(*) AS total FROM A_AUTOSCRIPT a" + whereStr;
        int total = 0;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(countSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    total = rs.getInt("total");
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询 A_AUTOSCRIPT 审计总数失败: " + e.getMessage(), e);
        }

        // 分页数据查询（不包含 SOURCE/BINARYSCRIPTSOURCE 大字段，其余字段全部返回以支持"显示所有列"）
        String dataSql = "SELECT a.EAUDITTRANSID, a.EAUDITUSERNAME, a.EAUDITTIMESTAMP, a.EAUDITTYPE, " +
                "a.ESIGTRANSID, a.AUTOSCRIPT, a.AUTOSCRIPTID, a.VERSION, a.DESCRIPTION, " +
                "a.SCRIPTLANGUAGE, a.STATUS, a.SCHEDULEDSTATUS, a.ACTIVE, a.USERDEFINED, " +
                "a.LOGLEVEL, a.OWNERID, a.OWNERNAME, a.OWNERPHONE, a.OWNEREMAIL, a.OWNER, " +
                "a.CREATEDBYID, a.CREATEDBYNAME, a.CREATEDBYPHONE, a.CREATEDBYEMAIL, a.CREATEDBY, " +
                "a.CREATEDDATE, a.CHANGEBY, a.CHANGEDATE, a.STATUSDATE, a.COMMENTS, a.CATEGORY, " +
                "a.INTERFACE, a.HASLD, a.LANGCODE, a.ORGID, a.SITEID, a.ACTION, " +
                "a.IBM_PACKAGEPATH, a.ROWSTAMP " +
                "FROM A_AUTOSCRIPT a " +
                whereStr +
                " ORDER BY a.EAUDITTIMESTAMP DESC, a.EAUDITTRANSID DESC " +
                "OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";

        int offset = (pageNum - 1) * pageSize;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(dataSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            ps.setInt(params.size() + 1, offset);
            ps.setInt(params.size() + 2, pageSize);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(rowToMap(rs));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询 A_AUTOSCRIPT 审计列表失败: " + e.getMessage(), e);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("rows", rows);
        result.put("total", total);
        result.put("pageNum", pageNum);
        result.put("pageSize", pageSize);
        return result;
    }

    /**
     * 查询脚本审计记录详情（按 EAUDITTRANSID，含 SOURCE，排除 BINARYSCRIPTSOURCE）
     */
    public Map<String, Object> queryAuditDetail(String eaudittransid) {
        String sql = "SELECT a.EAUDITTRANSID, a.EAUDITUSERNAME, a.EAUDITTIMESTAMP, a.EAUDITTYPE, " +
                "a.ESIGTRANSID, a.AUTOSCRIPT, a.AUTOSCRIPTID, a.VERSION, a.DESCRIPTION, " +
                "a.SCRIPTLANGUAGE, a.STATUS, a.SCHEDULEDSTATUS, a.ACTIVE, a.USERDEFINED, " +
                "a.LOGLEVEL, a.OWNERID, a.OWNERNAME, a.OWNERPHONE, a.OWNEREMAIL, a.OWNER, " +
                "a.CREATEDBYID, a.CREATEDBYNAME, a.CREATEDBYPHONE, a.CREATEDBYEMAIL, a.CREATEDBY, " +
                "a.CREATEDDATE, a.CHANGEBY, a.CHANGEDATE, a.STATUSDATE, a.COMMENTS, a.CATEGORY, " +
                "a.INTERFACE, a.HASLD, a.LANGCODE, a.ORGID, a.SITEID, a.ACTION, " +
                "a.IBM_PACKAGEPATH, a.ROWSTAMP, a.SOURCE " +
                "FROM A_AUTOSCRIPT a WHERE a.EAUDITTRANSID = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, eaudittransid.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rowToMap(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("查询审计详情失败: " + e.getMessage(), e);
        }
        return Collections.emptyMap();
    }

    // ========== 工具方法 ==========

    private Map<String, Object> rowToMap(ResultSet rs) throws SQLException {
        Map<String, Object> map = new LinkedHashMap<>();
        var meta = rs.getMetaData();
        int count = meta.getColumnCount();
        for (int i = 1; i <= count; i++) {
            String name = meta.getColumnLabel(i).toUpperCase();
            Object value = rs.getObject(i);
            // 处理 CLOB 类型：连接关闭前读取为字符串
            if (value instanceof java.sql.Clob) {
                java.sql.Clob clob = (java.sql.Clob) value;
                try (java.io.Reader reader = clob.getCharacterStream()) {
                    StringBuilder sb = new StringBuilder();
                    char[] buf = new char[4096];
                    int n;
                    while ((n = reader.read(buf)) != -1) {
                        sb.append(buf, 0, n);
                    }
                    value = sb.toString();
                } catch (java.io.IOException e) {
                    value = null;
                }
            }
            map.put(name, value);
        }
        return map;
    }
}
