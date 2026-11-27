<template>
  <section class="query-page">
    <el-card>
      <div class="page-header-row">
        <div>
          <h2>系统变量 MAXVARS</h2>
          <p class="page-summary">查询与维护 Maximo 系统变量（SYSTEM/ORG/SITE），修改变量值后自动刷新 MaxVarService 缓存；支持按条件导出/导入变量值。</p>
        </div>
        <div class="header-actions">
          <saved-query-panel
            ref="savedQuery"
            appname="MAXVARS"
            :default-where="buildWhere()"
            @whereChange="handleWhereChange"
            @ready="handleSavedQueryReady" />
          <el-button type="primary" icon="el-icon-upload2" size="mini" @click="openImportDialog">导入</el-button>
          <el-button type="primary" icon="el-icon-download" size="mini" @click="openExportDialog">导出</el-button>
        </div>
      </div>

      <el-form :model="formData" :inline="true" size="small" label-width="70px" @submit.native.prevent>
        <el-form-item label="变量名">
          <el-input v-model="formData.varname" placeholder="模糊，=开头精确" clearable style="width: 200px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="变量值">
          <el-input v-model="formData.varvalue" placeholder="模糊，=开头精确" clearable style="width: 180px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="类型">
          <el-select v-model="formData.vartype" clearable placeholder="全部" style="width: 120px;">
            <el-option label="SYSTEM" value="SYSTEM" />
            <el-option label="ORG" value="ORG" />
            <el-option label="SITE" value="SITE" />
            <el-option label="SYSTNT" value="SYSTNT" />
          </el-select>
        </el-form-item>
        <el-form-item label="组织">
          <el-input v-model="formData.orgid" placeholder="组织" clearable style="width: 110px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="站点">
          <el-input v-model="formData.siteid" placeholder="站点" clearable style="width: 110px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item>
          <el-button type="cyan" icon="el-icon-search" size="mini" :loading="loading" @click="handleQuery">搜索</el-button>
          <el-button icon="el-icon-refresh" size="mini" @click="resetQuery">重置</el-button>
        </el-form-item>
      </el-form>

      <div class="result-panel">
        <el-table
          ref="varTable"
          v-loading="loading"
          :data="list"
          border
          stripe
          size="mini"
          highlight-current-row
          style="width: 100%;"
          @row-click="handleRowClick"
          @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="42" align="center" />
          <el-table-column prop="VARNAME" label="变量名" min-width="210" show-overflow-tooltip />
          <el-table-column prop="VARVALUE" label="变量值" min-width="250" show-overflow-tooltip />
          <el-table-column prop="VARTYPE" label="类型" width="95" align="center">
            <template slot-scope="scope">
              <el-tag size="mini" :type="vartypeTag(scope.row.VARTYPE)">{{ scope.row.VARTYPE || '-' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="ORGID" label="组织" width="105">
            <template slot-scope="scope">{{ scope.row.ORGID || '-' }}</template>
          </el-table-column>
          <el-table-column prop="SITEID" label="站点" width="105">
            <template slot-scope="scope">{{ scope.row.SITEID || '-' }}</template>
          </el-table-column>
          <el-table-column prop="MAXVARSID" label="ID" width="90" />
          <el-table-column label="操作" width="90" fixed="right" align="center">
            <template slot-scope="scope">
              <el-button type="text" size="mini" @click.stop="openEditDialog(scope.row)">编辑值</el-button>
            </template>
          </el-table-column>
        </el-table>
        <pagination
          v-show="tableParam.total > 0"
          :total="tableParam.total"
          :page.sync="tableParam.pageNum"
          :limit.sync="tableParam.pageSize"
          @pagination="getList" />
      </div>
    </el-card>

    <!-- 更新变量值 -->
    <el-dialog title="更新变量值" :visible.sync="editDialog.visible" width="620px" :close-on-click-modal="false">
      <el-descriptions v-if="editDialog.row" :column="2" border size="small" style="margin-bottom: 12px;">
        <el-descriptions-item label="变量名" :span="2">{{ editDialog.row.VARNAME }}</el-descriptions-item>
        <el-descriptions-item label="类型">{{ editDialog.row.VARTYPE || '-' }}</el-descriptions-item>
        <el-descriptions-item label="ID">{{ editDialog.row.MAXVARSID }}</el-descriptions-item>
        <el-descriptions-item label="组织">{{ editDialog.row.ORGID || '-' }}</el-descriptions-item>
        <el-descriptions-item label="站点">{{ editDialog.row.SITEID || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-form label-width="80px" size="small" @submit.native.prevent>
        <el-form-item label="变量值">
          <el-input v-model="editDialog.varvalue" type="textarea" :autosize="{ minRows: 3, maxRows: 10 }" maxlength="254" show-word-limit placeholder="变量值（字符串，最长 254）" />
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button size="mini" @click="editDialog.visible = false">取消</el-button>
        <el-button type="primary" size="mini" :loading="editDialog.saving" @click="saveVarValue">保存</el-button>
      </span>
    </el-dialog>

    <!-- 导出 -->
    <el-dialog title="导出系统变量" :visible.sync="exportDialog.visible" width="820px" top="6vh" @closed="exportDialog.text = ''">
      <div class="json-toolbar">
        <el-radio-group v-model="exportDialog.scope" size="mini">
          <el-radio-button label="all">当前查询条件全部</el-radio-button>
          <el-radio-button label="selected" :disabled="selectedRows.length === 0">仅选中（{{ selectedRows.length }} 条）</el-radio-button>
        </el-radio-group>
        <div class="json-toolbar-actions">
          <span v-if="exportDialog.count" class="export-count">共 {{ exportDialog.count }} 条</span>
          <el-button type="primary" size="mini" icon="el-icon-refresh" :loading="exportDialog.loading" @click="loadExportData">刷新</el-button>
          <el-button size="mini" icon="el-icon-document-copy" :disabled="!exportDialog.text" @click="copyText(exportDialog.text, '已复制导出 JSON')">复制</el-button>
          <el-button size="mini" icon="el-icon-download" :disabled="!exportDialog.text" @click="downloadExport">下载</el-button>
        </div>
      </div>
      <MonacoJsonEditor v-model="exportDialog.text" language="json" height="440px" :font-size="13" read-only />
    </el-dialog>

    <!-- 导入 -->
    <el-dialog title="导入系统变量" :visible.sync="importDialog.visible" width="900px" top="6vh" @opened="onImportDialogOpened">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        style="margin-bottom: 10px;"
        title="导入只更新已存在的变量（按 MAXVARSID 优先，否则 VARNAME + ORGID + SITEID 匹配），未匹配的行会标记失败；不会新增变量。"
      />
      <div class="json-toolbar">
        <el-upload action="" :auto-upload="false" :show-file-list="false" accept=".json,application/json" :on-change="handleImportFile">
          <el-button size="mini" icon="el-icon-folder-opened">选择文件</el-button>
        </el-upload>
        <el-button size="mini" icon="el-icon-delete" @click="importDialog.text = ''">清空</el-button>
        <el-checkbox v-model="importDialog.errorAssert" style="margin-left: 8px;">遇错中止</el-checkbox>
        <el-button size="mini" icon="el-icon-document-copy" :disabled="!importDialog.text" @click="copyText(importDialog.text, '已复制导入内容')">复制</el-button>
      </div>
      <div
        class="import-drop"
        @dragover.prevent="importDialog.dragging = true"
        @dragleave.prevent="importDialog.dragging = false"
        @drop.prevent="handleImportDrop">
        <div v-if="importDialog.dragging" class="import-drop-mask">松开导入 JSON 文件</div>
        <MonacoJsonEditor v-model="importDialog.text" language="json" height="320px" :font-size="13" />
      </div>
      <div v-if="importResult" class="import-result">
        <el-alert
          :type="importResult.failed > 0 ? 'warning' : 'success'"
          :closable="false"
          show-icon
          :title="importSummary" />
        <div class="import-result-actions">
          <el-button type="text" size="mini" icon="el-icon-document" @click="openImportResultDialog">查看导入明细</el-button>
        </div>
      </div>
      <span slot="footer">
        <el-button size="mini" @click="importDialog.visible = false">关闭</el-button>
        <el-button type="primary" size="mini" :loading="importDialog.importing" :disabled="!importDialog.text" @click="submitImport">开始导入</el-button>
      </span>
    </el-dialog>

    <!-- 导入结果明细 -->
    <el-dialog title="导入结果" :visible.sync="importResultDialog.visible" width="760px" append-to-body>
      <el-table :data="importResultDialog.rows" border stripe size="mini" max-height="420">
        <el-table-column prop="sks:ref" label="变量" min-width="220" show-overflow-tooltip />
        <el-table-column prop="_status" label="状态" width="100" align="center">
          <template slot-scope="scope">
            <el-tag size="mini" :type="scope.row._status === 'failed' ? 'danger' : (scope.row._status === 'skipped' ? 'info' : 'success')">
              {{ scope.row._status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="_operation" label="操作" width="90" align="center" />
        <el-table-column prop="_message" label="消息" min-width="260" show-overflow-tooltip />
      </el-table>
      <span slot="footer">
        <el-button size="mini" @click="importResultDialog.visible = false">关闭</el-button>
      </span>
    </el-dialog>
  </section>
</template>

<script>
import SavedQueryPanel from '@/views/components/SavedQueryPanel.vue'
import MonacoJsonEditor from '@/components/MonacoJsonEditor.vue'
import { queryMaxVarsList, exportMaxVars, updateMaxVars, importMaxVars } from '@/api/maxvars'

export default {
  name: 'MaxVarsIndex',
  components: {
    SavedQueryPanel,
    MonacoJsonEditor
  },
  data() {
    return {
      loading: false,
      // 保存查询初始化完成后再查主表，避免进页面先查一次无条件数据
      sqReady: false,
      formData: {
        varname: '',
        varvalue: '',
        vartype: '',
        orgid: '',
        siteid: ''
      },
      tableParam: {
        pageNum: 1,
        pageSize: 20,
        total: 0
      },
      list: [],
      selectedRows: [],
      editDialog: {
        visible: false,
        saving: false,
        row: null,
        varvalue: ''
      },
      exportDialog: {
        visible: false,
        loading: false,
        scope: 'all',
        text: '',
        count: 0
      },
      importDialog: {
        visible: false,
        dragging: false,
        importing: false,
        errorAssert: false,
        text: ''
      },
      importResult: null,
      importResultDialog: {
        visible: false,
        rows: []
      }
    }
  },
  computed: {
    importSummary() {
      const r = this.importResult
      if (!r) return ''
      const parts = []
      parts.push('共 ' + (r.total || 0) + ' 条')
      parts.push('更新 ' + (r.updated || 0))
      if (r.deleted) parts.push('删除 ' + r.deleted)
      if (r.skipped) parts.push('跳过 ' + r.skipped)
      parts.push('失败 ' + (r.failed || 0))
      return parts.join(' / ')
    }
  },
  created() {
    // 首次查询由 SavedQueryPanel 的 ready 事件触发（handleSavedQueryReady）
  },
  methods: {
    handleWhereChange() {
      if (!this.sqReady) {
        return
      }
      this.tableParam.pageNum = 1
      this.getList()
    },
    handleSavedQueryReady() {
      this.sqReady = true
      this.tableParam.pageNum = 1
      this.getList()
    },
    getCustomWhere() {
      return this.$refs.savedQuery ? this.$refs.savedQuery.getWhere() : ''
    },
    // 表单条件与保存查询/自定义 where 用 AND 组合
    mergedWhere() {
      const customWhere = this.getCustomWhere()
      const formWhere = this.buildWhere()
      if (customWhere && formWhere) {
        return '(' + formWhere + ') AND (' + customWhere + ')'
      }
      return customWhere || formWhere || ''
    },
    // 生成保存查询面板使用的默认 where
    buildWhere() {
      const conds = []
      if (this.formData.varname) conds.push(this.likeCond('VARNAME', this.formData.varname))
      if (this.formData.varvalue) conds.push(this.likeCond('VARVALUE', this.formData.varvalue))
      if (this.formData.vartype) conds.push("VARTYPE = '" + this.escapeSql(this.formData.vartype.toUpperCase()) + "'")
      if (this.formData.orgid) conds.push("ORGID = '" + this.escapeSql(this.formData.orgid.toUpperCase()) + "'")
      if (this.formData.siteid) conds.push("SITEID = '" + this.escapeSql(this.formData.siteid.toUpperCase()) + "'")
      return conds.join(' AND ')
    },
    // =开头精确匹配，其余模糊匹配
    likeCond(field, input) {
      const val = String(input).trim()
      if (val.charAt(0) === '=') {
        return 'UPPER(' + field + ") = '" + this.escapeSql(val.substring(1).toUpperCase()) + "'"
      }
      const like = val.indexOf('%') >= 0 ? val : '%' + val + '%'
      return 'UPPER(' + field + ") LIKE '" + this.escapeSql(like.toUpperCase()) + "'"
    },
    escapeSql(text) {
      return String(text === null || text === undefined ? '' : text).replace(/'/g, "''")
    },
    handleQuery() {
      this.tableParam.pageNum = 1
      this.getList()
    },
    resetQuery() {
      this.formData = { varname: '', varvalue: '', vartype: '', orgid: '', siteid: '' }
      this.tableParam.pageNum = 1
      this.getList()
    },
    getList() {
      this.loading = true
      queryMaxVarsList({
        where: this.mergedWhere(),
        pageNum: this.tableParam.pageNum,
        pageSize: this.tableParam.pageSize
      }).then(res => {
        const data = (res && res.data && res.data.data) || {}
        this.list = data.maxvarsList || []
        this.tableParam.total = data.total || 0
      }).catch(err => {
        this.$message.error((err && err.message) || '查询失败')
      }).finally(() => {
        this.loading = false
      })
    },
    vartypeTag(vartype) {
      if (vartype === 'ORG') return 'warning'
      if (vartype === 'SITE') return 'success'
      if (vartype === 'SYSTEM') return ''
      return 'info'
    },
    handleSelectionChange(rows) {
      this.selectedRows = rows || []
    },
    handleRowClick(row) {
      this.openEditDialog(row)
    },
    openEditDialog(row) {
      this.editDialog.row = row
      this.editDialog.varvalue = row.VARVALUE === null || row.VARVALUE === undefined ? '' : String(row.VARVALUE)
      this.editDialog.visible = true
    },
    saveVarValue() {
      if (!this.editDialog.row) return
      this.editDialog.saving = true
      updateMaxVars({
        maxvarsid: this.editDialog.row.MAXVARSID,
        varvalue: this.editDialog.varvalue
      }).then(res => {
        if (res && res.data && res.data.status === 'success') {
          this.$message.success('变量值已更新: ' + this.editDialog.row.VARNAME)
          this.editDialog.visible = false
          this.getList()
        } else {
          this.$message.error((res && res.data && res.data.message) || '更新失败')
        }
      }).catch(err => {
        this.$message.error((err && err.message) || '更新失败')
      }).finally(() => {
        this.editDialog.saving = false
      })
    },
    openExportDialog() {
      this.exportDialog.scope = this.selectedRows.length > 0 ? 'selected' : 'all'
      this.exportDialog.visible = true
      this.loadExportData()
    },
    loadExportData() {
      const selected = this.exportDialog.scope === 'selected'
      if (selected && this.selectedRows.length === 0) {
        this.$message.warning('请先在列表中选择要导出的变量')
        return
      }
      this.exportDialog.loading = true
      const payload = selected
        ? { maxvarsIds: this.selectedRows.map(row => row.MAXVARSID) }
        : { where: this.mergedWhere() }
      exportMaxVars(payload).then(res => {
        const data = (res && res.data && res.data.data) || {}
        const rows = data.maxvarsList || []
        this.exportDialog.count = rows.length
        this.exportDialog.text = JSON.stringify({ maxvarsList: rows }, null, 2)
      }).catch(err => {
        this.$message.error((err && err.message) || '导出失败')
      }).finally(() => {
        this.exportDialog.loading = false
      })
    },
    downloadExport() {
      if (!this.exportDialog.text) return
      const blob = new Blob([this.exportDialog.text], { type: 'application/json;charset=utf-8' })
      const url = URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = 'MAXVARS_' + this.timestamp() + '.json'
      document.body.appendChild(a)
      a.click()
      document.body.removeChild(a)
      URL.revokeObjectURL(url)
    },
    timestamp() {
      const d = new Date()
      const pad = n => (n < 10 ? '0' + n : '' + n)
      return '' + d.getFullYear() + pad(d.getMonth() + 1) + pad(d.getDate()) + '_' + pad(d.getHours()) + pad(d.getMinutes()) + pad(d.getSeconds())
    },
    openImportDialog() {
      this.importDialog.visible = true
    },
    onImportDialogOpened() {
      // Monaco 在隐藏容器内初始化，打开后触发一次布局
      this.$nextTick(() => {
        window.dispatchEvent(new Event('resize'))
      })
    },
    handleImportFile(file) {
      if (!file || !file.raw) return
      const reader = new FileReader()
      reader.onload = e => {
        this.importDialog.text = String(e.target.result || '')
      }
      reader.readAsText(file.raw, 'utf-8')
    },
    handleImportDrop(event) {
      this.importDialog.dragging = false
      const files = event.dataTransfer && event.dataTransfer.files
      if (files && files.length > 0) {
        this.handleImportFile(files[0])
      }
    },
    parseImportList() {
      let parsed = null
      try {
        parsed = JSON.parse(this.importDialog.text)
      } catch (e) {
        throw new Error('导入内容不是合法 JSON: ' + e.message)
      }
      if (Array.isArray(parsed)) return parsed
      if (parsed && Array.isArray(parsed.maxvarsList)) return parsed.maxvarsList
      if (parsed && Array.isArray(parsed.maxvars)) return parsed.maxvars
      if (parsed && Array.isArray(parsed.variables)) return parsed.variables
      throw new Error('JSON 中未找到 maxvarsList 数组')
    },
    submitImport() {
      let list = null
      try {
        list = this.parseImportList()
      } catch (e) {
        this.$message.error(e.message)
        return
      }
      if (list.length === 0) {
        this.$message.warning('导入列表为空')
        return
      }
      this.importDialog.importing = true
      importMaxVars({ maxvarsList: list }, { errorAssert: this.importDialog.errorAssert }).then(res => {
        if (res && res.data && res.data.status === 'success') {
          this.importResult = res.data.data || null
          this.$message.success('导入完成: ' + this.importSummary)
          this.getList()
        } else {
          this.$message.error((res && res.data && res.data.message) || '导入失败')
        }
      }).catch(err => {
        this.$message.error((err && err.message) || '导入失败')
      }).finally(() => {
        this.importDialog.importing = false
      })
    },
    openImportResultDialog() {
      this.importResultDialog.rows = (this.importResult && this.importResult.results) || []
      this.importResultDialog.visible = true
    },
    copyText(text, okMsg) {
      if (!text) return
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text).then(() => {
          this.$message.success(okMsg || '已复制')
        }).catch(() => {
          this.copyTextByTextarea(text, okMsg)
        })
      } else {
        this.copyTextByTextarea(text, okMsg)
      }
    },
    copyTextByTextarea(text, okMsg) {
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.opacity = '0'
      document.body.appendChild(textarea)
      textarea.select()
      try {
        document.execCommand('copy')
        this.$message.success(okMsg || '已复制')
      } catch (e) {
        this.$message.error('复制失败，请手动选择复制')
      }
      document.body.removeChild(textarea)
    }
  }
}
</script>

<style lang="scss" scoped>
.page-header-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;

  h2 {
    margin: 0 0 4px 0;
    font-size: 18px;
    font-weight: 600;
  }

  .page-summary {
    margin: 0;
    color: #606266;
  }

  .header-actions {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 8px;
    flex-wrap: wrap;
    flex-shrink: 0;
    margin-left: 16px;
  }
}

.result-panel {
  margin-top: 8px;
}

.json-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.json-toolbar-actions {
  margin-left: auto;
  display: flex;
  align-items: center;
  gap: 8px;
}

.export-count {
  color: #909399;
  font-size: 12px;
}

.import-drop {
  position: relative;
}

.import-drop-mask {
  position: absolute;
  inset: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #409eff;
  font-size: 14px;
  background: rgba(64, 158, 255, 0.12);
  border: 1px dashed #409eff;
  pointer-events: none;
}

.import-result {
  margin-top: 10px;

  .import-result-actions {
    margin-top: 4px;
    text-align: right;
  }
}
</style>
