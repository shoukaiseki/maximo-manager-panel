<template>
  <section class="history-page">
    <el-card>
      <div class="page-header-row">
        <div>
          <h2>脚本历史记录查询</h2>
          <p class="page-summary">查询 IBM_AUTOSCRIPT_HISTORY 脚本历史记录，支持脚本名称、描述、创建人模糊过滤，按历史ID倒序。</p>
        </div>
        <div class="header-actions">
          <saved-query-panel ref="savedQuery" appname="AUTOSCRIPT_HISTORY" :default-where="savedWhere" @whereChange="handleQuery" />
        </div>
      </div>

      <el-tabs v-model="historyType" class="history-type-tabs" @tab-click="handleQuery">
        <el-tab-pane label="全部" name="all" />
        <el-tab-pane label="修改历史" name="manual" />
        <el-tab-pane label="定时任务备份" name="crontask" />
      </el-tabs>

      <el-form :model="formData" ref="queryForm" :inline="true" label-width="80px" @submit.native.prevent>
        <el-form-item label="脚本名称">
          <el-input v-model="formData.autoscript" placeholder="模糊搜索，=APPBEAN.IBM_RL 精确" clearable @keyup.enter.native="handleQuery" style="width:200px" />
        </el-form-item>
        <el-form-item label="脚本描述">
          <el-input v-model="formData.description" placeholder="DESCRIPTION 模糊搜索" clearable @keyup.enter.native="handleQuery" style="width:200px" />
        </el-form-item>
        <el-form-item label="创建人">
          <el-input v-model="formData.createperson" placeholder="CREATEPERSON 模糊搜索" clearable @keyup.enter.native="handleQuery" style="width:200px" />
        </el-form-item>
        <el-form-item label="脚本内容">
          <el-input v-model="formData.source" placeholder="SOURCE 模糊搜索" clearable @keyup.enter.native="handleQuery" style="width:200px" />
        </el-form-item>
        <el-form-item>
          <el-button type="cyan" icon="el-icon-search" size="mini" :loading="loading" @click="handleQuery">搜索</el-button>
          <el-button icon="el-icon-refresh" size="mini" @click="resetForm">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="result-panel">
        <SksTable
          width="100%"
          :showTableColumnButton="true"
          :showRefreshButton="false"
          :mainTable="mainTable"
          :visibleTop="true"
          :highlight-current-row="true"
          @rowClickAfter="handleRowClick"
          @refresh="fetchList">
          <template slot="tableColumnList-after">
            <el-table-column label="操作" width="100" fixed="right">
              <template slot-scope="scope">
                <el-button type="text" size="small" @click.stop="showDetail(scope.row)">详情</el-button>
              </template>
            </el-table-column>
          </template>
          <template slot="none-AUTOSCRIPT" slot-scope="scope">
            <el-link type="primary" :underline="false" @click.stop="showDetail(scope.row)">{{ scope.row.AUTOSCRIPT }}</el-link>
          </template>
          <template slot="none-CREATETIME" slot-scope="scope">
            {{ formatCreateTime(scope.row.CREATETIME) }}
          </template>
          <template slot="default"></template>
        </SksTable>
        <el-empty v-if="!loading && total === 0 && hasSearched" description="暂无查询结果" />
        <el-empty v-if="!loading && total === 0 && !hasSearched" description="请输入关键词后点击搜索" />
      </div>
    </el-card>

    <!-- 详情弹窗 -->
    <el-dialog :title="'历史详情: ' + detailDialog.name" :visible.sync="detailDialog.visible" width="85%" top="2vh" :close-on-click-modal="false" @closed="onDetailClosed">
      <div v-loading="detailDialog.loading" style="max-height:82vh;overflow-y:auto">
        <div v-if="Object.keys(detailInfo).length > 0">
          <p class="section-title">历史记录信息</p>
          <el-form label-width="140px" size="small">
            <el-row :gutter="16" type="flex" class="detail-row">
              <el-col :span="8" v-for="(val, key) in detailInfo" :key="key">
                <el-form-item :label="getFieldLabel(key)">
                  <el-input :value="formatVal(val)" readonly size="small" />
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>

          <!-- SOURCE 显示在最下面，Monaco Editor -->
          <p class="section-title">脚本源码 (SOURCE)</p>
          <div ref="monacoContainer" style="height:60vh;border:1px solid #dcdfe6"></div>
        </div>
        <el-empty v-else-if="!detailDialog.loading" description="暂无历史记录" />
      </div>
    </el-dialog>
  </section>
