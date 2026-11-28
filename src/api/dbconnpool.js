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
