import request from '@/utils/request'

// 系统变量(MAXVARS)迁移 API 封装
// 后端脚本: SKS_MIGRATEAPI_MAXVARS (查询/详情/导出/更新/导入)
// 说明: 统一用 POST, 动作走 URL 查询参数 _action, 过滤条件放 JSON 请求体

const SCRIPT = 'SKS_MIGRATEAPI_MAXVARS'

function post(action, query, data) {
  return request({
    url: `/api/script/${SCRIPT}`,
    method: 'post',
    params: Object.assign({ _action: action, _langcode: 'ZH' }, query),
    data: data
  })
}

// 分页查询: { where, pageNum, pageSize } → { maxvarsList:[ 行 ], total, pageNum, pageSize }
export function queryMaxVarsList(data) {
  return post('query', {}, data)
}

// 详情: { maxvarsid } 或 { varname, orgid, siteid } → { maxvarsList:[ 行 ] }
export function getMaxVarsDetail(params) {
  return post('detail', params || {}, {})
}

// 导出(不分页): { where } 或 { maxvarsIds:[...] } → { maxvarsList:[ 行 ] }
export function exportMaxVars(data) {
  return post('export', {}, data || {})
}

// 更新变量值: { maxvarsid, varvalue } 或 { varname, orgid, siteid, varvalue } → { maxvarsList:[ 行 ], updated }
export function updateMaxVars(data) {
  return post('update', {}, data)
}

// 导入: { maxvarsList:[ 行 ] } → { total, updated, deleted, skipped, failed, results }
export function importMaxVars(data, opts) {
  const body = Object.assign({}, data)
  if (opts && opts.errorAssert) body._errorAssert = true
  return post('import', {}, body)
}