</template>

<script>
import { getAutoScriptHistory, getAutoScriptHistoryDetail } from '@/api/autoscript'
import { sksPageMixin } from 'sks-plugin-el-erp/lib/sks-page'
import { parseTime } from '@/utils/ruoyi'
import { stringTrim } from '@/utils/sks'
import SavedQueryPanel from '@/views/components/SavedQueryPanel.vue'

// SCRIPTLANGUAGE 到 Monaco 语言映射
const LANG_MAP = {
  'javascript': 'javascript', 'js': 'javascript', 'JS': 'javascript',
  'JavaScript': 'javascript', 'nashorn': 'javascript', 'Nashorn': 'javascript',
  'ecmascript': 'javascript', 'ECMAScript': 'javascript',
  'python': 'python', 'jython': 'python', 'py': 'python', 'MBR': 'python'
}

// 字段中文标签
const FIELD_LABELS = {
  IBM_AUTOSCRIPT_HISTORYID: '历史记录ID', AUTOSCRIPT: '脚本', VERSION: '版本',
  DESCRIPTION: '描述', ALIASNAME: '推送人别名', HOSTNAME: '主机名',
  CREATEPERSON: '创建人', CREATETIME: '创建时间', HASLD: '具有详细描述',
  SOURCE: '脚本源码', SCRIPTLANGUAGE: '脚本语言', STATUS: '状态',
  SCHEDULEDSTATUS: '已调度状态', COMMENTS: '注释', OWNERID: '所有者',
  OWNERNAME: '姓名', OWNERPHONE: '电话', OWNEREMAIL: '电子邮件',
  CREATEDBYID: '创建者', ORGID: '组织', SITEID: '地点', ACTION: '操作',
  CREATEDDATE: '创建日期', CATEGORY: '类型', STATUSDATE: '状态日期',
  CHANGEDATE: '变更日期', OWNER: '所有者人员', CREATEDBY: '创建人',
  CHANGEBY: '变更人', AUTOSCRIPTID: '唯一标识', LANGCODE: '语言代码',
  USERDEFINED: '用户定义', LOGLEVEL: '日志级别', INTERFACE: '是接口',
  ACTIVE: '活动', IBM_PACKAGEPATH: '包路径', CREATEDBYPHONE: '创建者电话',
  CREATEDBYNAME: '创建者姓名', CREATEDBYEMAIL: '创建者邮箱',
  L_DESCRIPTION: '中文描述', ROWSTAMP: '行时间戳'
}

