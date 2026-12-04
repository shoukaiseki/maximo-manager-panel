import request from '@/utils/request'

// 数据库连接池查询（只读）
// 后端脚本: SKS_DBCONN_POOL_MANAGE，当前仅支持 _action=list
const SCRIPT = 'SKS_DBCONN_POOL_MANAGE'

export function listDbConnPool() {
  return request({
    url: `/api/script/${SCRIPT}`,
    method: 'post',
    params: { _action: 'list' }
  })
}

// 按 conRefId 批量回收连接（SKS_DBCONN_POOL_MANAGE?_action=free）
// dryRun=true 时只匹配不执行 freeConnection
export function freeDbConnections(conRefIds, opts) {
  const params = { _action: 'free' }
  if (opts && opts.dryRun) {
    params._dryRun = 'true'
  }
  return request({
    url: `/api/script/${SCRIPT}`,
    method: 'post',
    params,
    data: { conRefIds: conRefIds || [] }
  })
}
