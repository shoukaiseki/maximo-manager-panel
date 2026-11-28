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
        style="width: 100%">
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
import { listDbConnPool } from '@/api/dbconnpool'

export default {
  name: 'DbConnPool',
  data() {
    return {
      loading: false,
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
