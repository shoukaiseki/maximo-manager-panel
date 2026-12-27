<template>
  <section class="compare-page">
    <el-card>
      <div class="page-header-row">
        <div class="header-left">
          <el-button size="mini" icon="el-icon-back" @click="goBack">返回</el-button>
          <div>
            <h2>脚本版本比较</h2>
            <p class="page-summary">
              {{ autoscript || '-' }} · 左侧选择历史/审计记录，右侧对比该记录源码与当前脚本源码
            </p>
          </div>
        </div>
        <div class="header-actions">
          <el-tag size="mini" type="info">当前版本 V{{ currentVersion || '-' }}</el-tag>
          <el-button size="mini" icon="el-icon-refresh" :loading="loadingRecords" @click="loadAll">刷新</el-button>
        </div>
      </div>

      <div class="compare-body">
        <!-- 左: 历史/审计记录 -->
        <aside class="record-pane">
          <div class="pane-title">
            <span>历史 / 审计记录</span>
            <span class="pane-count">{{ displayRecords.length }} / {{ records.length }} 条</span>
          </div>
          <div class="pane-toolbar">
            <el-radio-group v-model="typeFilter" size="mini">
              <el-radio-button label="all">全部</el-radio-button>
              <el-radio-button label="history">历史</el-radio-button>
              <el-radio-button label="audit">审计</el-radio-button>
            </el-radio-group>
            <el-input v-model="keyword" size="mini" clearable placeholder="版本/人员/主机过滤" style="width: 150px;" />
          </div>
          <div class="pane-toolbar pane-toolbar-sub">
            <span class="toolbar-label">历史类型</span>
            <el-select v-model="historyType" size="mini" style="width: 160px;" :disabled="loadingRecords">
              <el-option label="全部" value="all" />
              <el-option label="修改历史" value="manual" />
              <el-option label="定时任务备份" value="crontask" />
            </el-select>
          </div>
          <div class="record-list" v-loading="loadingRecords">
            <div
              v-for="item in displayRecords"
              :key="item.key"
              class="record-item"
              :class="{ active: item.key === selectedKey }"
              @click="selectRecord(item)">
              <div class="record-head">
                <el-tag size="mini" :type="item.type === 'history' ? '' : 'warning'">
                  {{ item.type === 'history' ? '历史记录' : '审计记录' }}
                </el-tag>
                <span class="record-version">V{{ item.version || '-' }}</span>
                <span class="record-time">{{ item.timeText || '-' }}</span>
              </div>
              <div class="record-body">
                <template v-if="item.type === 'history'">
                  <span class="kv"><em>推送人别名</em>{{ item.alias || '-' }}</span>
                  <span class="kv"><em>主机名</em>{{ item.host || '-' }}</span>
                  <span class="kv"><em>创建人</em>{{ item.createperson || '-' }}</span>
                </template>
                <template v-else>
                  <span class="kv"><em>审计人</em>{{ item.auditUser || '-' }}</span>
                  <span class="kv"><em>操作</em>{{ auditTypeLabel(item.auditType) }}</span>
                </template>
                <span v-if="item.description" class="kv kv-full"><em>描述</em>{{ item.description }}</span>
              </div>
            </div>
            <el-empty v-if="!loadingRecords && displayRecords.length === 0" description="暂无历史/审计记录" />
          </div>
        </aside>

        <!-- 右: 源码比较 -->
        <div class="diff-pane">
          <div class="pane-title">
            <span>源码比较</span>
            <span v-if="selectedRecord" class="diff-legend">
              <span class="legend legend-left">
                左: {{ selectedRecord.type === 'history' ? '历史记录' : '审计记录' }} V{{ selectedRecord.version || '-' }}
              </span>
              <span class="legend legend-right">右: 当前版本 V{{ currentVersion || '-' }}</span>
            </span>
          </div>
          <div class="diff-container-wrap" v-loading="loadingDiff">
            <div ref="diffContainer" class="diff-container"></div>
            <div v-if="diffEmpty" class="diff-empty">
              <el-empty :description="loadingDiff ? '加载源码...' : '点击左侧记录查看源码比较'" />
            </div>
          </div>
        </div>
      </div>
    </el-card>
  </section>
</template>

