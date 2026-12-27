package com.sks.server.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.sks.server.model.RestResult;
import com.sks.server.service.AppAuthGroupFilterService;
import org.noear.solon.annotation.*;
import org.noear.solon.core.handle.Context;
import org.noear.solon.core.handle.MethodType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 应用安全组授权查询 - 隐藏安全组方案接口（MySQL）
 */
@Controller
public class AppAuthGroupFilterController {

    @Inject
    private AppAuthGroupFilterService appAuthGroupFilterService;

    /**
     * 方案列表
     * GET /solonapi/appauth/groupfilter/list
     */
    @Mapping(value = "/appauth/groupfilter/list", method = MethodType.GET)
    public RestResult<List<Map<String, Object>>> list() {
        return RestResult.ok(appAuthGroupFilterService.listSchemes());
    }

    /**
     * 保存方案（同名覆盖）
     * POST /solonapi/appauth/groupfilter/save
     * body: { name, hiddenGroups: ["GROUP1", "GROUP2"] }
     */
    @Mapping(value = "/appauth/groupfilter/save", method = MethodType.POST)
    public RestResult<Map<String, Object>> save(Context ctx) {
        try {
            JSONObject json = JSON.parseObject(ctx.body());
            if (json == null) {
                return RestResult.error("请求体不能为空");
            }
            List<String> groups = new ArrayList<>();
            JSONArray array = json.getJSONArray("hiddenGroups");
            if (array != null) {
                for (int i = 0; i < array.size(); i++) {
                    String name = array.getString(i);
                    if (name != null && !name.trim().isEmpty()) {
                        groups.add(name.trim());
                    }
                }
            }
            return RestResult.ok(appAuthGroupFilterService.saveScheme(json.getString("name"), groups));
        } catch (Exception e) {
            return RestResult.error(e.getMessage());
        }
    }

    /**
     * 删除方案
     * POST /solonapi/appauth/groupfilter/delete?id=1
     */
    @Mapping(value = "/appauth/groupfilter/delete", method = MethodType.POST)
    public RestResult<Boolean> delete(Long id) {
        try {
            return RestResult.ok(appAuthGroupFilterService.deleteScheme(id));
        } catch (Exception e) {
            return RestResult.error(e.getMessage());
        }
    }
}
