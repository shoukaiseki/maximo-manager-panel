import request from '@/utils/request'
import solonRequest from './solonapi'

// 应用安全组授权查询 API 封装
// 后端脚本: SKS_MIGRATEAPI_MAXAPPS (appauth / appauthDetail)
// 说明: POST, _action 走 URL 查询参数, 过滤条件放 JSON 请求体

const SCRIPT = 'SKS_MIGRATEAPI_MAXAPPS'

function post(action, query, data) {
  return request({
    url: `/api/script/${SCRIPT}`,
    method: 'post',
    params: Object.assign({ _action: action }, query || {}),
    data: data || {}
  })
}

/**
 * 应用安全组授权列表: 只返回 APPLICATIONAUTH 中存在授权的应用
 * data: { app, description, tab, where, pageNum, pageSize }
 * → { maxappsList:[ 行 + GROUPS:[{GROUPNAME, DESCRIPTION}] ], total, pageNum, pageSize }
 */
export function queryAppAuthList(data, langcode) {
  return post('appauth', { _langcode: langcode || 'ZH' }, data)
}

/**
 * 应用授权详情
 * → { maxappsList:[ 应用行 ], OPTIONS:[{OPTIONNAME, DESCRIPTION, GROUPS}], GROUPS:[{GROUPNAME, DESCRIPTION, OPTIONS}] }
 */
export function getAppAuthDetail(app, langcode) {
  return post('appauthDetail', { app: app, _langcode: langcode || 'ZH' }, {})
}

// ======== 隐藏安全组方案（MySQL） ========

// 方案列表 → [{ id, name, hiddenGroups:[...], hiddenCount, updatedAt }]
export function listGroupFilterSchemes() {
  return solonRequest({
    url: '/appauth/groupfilter/list',
    method: 'get'
  })
}

// 保存方案（同名覆盖）data: { name, hiddenGroups: [...] }
export function saveGroupFilterScheme(data) {
  return solonRequest({
    url: '/appauth/groupfilter/save',
    method: 'post',
    data
  })
}

// 删除方案
export function deleteGroupFilterScheme(id) {
  return solonRequest({
    url: '/appauth/groupfilter/delete',
    method: 'post',
    params: { id }
  })
}