<script>
import {
  getAutoScriptAuditDetail,
  getAutoScriptAuditList,
  getAutoScriptHistory,
  getAutoScriptHistoryDetail,
  getAutoScriptSource
} from '@/api/autoscript'
import { parseTime } from '@/utils/ruoyi'

// SCRIPTLANGUAGE 到 Monaco 语言映射
const LANG_MAP = {
  'javascript': 'javascript', 'js': 'javascript', 'JS': 'javascript',
  'JavaScript': 'javascript', 'nashorn': 'javascript', 'Nashorn': 'javascript',
  'ecmascript': 'javascript', 'ECMAScript': 'javascript',
  'python': 'python', 'jython': 'python', 'py': 'python', 'MBR': 'python'
}

// 审计操作类型
const AUDIT_TYPE_MAP = {
  I: '新增',
  U: '修改',
  D: '删除'
}

const PAGE_SIZE = 500
const MAX_RECORDS = 5000

export default {
  name: 'AutoScriptCompare',
  data() {
    return {
      autoscript: '',
      loadingRecords: false,
      loadingDiff: false,
      records: [],
      auditRecords: [],
      historySeq: 0,
      typeFilter: 'all',
      historyType: 'manual',
      keyword: '',
      selectedKey: '',
      currentSource: '',
      currentVersion: '',
      scriptLanguage: 'plaintext',
      diffEmpty: true,
      diffEditor: null,
      originalModel: null,
      modifiedModel: null
    }
  },
  computed: {
    selectedRecord() {
      return this.records.find(item => item.key === this.selectedKey) || null
    },
    displayRecords() {
      const kw = String(this.keyword || '').trim().toLowerCase()
      return this.records.filter(item => {
        if (this.typeFilter !== 'all' && item.type !== this.typeFilter) return false
        if (!kw) return true
        return [item.version, item.alias, item.host, item.createperson, item.auditUser, item.timeText, item.description]
          .some(val => val !== null && val !== undefined && String(val).toLowerCase().indexOf(kw) >= 0)
      })
    }
  },
  watch: {
    // 切换历史类型后按类型重新查询历史记录(与 maxscripthistory 页面同一个接口参数)
    historyType() {
      if (this.loadingRecords) return
      this.refreshHistory()
    }
  },
  created() {
    this.autoscript = String(this.$route.query.autoscript || '').trim()
  },
  mounted() {
    if (!this.autoscript) {
      this.$message.warning('缺少脚本名称参数')
      return
    }
    // 先取当前源码, 再加载记录(保证选中记录后能直接比对)
    this.loadCurrentSource().finally(() => this.loadRecords())
  },
  beforeDestroy() {
    this.disposeDiff()
  },
  methods: {
    goBack() {
      this.$router.push('/maxsys/maxscript')
    },
    loadAll() {
      this.loadCurrentSource()
      this.loadRecords()
    },
    loadCurrentSource() {
      return getAutoScriptSource(this.autoscript).then(res => {
        if (res.code === 200 && res.data) {
          this.currentSource = res.data.SOURCE || ''
          this.currentVersion = res.data.VERSION || ''
          this.scriptLanguage = LANG_MAP[res.data.SCRIPTLANGUAGE] || 'plaintext'
        }
      }).catch(err => {
        this.$message.error('获取当前脚本源码失败: ' + (err.message || String(err)))
      })
    },
    // 分页拉取全量记录(最多 MAX_RECORDS 条)
    fetchAllRecords(fetcher) {
      const all = []
      const loadPage = pageNum => fetcher(pageNum).then(page => {
        all.push(...page.rows)
        if (page.rows.length > 0 && all.length < page.total && all.length < MAX_RECORDS) {
          return loadPage(pageNum + 1)
        }
        return all
      })
      return loadPage(1)
    },
    toPage(res) {
      if (res.code === 200 && res.data) {
        return { rows: res.data.rows || [], total: res.data.total || 0 }
      }
      throw new Error(res.message || '查询失败')
    },
    loadRecords() {
      this.loadingRecords = true
      this.fetchAllRecords(pageNum => getAutoScriptAuditList({
        autoscript: '=' + this.autoscript,
        pageNum: pageNum,
        pageSize: PAGE_SIZE
      }).then(res => this.toPage(res))).then(auditRows => {
        this.auditRecords = auditRows.map(row => ({
          key: 'A' + row.EAUDITTRANSID,
          type: 'audit',
          id: row.EAUDITTRANSID,
          version: row.VERSION,
          timeText: this.formatTime(row.EAUDITTIMESTAMP),
          sortTime: this.toSortTime(row.EAUDITTIMESTAMP),
          auditUser: row.EAUDITUSERNAME,
          auditType: row.EAUDITTYPE,
          description: row.DESCRIPTION
        }))
        return this.refreshHistory()
      }).catch(err => {
        this.loadingRecords = false
        this.$message.error('加载历史/审计记录失败: ' + (err.message || String(err)))
      })
    },
    // 按当前历史类型重新查询历史记录(全部/修改历史/定时任务备份), 审计记录沿用已加载数据
    refreshHistory() {
      const seq = ++this.historySeq
      this.loadingRecords = true
      return this.fetchAllRecords(pageNum => getAutoScriptHistory({
        autoscript: '=' + this.autoscript,
        historyType: this.historyType === 'all' ? undefined : this.historyType,
        pageNum: pageNum,
        pageSize: PAGE_SIZE
      }).then(res => this.toPage(res))).then(historyRows => {
        if (seq !== this.historySeq) return
        const list = historyRows.map(row => ({
          key: 'H' + row.IBM_AUTOSCRIPT_HISTORYID,
          type: 'history',
          id: row.IBM_AUTOSCRIPT_HISTORYID,
          version: row.VERSION,
          timeText: this.formatTime(row.CREATETIME),
          sortTime: this.toSortTime(row.CREATETIME),
          alias: row.ALIASNAME,
          host: row.HOSTNAME,
          createperson: row.CREATEPERSON,
          description: row.DESCRIPTION
        })).concat(this.auditRecords)
        list.sort((a, b) => b.sortTime - a.sortTime)
        this.records = list
        this.selectAfterRefresh()
      }).catch(err => {
        if (seq === this.historySeq) {
          this.$message.error('加载历史记录失败: ' + (err.message || String(err)))
        }
      }).finally(() => {
        if (seq === this.historySeq) this.loadingRecords = false
      })
    },
    // 刷新后保留仍存在的选中记录, 否则自动选中过滤后最新一条
    selectAfterRefresh() {
      const stillVisible = this.selectedKey && this.displayRecords.some(item => item.key === this.selectedKey)
      if (stillVisible) return
      if (this.selectedKey) {
        this.selectedKey = ''
        this.diffEmpty = true
        this.disposeDiff()
      }
      const first = this.displayRecords[0]
      if (first) this.selectRecord(first)
    },
    selectRecord(item) {
      if (!item || this.selectedKey === item.key) return
      this.selectedKey = item.key
      this.loadingDiff = true
      this.diffEmpty = true
      const applySource = source => {
        this.loadingDiff = false
        this.diffEmpty = false
        this.$nextTick(() => {
          this.initDiff(source || '', this.currentSource || '')
        })
      }
      if (item.type === 'history') {
        getAutoScriptHistoryDetail(item.id).then(res => {
          if (res.code === 200 && res.data) {
            applySource(res.data.SOURCE || '')
          } else {
            this.loadingDiff = false
            this.$message.error(res.message || '获取历史记录源码失败')
          }
        }).catch(err => {
          this.loadingDiff = false
          this.$message.error('获取历史记录源码失败: ' + (err.message || String(err)))
        })
      } else {
        getAutoScriptAuditDetail(item.id).then(res => {
          if (res.code === 200 && res.data) {
            applySource(res.data.SOURCE || '')
          } else {
            this.loadingDiff = false
            this.$message.error(res.message || '获取审计记录源码失败')
          }
        }).catch(err => {
          this.loadingDiff = false
          this.$message.error('获取审计记录源码失败: ' + (err.message || String(err)))
        })
      }
    },
    initDiff(originalCode, modifiedCode) {
      const container = this.$refs.diffContainer
      if (!container) return
      import(/* webpackChunkName: "monaco" */ 'monaco-editor').then(monaco => {
        this.disposeDiff()
        this.diffEditor = monaco.editor.createDiffEditor(container, {
          readOnly: true,
          automaticLayout: true,
          renderSideBySide: true,
          ignoreTrimWhitespace: false,
          scrollBeyondLastLine: false,
          fontSize: 12,
          minimap: { enabled: false },
          wordWrap: 'on'
        })
        this.originalModel = monaco.editor.createModel(originalCode, this.scriptLanguage)
        this.modifiedModel = monaco.editor.createModel(modifiedCode, this.scriptLanguage)
        this.diffEditor.setModel({ original: this.originalModel, modified: this.modifiedModel })
      }).catch(err => {
        console.error('Monaco DiffEditor 加载失败:', err)
        this.$message.error('源码比较组件加载失败: ' + (err.message || String(err)))
      })
    },
    disposeDiff() {
      if (this.diffEditor) {
        this.diffEditor.dispose()
        this.diffEditor = null
      }
      if (this.originalModel) {
        this.originalModel.dispose()
        this.originalModel = null
      }
      if (this.modifiedModel) {
        this.modifiedModel.dispose()
        this.modifiedModel = null
      }
    },
    formatTime(val) {
      if (val === null || val === undefined || val === '') return ''
      let text
      if (typeof val === 'number' || /^\d{13}$/.test(String(val))) {
        text = parseTime(Number(val))
      } else {
        text = parseTime(String(val))
      }
      // 无法解析时 parseTime 会返回 NaN-NaN-NaN, 回退原始值
      if (!text || text.indexOf('NaN') >= 0) {
        return String(val)
      }
      return text
    },
    toSortTime(val) {
      if (val === null || val === undefined || val === '') return 0
      if (typeof val === 'number') return val
      const text = String(val).trim()
      if (/^\d{13}$/.test(text)) return Number(text)
      const ms = Date.parse(text.replace(/-/g, '/'))
      return isNaN(ms) ? 0 : ms
    },
    auditTypeLabel(type) {
      return AUDIT_TYPE_MAP[type] || type || '-'
    }
  }
}
</script>