export default {
  name: 'AutoScriptHistory',
  components: {
    SavedQueryPanel
  },
  mixins: [
    sksPageMixin
  ],
  data() {
    return {
      loading: false,
      hasSearched: false,
      total: 0,
      historyType: 'manual',
      formData: { autoscript: '', description: '', createperson: '', source: '' },
      detailDialog: { visible: false, name: '', loading: false },
      detailData: {},
      monacoEditor: null,
      savedWhere: ''
    }
  },
  computed: {
    // 详情信息（排除 SOURCE，SOURCE 在底部 Monaco 中显示）
    detailInfo() {
      const info = {}
      for (const key of Object.keys(this.detailData)) {
        if (key === 'SOURCE') continue
        info[key] = this.detailData[key]
      }
      return info
    }
  },
  created() {
    const autoscript = this.$route.query && this.$route.query.autoscript
    if (autoscript) {
      this.formData.autoscript = String(autoscript)
    }
  },
  mounted() {
    if (this.mainTable) {
      this.mainTable.onPageChange = (page, limit) => {
        this.handlePageChange(page, limit)
      }
    }
    if (this.formData.autoscript) {
      this.handleQuery()
    }
  },
  methods: {
    initMainTableParam() {
      return {
        ownerName: 'IBM_AUTOSCRIPT_HISTORY',
        uniqueId: 'autoscript-history',
        sksAppName: 'autoscript-history',
        tableColumnListEnable: true,
        showPagination: true,
        showTable: true,
        showAllColumnButton: true,
        showTablePropName: false,
        serverPagination: true,
        total: 0,
        queryParams: {
          pageNum: 1,
          pageSize: 20
        },
        tableColumnList:
          this.sksUtils.newTableColumnList([
            { prop: 'AUTOSCRIPT', label: '脚本名称', minWidth: 180, htmlType: 'none' },
            { prop: 'VERSION', label: '版本', width: 90 },
            { prop: 'DESCRIPTION', label: '描述', minWidth: 180 },
            { prop: 'ALIASNAME', label: '推送人别名', width: 120 },
            { prop: 'HOSTNAME', label: '主机名', width: 130 },
            { prop: 'CREATEPERSON', label: '创建人', width: 120 },
            { prop: 'CREATETIME', label: '创建时间', width: 170, htmlType: 'none' },
            // 以下字段默认隐藏，"显示所有列"后可见
            { prop: 'IBM_AUTOSCRIPT_HISTORYID', label: '历史记录ID', width: 120, visible: false },
            { prop: 'HASLD', label: '具有详细描述', width: 100, visible: false },
            { prop: 'SCRIPTLANGUAGE', label: '脚本语言', width: 100, visible: false },
            { prop: 'STATUS', label: '状态', width: 80, visible: false },
            { prop: 'SCHEDULEDSTATUS', label: '已调度状态', width: 90, visible: false },
            { prop: 'COMMENTS', label: '注释', minWidth: 150, visible: false },
            { prop: 'OWNERID', label: '所有者', minWidth: 120, visible: false },
            { prop: 'OWNERNAME', label: '姓名', minWidth: 100, visible: false },
            { prop: 'OWNERPHONE', label: '电话', minWidth: 110, visible: false },
            { prop: 'OWNEREMAIL', label: '电子邮件', minWidth: 150, visible: false },
            { prop: 'OWNER', label: '所有者人员', minWidth: 120, visible: false },
            { prop: 'CREATEDBYID', label: '创建者', minWidth: 120, visible: false },
            { prop: 'CREATEDBY', label: '创建人', minWidth: 100, visible: false },
            { prop: 'CREATEDDATE', label: '创建日期', width: 160, visible: false },
            { prop: 'CHANGEBY', label: '变更人', minWidth: 100, visible: false },
            { prop: 'CHANGEDATE', label: '变更日期', width: 160, visible: false },
            { prop: 'STATUSDATE', label: '状态日期', width: 160, visible: false },
            { prop: 'CATEGORY', label: '类型', minWidth: 100, visible: false },
            { prop: 'ACTION', label: '操作', width: 80, visible: false },
            { prop: 'ACTIVE', label: '活动', width: 60, visible: false },
            { prop: 'USERDEFINED', label: '用户定义', width: 80, visible: false },
            { prop: 'LOGLEVEL', label: '日志级别', width: 90, visible: false },
            { prop: 'INTERFACE', label: '是接口', width: 80, visible: false },
            { prop: 'LANGCODE', label: '语言代码', width: 90, visible: false },
            { prop: 'ORGID', label: '组织', minWidth: 100, visible: false },
            { prop: 'SITEID', label: '地点', minWidth: 100, visible: false },
            { prop: 'AUTOSCRIPTID', label: '唯一标识', minWidth: 120, visible: false },
            { prop: 'IBM_PACKAGEPATH', label: '包路径', minWidth: 140, visible: false },
            { prop: 'ROWSTAMP', label: '行时间戳', width: 110, visible: false }
          ]),
        queryParamsColumnListEnable: false,
        queryParamsColumnList: []
      }
    },
    getCustomWhere() {
      return this.$refs.savedQuery ? this.$refs.savedQuery.getWhere() : ''
    },
    handleQuery() {
      this.hasSearched = true
      this.mainTable.queryParams.pageNum = 1
      this.fetchList()
    },
    handlePageChange(page, limit) {
      this.mainTable.queryParams.pageNum = page
      this.mainTable.queryParams.pageSize = limit
      this.fetchList()
    },
    fetchList() {
      this.loading = true
      const trim = v => v ? stringTrim(v) : undefined
      getAutoScriptHistory({
        autoscript: trim(this.formData.autoscript),
        description: trim(this.formData.description),
        createperson: trim(this.formData.createperson),
        source: trim(this.formData.source),
        historyType: this.historyType === 'all' ? undefined : this.historyType,
        pageNum: this.mainTable.queryParams.pageNum,
        pageSize: this.mainTable.queryParams.pageSize,
        where: this.getCustomWhere() || undefined
      }).then(res => {
        if (res.code === 200 && res.data) {
          this.mainTable.list = res.data.rows || []
          this.mainTable.total = res.data.total || 0
          this.total = res.data.total || 0
        } else {
          this.mainTable.list = []
          this.mainTable.total = 0
          this.total = 0
          this.$message.error(res.message || '查询失败')
        }
      }).catch(err => {
        this.$message.error('查询失败: ' + (err.message || String(err)))
      }).finally(() => {
        this.loading = false
      })
    },
    resetForm() {
      this.formData = { autoscript: '', description: '', createperson: '', source: '' }
      this.hasSearched = false
      this.mainTable.list = []
      this.mainTable.total = 0
      this.total = 0
      this.mainTable.queryParams.pageNum = 1
      this.savedWhere = ''
      if (this.$refs.savedQuery) this.$refs.savedQuery.clear()
    },
    handleRowClick(row) {
      // 点击行不做特殊处理
    },
    formatCreateTime(val) {
      return val === null || val === undefined || val === '' ? '' : parseTime(val)
    },
    showDetail(row) {
      this.detailDialog.visible = true
      this.detailDialog.name = row.AUTOSCRIPT + ' (Version: ' + row.VERSION + ')'
      this.detailDialog.loading = true
      this.detailData = {}
      this.disposeMonaco()

      getAutoScriptHistoryDetail(row.IBM_AUTOSCRIPT_HISTORYID).then(res => {
        if (res.code === 200 && res.data) {
          this.detailData = res.data
          const lang = res.data.SCRIPTLANGUAGE || 'javascript'
          const monacoLang = LANG_MAP[lang] || 'plaintext'
          this.detailDialog.loading = false
          this.$nextTick(() => {
            this.initMonaco(res.data.SOURCE || '', monacoLang)
          })
        } else {
          this.detailDialog.loading = false
          this.$message.error(res.message || '获取历史详情失败')
        }
      }).catch(err => {
        this.detailDialog.loading = false
        this.$message.error('获取历史详情失败: ' + (err.message || String(err)))
      })
    },
    onDetailClosed() {
      this.detailData = {}
      this.disposeMonaco()
    },
    initMonaco(code, language) {
      const container = this.$refs.monacoContainer
      if (!container) {
        // 容器可能还未渲染，延迟重试
        setTimeout(() => {
          if (this.$refs.monacoContainer) {
            this.doInitMonaco(this.$refs.monacoContainer, code, language)
          }
        }, 200)
        return
      }
      this.doInitMonaco(container, code, language)
    },
    doInitMonaco(container, code, language) {
      import(/* webpackChunkName: "monaco" */ 'monaco-editor').then(monaco => {
        this.disposeMonaco()
        this.monacoEditor = monaco.editor.create(container, {
          value: code,
          language: language,
          readOnly: true,
          theme: 'vs',
          automaticLayout: true,
          minimap: { enabled: true },
          scrollBeyondLastLine: false,
          fontSize: 13,
          wordWrap: 'on'
        })
      }).catch(err => {
        console.error('Monaco Editor 加载失败:', err)
        container.innerHTML = '<textarea readonly style="width:100%;height:100%;font-family:monospace">' + this.escapeHtml(code) + '</textarea>'
      })
    },
    disposeMonaco() {
      if (this.monacoEditor) {
        this.monacoEditor.dispose()
        this.monacoEditor = null
      }
    },
    escapeHtml(str) {
      return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    },
    getFieldLabel(fieldName) {
      return FIELD_LABELS[fieldName] || fieldName
    },
    formatVal(val) {
      if (val === null || val === undefined) return ''
      const parsed = this.parseTimestampStr(val)
      if (parsed) return parsed
      return String(val)
    },
    // 支持 13 位数字时间戳（number 或字符串形式）
    parseTimestampStr(val) {
      let num
      if (typeof val === 'number') {
        num = val
      } else if (/^\d{13}$/.test(String(val).trim())) {
        num = Number(val)
      } else {
        return null
      }
      if (num > 1000000000000 && num < 10000000000000) {
        return parseTime(num)
      }
      return null
    }
  },
  beforeDestroy() {
    this.disposeMonaco()
  }
}
</script>

<style lang="scss" scoped>
.history-page {
  padding: 16px;
}
.page-header-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
  h2 {
    margin: 0 0 6px 0;
  }
}
.page-summary {
  color: #606266;
  margin: 0;
}
.header-actions {
  display: flex;
  align-items: center;
}
.result-panel {
  margin-top: 16px;
}
.section-title {
  font-weight: 600;
  font-size: 13px;
  color: #303133;
  margin: 12px 0 8px 0;
}
.detail-row {
  flex-wrap: wrap;
}
.history-type-tabs {
  margin-top: -6px;
}
</style>
