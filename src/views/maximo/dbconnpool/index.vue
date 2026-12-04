<template>
  <section class="query-page">
    <el-card>
      <div class="page-header-row">
        <div>
          <h2>数据库连接池</h2>
          <p class="page-summary">查看当前 JVM 连接池的占用连接、登录用户、SPID 与持续占用时间。接口只读，不关闭或归还连接；集群环境需分别调用各节点。</p>
        </div>
        <div class="header-actions">
          <span v-if="collectedAt" class="collected-at">采集时间：{{ collectedAt }}</span>
          <el-button size="mini" :loading="freeing" :disabled="selectedRows.length === 0" @click="freeSelected(true)">试运行(DryRun)</el-button>
          <el-button type="danger" size="mini" icon="el-icon-close" :loading="freeing" :disabled="selectedRows.length === 0" @click="freeSelected(false)">回收选中连接</el-button>
          <el-button type="primary" icon="el-icon-refresh" size="mini" :loading="loading" @click="loadData">刷新</el-button>
        </div>
      </div>

      <el-alert
        v-if="warning"
        type="warning"
        :closable="false"
        show-icon
        :title="warning"
        style="margin-bottom: 12px;" />

      <el-row :gutter="12" class="summary-row">
        <el-col :span="5">
          <div class="stat-card">
            <div class="stat-label">已用连接 (used)</div>
            <div class="stat-value">{{ summary.usedCount }}</div>
          </div>
        </el-col>
        <el-col :span="5">
          <div class="stat-card">
            <div class="stat-label">空闲连接 (free)</div>
            <div class="stat-value">{{ summary.freeCount }}</div>
          </div>
        </el-col>
        <el-col :span="5">
          <div class="stat-card">
            <div class="stat-label">总连接 (total)</div>
            <div class="stat-value">{{ summary.totalCount }}</div>
          </div>
        </el-col>
        <el-col :span="5">
          <div class="stat-card">
            <div class="stat-label">WatchDog 匹配</div>
            <div class="stat-value">{{ summary.watchMatchedCount }}</div>
          </div>
        </el-col>
        <el-col :span="4">
          <div class="stat-card">
            <div class="stat-label">WatchDog 缺失</div>
            <div class="stat-value">{{ summary.watchUnavailableCount }}</div>
          </div>
        </el-col>
      </el-row>

      <el-table
        v-loading="loading"
        :data="list"
        border
        stripe
        size="mini"
        style="width: 100%"
        @selection-change="handleSelectionChange">
        <el-table-column type="selection" width="45" align="center" />
        <el-table-column prop="conRefId" label="连接引用ID" width="120" />
        <el-table-column prop="loginUserName" label="登录用户" min-width="170" show-overflow-tooltip>
          <template slot-scope="scope">{{ scope.row.loginUserName || '-' }}</template>
        </el-table-column>
        <el-table-column prop="spid" label="SPID / APPL_ID" min-width="240" show-overflow-tooltip>
          <template slot-scope="scope">{{ scope.row.spid || '-' }}</template>
        </el-table-column>
        <el-table-column label="占用开始时间" width="180">
          <template slot-scope="scope">{{ formatTime(scope.row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="持续占用" width="110">
          <template slot-scope="scope">{{ formatMinutes(scope.row.occupiedMinutes) }}</template>
        </el-table-column>
        <el-table-column label="WatchDog 状态" width="130">
          <template slot-scope="scope">
            <el-tag :type="watchTagType(scope.row.watchStatus)" size="mini">{{ scope.row.watchStatus || '-' }}</el-tag>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && list.length === 0" description="当前连接池无占用连接" />
    </el-card>
  </section>
</template>

<script>
import { listDbConnPool, freeDbConnections } from '@/api/dbconnpool'

export default {
  name: 'DbConnPool',
  data() {
    return {
      loading: false,
      freeing: false,
      selectedRows: [],
      summary: {},
      list: [],
      warning: '',
      collectedAt: ''
    }
  },
  mounted() {
    this.loadData()
  },
  methods: {
    loadData() {
      this.loading = true
      listDbConnPool().then(res => {
        const body = (res && res.data) || {}
        if (body.status === 'error') {
          this.summary = {}
          this.list = []
          this.warning = ''
          this.collectedAt = ''
          this.$message.error(body.message || '查询连接池失败')
          return
        }
        const data = body.data || {}
        this.summary = data.summary || {}
        this.list = data.list || []
        this.warning = data.warning || ''
        this.collectedAt = this.formatTime(this.summary.collectedAt)
      }).catch(err => {
        this.summary = {}
        this.list = []
        this.warning = ''
        this.collectedAt = ''
        this.$message.error('查询连接池失败: ' + (err.message || String(err)))
      }).finally(() => {
        this.loading = false
      })
    },
    handleSelectionChange(rows) {
      this.selectedRows = rows || []
    },
    // dryRun=true 只匹配不回收; false 时二次确认后执行 freeConnection
    freeSelected(dryRun) {
      const ids = this.selectedRows
        .map(row => row.conRefId)
        .filter(id => id !== null && id !== undefined && String(id) !== '')
      if (ids.length === 0) {
        this.$message.warning('选中记录缺少 conRefId')
        return
      }
      if (dryRun) {
        this.doFree(ids, true)
        return
      }
      this.$confirm('确认回收选中的 ' + ids.length + ' 个连接？将递减引用计数并归还连接池，当前请求自身连接会被跳过。', '回收连接', {
        type: 'warning',
        confirmButtonText: '确认回收',
        cancelButtonText: '取消'
      }).then(() => {
        this.doFree(ids, false)
      }).catch(() => {})
    },
    doFree(ids, dryRun) {
      this.freeing = true
      freeDbConnections(ids, { dryRun }).then(res => {
        const body = (res && res.data) || {}
        if (body.status === 'error') {
          this.$message.error(body.message || '回收连接失败')
          return
        }
        const data = body.data || {}
        this.showFreeResult(data, dryRun)
        if (!dryRun && (data.freed || []).length > 0) {
          this.loadData()
        }
      }).catch(err => {
        this.$message.error('回收连接失败: ' + (err.message || String(err)))
      }).finally(() => {
        this.freeing = false
      })
    },
    showFreeResult(data, dryRun) {
      const freed = data.freed || []
      const failed = data.failed || []
      const skipped = data.skippedSelf || []
      const notFound = data.notFound || []
      const matched = data.matched || []
      const lines = [
        '请求 ' + (data.requested || []).length + ' 个，匹配 ' + matched.length + ' 个',
        (dryRun ? '可回收' : '已回收') + ' ' + freed.length + ' 个',
        '跳过(当前请求自身) ' + skipped.length + ' 个',
        '不存在 ' + notFound.length + ' 个',
        '失败 ' + failed.length + ' 个'
      ]
      if (failed.length > 0) {
        lines.push('')
        failed.forEach(item => {
          lines.push('conRefId ' + item.conRefId + ': ' + (item.message || '未知错误'))
        })
      }
      if (notFound.length > 0) {
        lines.push('不存在的 conRefId: ' + notFound.join(', '))
      }
      this.$alert(lines.join('<br/>'), dryRun ? '试运行结果' : '回收结果', {
        dangerouslyUseHTMLString: true,
        type: failed.length > 0 ? 'warning' : 'success'
      })
    },
    formatTime(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      const time = Number(value)
      if (isNaN(time) || time <= 0) {
        return String(value)
      }
      const date = new Date(time)
      const pad = n => (n < 10 ? '0' + n : '' + n)
      return date.getFullYear() + '-' + pad(date.getMonth() + 1) + '-' + pad(date.getDate()) +
        ' ' + pad(date.getHours()) + ':' + pad(date.getMinutes()) + ':' + pad(date.getSeconds())
    },
    formatMinutes(value) {
      if (value === null || value === undefined || value === '') {
        return '-'
      }
      return value + ' 分钟'
    },
    watchTagType(status) {
      if (status === 'ACTIVE') return 'success'
      if (status === 'CLOSED') return 'warning'
      if (status === 'ERROR') return 'danger'
      return 'info'
    }
  }
}
</script>

<style lang="scss" scoped>
.query-page {
  padding: 16px;
}
.page-header-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}
.page-header-row h2 {
  margin: 0 0 4px 0;
  font-size: 18px;
  font-weight: 600;
}
.page-summary {
  color: #606266;
  margin: 0;
  font-size: 13px;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.collected-at {
  color: #909399;
  font-size: 12px;
}
.summary-row {
  margin-bottom: 16px;
}
.stat-card {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 10px 12px;
  background: #fafafa;
}
.stat-label {
  color: #909399;
  font-size: 12px;
}
.stat-value {
  margin-top: 4px;
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}
</style>