<style lang="scss" scoped>
.compare-page {
  padding: 16px;
}
.page-header-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 14px;
}
.header-left {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  h2 {
    margin: 0 0 4px 0;
    font-size: 18px;
    font-weight: 600;
  }
}
.page-summary {
  margin: 0;
  font-size: 13px;
  color: #606266;
}
.header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
}
.compare-body {
  display: flex;
  gap: 14px;
  align-items: stretch;
}
.record-pane {
  width: 400px;
  flex: 0 0 400px;
  display: flex;
  flex-direction: column;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  overflow: hidden;
}
.diff-pane {
  flex: 1;
  min-width: 0;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  overflow: hidden;
}
.pane-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px 12px;
  background: #f5f7fa;
  border-bottom: 1px solid #ebeef5;
  font-size: 13px;
  font-weight: 600;
  color: #303133;
}
.pane-count {
  font-weight: 400;
  color: #909399;
  font-size: 12px;
}
.pane-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 8px 12px;
  border-bottom: 1px solid #ebeef5;
}
.pane-toolbar-sub {
  border-bottom: 1px solid #ebeef5;
  background: #fafafa;
}
.toolbar-label {
  font-size: 12px;
  color: #909399;
}
.record-list {
  flex: 1;
  max-height: calc(100vh - 300px);
  min-height: 420px;
  overflow-y: auto;
  padding: 8px;
}
.record-item {
  padding: 8px 10px;
  margin-bottom: 8px;
  border: 1px solid #ebeef5;
  border-left: 3px solid #c0c4cc;
  border-radius: 4px;
  cursor: pointer;
  transition: all 0.15s;
  background: #fff;
  &:hover {
    border-color: #c6e2ff;
    background: #f5faff;
  }
  &.active {
    border-left-color: #409eff;
    border-color: #b3d8ff;
    background: #ecf5ff;
  }
}
.record-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.record-version {
  font-size: 12px;
  font-weight: 600;
  color: #303133;
}
.record-time {
  margin-left: auto;
  font-size: 12px;
  color: #909399;
}
.record-body {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 14px;
}
.kv {
  font-size: 12px;
  color: #303133;
  word-break: break-all;
  em {
    font-style: normal;
    color: #909399;
    margin-right: 4px;
  }
}
.kv-full {
  flex: 0 0 100%;
}
.diff-legend {
  display: flex;
  gap: 12px;
  font-weight: 400;
  font-size: 12px;
}
.legend-left {
  color: #e6a23c;
}
.legend-right {
  color: #67c23a;
}
.diff-container-wrap {
  position: relative;
  height: calc(100vh - 300px);
  min-height: 420px;
}
.diff-container {
  width: 100%;
  height: 100%;
}
.diff-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
}
</style>
