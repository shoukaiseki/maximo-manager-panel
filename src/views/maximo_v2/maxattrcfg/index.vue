<template>
  <section class="query-page">
    <el-card>
      <div class="page-header-row">
        <div>
          <h2>MAXATTRIBUTECFG 字段查询(cfg)</h2>
          <p class="page-summary">查询字段配置表 MAXATTRIBUTECFG，支持对象名、属性名、标题/备注搜索。以 "=" 开头精确匹配，支持 % 通配符；点击行可查看 MAXATTRIBUTE 字段完整详情。</p>
        </div>
      </div>

      <el-form :model="formData" ref="queryForm" :inline="true" label-width="90px" @submit.native.prevent>
        <el-form-item label="对象名">
          <el-input v-model="formData.objectname" placeholder="如 =ASSET 或 %ITEM%" clearable style="width: 220px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="属性名">
          <el-input v-model="formData.attributename" placeholder="如 =ASSETNUM 或 %NUM%" clearable style="width: 220px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="标题/备注">
          <el-input v-model="formData.value" placeholder="标题或备注关键词" clearable style="width: 220px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="标题">
          <el-input v-model="formData.title" placeholder="仅匹配 TITLE" clearable style="width: 180px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="formData.remarks" placeholder="仅匹配 REMARKS" clearable style="width: 180px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="语言">
          <el-select v-model="queryLang" style="width: 150px;" @change="handleQuery">
            <el-option v-for="lang in langOptions" :key="lang.code" :label="languageLabel(lang)" :value="lang.code" />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="cyan" icon="el-icon-search" size="mini" :loading="loading" @click="handleQuery">搜索</el-button>
          <el-button icon="el-icon-refresh" size="mini" @click="resetForm">重置</el-button>
          <el-button type="warning" icon="el-icon-s-data" size="mini" :disabled="tableSelection.length === 0" @click="showFieldPreview">字段统计预览</el-button>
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
          @refresh="fetchList"
          @selectionChangeAfter="handleTableSelectionChange">
          <template slot="tableColumnList-before">
            <el-table-column type="selection" width="45" align="center" :reserve-selection="true" />
          </template>
          <template slot="tableColumnList-after">
            <el-table-column
              v-for="col in valueLangColumns"
              :key="col.prop"
              :label="col.label"
              min-width="200"
              show-overflow-tooltip>
              <template slot-scope="scope">
                <span v-if="langValue(scope.row, col.mlField, col.code)" :class="{ 'ml-current': col.code === queryLang }">{{ langValue(scope.row, col.mlField, col.code) }}</span>
                <span v-else class="ml-empty">-</span>
              </template>
            </el-table-column>
          </template>
        </SksTable>
        <el-empty v-if="!loading && total === 0 && hasSearched" description="暂无查询结果" />
        <el-empty v-if="!loading && total === 0 && !hasSearched" description="请输入关键词后点击搜索" />
      </div>
    </el-card>

    <!-- 字段详情弹窗 -->
    <max-attribute-info-dialog :visible.sync="dialogVisible" :row="currentRow" />

    <!-- 字段统计预览弹窗 -->
    <el-dialog title="字段统计预览" :visible.sync="fieldPreviewDialogVisible" width="1200px" :close-on-click-modal="true" @opened="onFieldPreviewOpened">
      <div style="margin-bottom:8px;">
        <el-checkbox v-model="fieldPreviewShowTitle">显示标题</el-checkbox>
        <span style="color:#909399;font-size:12px;margin-left:8px;">勾选后 JS/Java 多行格式附加 // 标题注释</span>
        <el-button type="primary" size="mini" icon="el-icon-refresh" style="margin-left:12px;" @click="refreshFieldPreview">刷 新</el-button>
      </div>
      <el-tabs v-model="fieldPreviewActiveTab" type="border-card" @tab-click="onFieldPreviewTabClick">
        <el-tab-pane label="字段名数组(Java) 单行" name="javaSingle">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('javaSingle')">复制 Java 数组(单行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="javaSingleMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="字段名数组(Java) 多行" name="javaMulti">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('javaMulti')">复制 Java 数组(多行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="javaMultiMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="字段名数组(JS) 单行" name="jsSingle">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('jsSingle')">复制 JS 数组(单行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="jsSingleMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="字段名数组(JS) 多行" name="jsMulti">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('jsMulti')">复制 JS 数组(多行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="jsMultiMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="SQL字段名(精简) 单行" name="sqlSimpleSingle">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('sqlSimpleSingle')">复制 SQL 字段名(单行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="sqlSimpleSingleMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="SQL字段名(精简) 多行" name="sqlSimpleMulti">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('sqlSimpleMulti')">复制 SQL 字段名(多行)</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="sqlSimpleMultiMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="复制为SQL字段名(高级)" name="sqlAdvanced">
          <div class="json-toolbar" style="margin-bottom: 8px;">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('sqlAdvanced')">复制 SQL 字段名(高级)</el-button>
          </div>
          <el-table :data="sqlAliasList" border size="small" style="margin-bottom: 8px;">
            <el-table-column label="对象名" prop="objectName" width="200" />
            <el-table-column label="别名" width="150">
              <template slot-scope="{row}">
                <el-input v-model="row.alias" size="mini" @input="updateSqlAdvancedText" />
              </template>
            </el-table-column>
            <el-table-column label="字段列表" prop="fields">
              <template slot-scope="{row}">
                {{ row.fields.join(', ') }}
              </template>
            </el-table-column>
          </el-table>
          <div class="monaco-wrapper">
            <div ref="sqlAdvancedMonacoRef" class="monaco-container" style="height:250px;"></div>
          </div>
        </el-tab-pane>
        <el-tab-pane label="字段名标题" name="nameTitle">
          <div class="json-toolbar">
            <span style="float:left;color:#606266;line-height:32px;">共选中 {{ tableSelection.length }} 个字段</span>
            <el-button type="primary" size="mini" icon="el-icon-document-copy" @click="copyFieldPreview('nameTitle')">复制 字段名标题</el-button>
          </div>
          <div class="monaco-wrapper">
            <div ref="nameTitleMonacoRef" class="monaco-container"></div>
          </div>
        </el-tab-pane>
      </el-tabs>
      <span slot="footer" class="dialog-footer">
        <el-button @click="fieldPreviewDialogVisible = false">关 闭</el-button>
      </span>
    </el-dialog>
  </section>
</template>

<script>
import {sksPageMixin} from "sks-plugin-el-erp/lib/sks-page";
import { queryMaxAttributeCfg } from '@/api/mlmaint'
import { getLanguageConfig, getLanguageOptions, loadLanguageConfig } from '@/utils/mmp/mmp-config'
import MaxAttributeInfoDialog from '@/views/maximo_v2/maxattr/MaxAttributeInfoDialog.vue'

export default {
  name: 'MaxAttrCfgList',
  mixins: [
    sksPageMixin,
  ],
  components: {
    MaxAttributeInfoDialog
  },
  data() {
    return {
      loading: false,
      hasSearched: false,
      total: 0,
      dialogVisible: false,
      currentRow: null,
      formData: {
        objectname: '',
        attributename: '',
        value: '',
        title: '',
        remarks: ''
      },
      // 多语言显示(与 mlmaint/maxattributecfg 一致: _allLangcode + sks:langdata)
      queryLang: '',
      langOptions: [],
      // 字段统计预览
      tableSelection: [],
      fieldPreviewDialogVisible: false,
      fieldPreviewActiveTab: 'javaSingle',
      sqlAliasList: [],
      fieldPreviewMonacoLoaded: false,
      javaSingleEditor: null,
      javaMultiEditor: null,
      sqlSimpleSingleEditor: null,
      sqlSimpleMultiEditor: null,
      jsSingleEditor: null,
      jsMultiEditor: null,
      nameTitleEditor: null,
      sqlAdvancedEditor: null,
      fieldPreviewShowTitle: false
    }
  },
  watch: {
    fieldPreviewDialogVisible(val) {
      if (!val) {
        this.disposeFieldPreviewEditors()
      }
    }
  },
  computed: {
    // 动态语言列: TITLE / REMARKS × 后端 sks:langdata 中出现的语言
    valueLangColumns() {
      const current = String(this.queryLang || '').toUpperCase()
      const defs = [{ field: 'TITLE', label: '标题' }, { field: 'REMARKS', label: '备注' }]
      const columns = []
      defs.forEach(def => {
        const codes = []
        const add = code => {
          const key = String(code || '').toUpperCase()
          if (key && codes.indexOf(key) === -1) {
            codes.push(key)
          }
        }
        ;(this.mainTable.list || []).forEach(row => {
          Object.keys(this.langData(row, def.field)).forEach(add)
        })
        if (current && codes.indexOf(current) >= 0) {
          codes.splice(codes.indexOf(current), 1)
          codes.unshift(current)
        }
        codes.forEach(code => {
          columns.push({
            code,
            mlField: def.field,
            prop: 'sks:langdata.' + def.field + '.' + code,
            label: def.label + '(' + code + ')'
          })
        })
      })
      return columns
    }
  },
  methods: {
    initLanguages() {
      const apply = () => {
        const options = getLanguageOptions()
        if (options.length === 0) {
          return
        }
        this.langOptions = options
        const codes = options.map(opt => opt.code)
        if (codes.indexOf(String(this.queryLang || '').toUpperCase()) === -1) {
          const configured = getLanguageConfig() || {}
          this.queryLang = configured.mmpDefaultLang || configured.baseLanguage || codes[0]
        }
      }
      apply()
      loadLanguageConfig().then(apply).catch(() => {})
    },
    languageLabel(lang) {
      if (!lang) return ''
      if (lang.name && lang.name !== lang.code) {
        return lang.name + '（' + lang.code + '）'
      }
      return lang.code
    },
    langData(row, field) {
      const all = (row && row['sks:langdata']) || {}
      return all[field] || {}
    },
    langValue(row, field, code) {
      return this.langData(row, field)[code] || ''
    },
    initMainTableParam() {
      return {
        ownerName: `maxattributecfg`,
        uniqueId: 'maxattrcfg-list',
        sksAppName: 'page51',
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
            { prop: 'OBJECTNAME', label: '对象名', minWidth: 150 },
            { prop: 'ATTRIBUTENAME', label: '属性名', minWidth: 200 },
            { prop: 'TITLE', label: '标题', minWidth: 150 },
            { prop: 'MAXTYPE', label: '类型', width: 90 },
            { prop: 'LENGTH', label: '长度', width: 70 },
            { prop: 'SCALE', label: '小数', width: 70 },
            { prop: 'DOMAINID', label: '域', minWidth: 120 },
            { prop: 'REQUIRED', label: '必需', width: 60 },
            { prop: 'PERSISTENT', label: '持久', width: 60 },
            { prop: 'DEFAULTVALUE', label: '默认值', minWidth: 120 },
            { prop: 'ALIAS', label: '别名', minWidth: 100, visible: false },
            { prop: 'ATTRIBUTENO', label: '属性号', width: 80, visible: false },
            { prop: 'CLASSNAME', label: 'Java 类', minWidth: 200, visible: false },
            { prop: 'COLUMNNAME', label: '列名', minWidth: 130, visible: false },
            { prop: 'EAUDITENABLED', label: '审计启用', width: 80, visible: false },
            { prop: 'ENTITYNAME', label: '实体', minWidth: 130, visible: false },
            { prop: 'ESIGENABLED', label: '电子签名启用', width: 100, visible: false },
            { prop: 'ISLDOWNER', label: '长文本所有者', width: 100, visible: false },
            { prop: 'ISPOSITIVE', label: '正向', width: 60, visible: false },
            { prop: 'MUSTBE', label: '必须', width: 60, visible: false },
            { prop: 'PRIMARYKEYCOLSEQ', label: '主键列序列', width: 100, visible: false },
            { prop: 'AUTOKEYNAME', label: '自动键名', minWidth: 120, visible: false },
            { prop: 'CANAUTONUM', label: '自动编号', width: 80, visible: false },
            { prop: 'SAMEASATTRIBUTE', label: '等同属性', minWidth: 120, visible: false },
            { prop: 'SAMEASOBJECT', label: '等同对象', minWidth: 120, visible: false },
            { prop: 'USERDEFINED', label: '用户定义', width: 80, visible: false },
            { prop: 'CHANGED', label: '已变更', width: 80, visible: false },
            { prop: 'SEARCHTYPE', label: '搜索类型', width: 80, visible: false },
            { prop: 'MLSUPPORTED', label: '多语言支持', width: 90, visible: false },
            { prop: 'MLINUSE', label: '多语言使用中', width: 100, visible: false },
            { prop: 'HANDLECOLUMNNAME', label: '处理列名', minWidth: 130, visible: false },
            { prop: 'MAXATTRIBUTEID', label: '属性 ID', width: 100, visible: false },
            { prop: 'RESTRICTED', label: '限制', width: 60, visible: false },
            { prop: 'LOCALIZABLE', label: '可本地化', width: 80, visible: false },
            { prop: 'TEXTDIRECTION', label: '文本方向', width: 100, visible: false },
            { prop: 'COMPLEXEXPRESSION', label: '复杂表达式', minWidth: 130, visible: false },
            { prop: 'EXTENDED', label: '扩展', width: 70, visible: false },
            { prop: 'ROWSTAMP', label: '行戳', width: 100, visible: false },
            { prop: 'REMARKS', label: '备注', minWidth: 250, className: 'wrap-cell' }
          ]),
        queryParamsColumnListEnable: false,
        queryParamsColumnList: [],
      }
    },
    handleQuery() {
      this.hasSearched = true
      this.mainTable.queryParams.pageNum = 1
      this.fetchList()
    },
    fetchList() {
      this.loading = true
      const params = {
        objectname: this.formData.objectname,
        attributename: this.formData.attributename,
        value: this.formData.value,
        title: this.formData.title,
        remarks: this.formData.remarks,
        _langcode: this.queryLang,
        _allLangcode: 'true',
        pageNum: this.mainTable.queryParams.pageNum,
        pageSize: this.mainTable.queryParams.pageSize
      }
      queryMaxAttributeCfg(params)
        .then(res => {
          const body = (res && res.data) || {}
          const data = body.data || {}
          if (body.status !== 'error') {
            this.mainTable.list = data.maxattributecfgList || []
            this.mainTable.total = Number(data.total || 0)
            this.total = Number(data.total || 0)
          } else {
            this.mainTable.list = []
            this.mainTable.total = 0
            this.total = 0
            this.$message.error(body.message || '查询失败')
          }
        })
        .catch(err => {
          this.$message.error('请求失败: ' + (err.message || String(err)))
        })
        .finally(() => {
          this.loading = false
        })
    },
    handlePageChange(page, limit) {
      this.mainTable.queryParams.pageNum = page
      this.mainTable.queryParams.pageSize = limit
      this.fetchList()
    },
    resetForm() {
      this.formData = {
        objectname: '',
        attributename: '',
        value: '',
        title: '',
        remarks: ''
      }
      this.hasSearched = false
      this.mainTable.list = []
      this.mainTable.total = 0
      this.total = 0
      this.mainTable.currentPage = 1
    },
    handleRowClick(row) {
      this.currentRow = row
      this.dialogVisible = true
    },
    // === 字段统计预览 ===
    copyToClipboard(text, label) {
      if (navigator.clipboard && window.isSecureContext) {
        navigator.clipboard.writeText(text)
          .then(() => {
            this.$message.success(label + ' 已复制到剪贴板')
          })
          .catch(() => {
            this.fallbackCopy(text, label)
          })
      } else {
        this.fallbackCopy(text, label)
      }
    },
    fallbackCopy(text, label) {
      const textarea = document.createElement('textarea')
      textarea.value = text
      textarea.style.position = 'fixed'
      textarea.style.top = '-1000px'
      textarea.style.left = '-1000px'
      document.body.appendChild(textarea)
      textarea.select()
      try {
        document.execCommand('copy')
        this.$message.success(label + ' 已复制到剪贴板')
      } catch (e) {
        this.$message.error('复制失败: ' + e.message)
      }
      document.body.removeChild(textarea)
    },
    // === 字段统计预览 ===
    handleTableSelectionChange(selection) {
      this.tableSelection = selection
    },
    showFieldPreview() {
      if (this.tableSelection.length === 0) {
        this.$message.warning('请先勾选需要预览的字段')
        return
      }
      this.fieldPreviewActiveTab = 'javaSingle'
      this.fieldPreviewShowTitle = false
      this.fieldPreviewDialogVisible = true
    },
    onFieldPreviewOpened() {
      this.prepareFieldPreviewData()
      this.$nextTick(() => {
        setTimeout(() => {
          this.initFieldPreviewEditors()
        }, 100)
      })
    },
    onFieldPreviewTabClick() {
      this.$nextTick(() => {
        setTimeout(() => {
          this.layoutFieldPreviewEditors()
        }, 100)
      })
    },
    prepareFieldPreviewData() {
      const objMap = {}
      this.tableSelection.forEach(row => {
        const objName = row.OBJECTNAME
        if (!objMap[objName]) {
          objMap[objName] = { objectName: objName, alias: objName, fields: [] }
        }
        objMap[objName].fields.push(row.COLUMNNAME || row.ATTRIBUTENAME)
      })
      this.sqlAliasList = Object.values(objMap)
    },
    getJavaArraySingleText() {
      const names = this.tableSelection.map(row => row.ATTRIBUTENAME).filter(Boolean)
      return 'String[] fields = new String[]{"' + names.join('", "') + '"};'
    },
    getJavaArrayMultiText() {
      const withTitle = this.fieldPreviewShowTitle
      const rows = this.tableSelection.filter(row => row.ATTRIBUTENAME)
      const items = rows.map((row, idx) => {
        const comma = idx < rows.length - 1 ? ',' : ''
        const title = withTitle ? '// ' + (row.L_TITLE || row.TITLE || '') : ''
        return '    "' + row.ATTRIBUTENAME + '"' + comma + title
      })
      return 'String[] fields = new String[]{\n' + items.join('\n') + '\n};'
    },
    getJsArraySingleText() {
      const names = this.tableSelection.map(row => row.ATTRIBUTENAME).filter(Boolean)
      return 'var activelist = []\nactivelist = ["' + names.join('", "') + '"]'
    },
    getJsArrayMultiText() {
      const withTitle = this.fieldPreviewShowTitle
      const rows = this.tableSelection.filter(row => row.ATTRIBUTENAME)
      const items = rows.map((row, idx) => {
        const comma = idx < rows.length - 1 ? ',' : ''
        const title = withTitle ? '// ' + (row.L_TITLE || row.TITLE || '') : ''
        return '    "' + row.ATTRIBUTENAME + '"' + comma + title
      })
      return 'var activelist = []\nactivelist = [\n' + items.join('\n') + '\n]'
    },
    // 统一刷新：重新生成所有标签页内容（勾选"显示标题"等选项后点击生效）
    refreshFieldPreview() {
      this.prepareFieldPreviewData()
      if (this.javaSingleEditor) this.javaSingleEditor.setValue(this.getJavaArraySingleText())
      if (this.javaMultiEditor) this.javaMultiEditor.setValue(this.getJavaArrayMultiText())
      if (this.jsSingleEditor) this.jsSingleEditor.setValue(this.getJsArraySingleText())
      if (this.jsMultiEditor) this.jsMultiEditor.setValue(this.getJsArrayMultiText())
      if (this.sqlSimpleSingleEditor) this.sqlSimpleSingleEditor.setValue(this.getSqlSimpleSingleText())
      if (this.sqlSimpleMultiEditor) this.sqlSimpleMultiEditor.setValue(this.getSqlSimpleMultiText())
      if (this.nameTitleEditor) this.nameTitleEditor.setValue(this.getNameTitleText())
      if (this.sqlAdvancedEditor) this.sqlAdvancedEditor.setValue(this.getSqlAdvancedText())
    },
    getSqlSimpleSingleText() {
      const cols = this.tableSelection.map(row => row.COLUMNNAME || row.ATTRIBUTENAME).filter(Boolean)
      return cols.join(', ')
    },
    getSqlSimpleMultiText() {
      const cols = this.tableSelection.map(row => row.COLUMNNAME || row.ATTRIBUTENAME).filter(Boolean)
      return cols.join(',\n')
    },
    getNameTitleText() {
      return this.tableSelection
        .map(row => {
          const name = row.COLUMNNAME || row.ATTRIBUTENAME
          if (!name) return ''
          return name + '\t' + (row.L_TITLE || row.TITLE || '')
        })
        .filter(Boolean)
        .join('\n')
    },
    updateSqlAdvancedText() {
      if (!this.sqlAdvancedEditor) return
      this.sqlAdvancedEditor.setValue(this.getSqlAdvancedText())
    },
    getSqlAdvancedText() {
      const parts = []
      this.sqlAliasList.forEach(item => {
        const alias = item.alias || item.objectName
        item.fields.forEach(col => {
          parts.push(alias + '.' + col)
        })
      })
      return parts.join(',\n')
    },
    initFieldPreviewEditors() {
      if (!this.fieldPreviewMonacoLoaded) {
        import(/* webpackChunkName: "monaco" */ 'monaco-editor').then(monaco => {
          this.fieldPreviewMonacoLoaded = true
          this._fieldPreviewMonaco = monaco
          this.createFieldPreviewEditors(monaco)
        }).catch(err => {
          console.error('Monaco Editor 加载失败:', err)
        })
      } else {
        this.createFieldPreviewEditors(this._fieldPreviewMonaco)
      }
    },
    createFieldPreviewEditors(monaco) {
      const options = {
        language: 'text',
        readOnly: true,
        theme: 'vs',
        automaticLayout: false,
        minimap: { enabled: false },
        scrollBeyondLastLine: false,
        fontSize: 13,
        wordWrap: 'on',
        folding: true,
        lineNumbers: 'on',
        renderLineHighlight: 'none',
        scrollbar: {
          verticalScrollbarSize: 10,
          horizontalScrollbarSize: 10
        }
      }
      // Java 单行
      if (this.$refs.javaSingleMonacoRef && !this.javaSingleEditor) {
        this.javaSingleEditor = monaco.editor.create(this.$refs.javaSingleMonacoRef, {
          value: this.getJavaArraySingleText(),
          ...options
        })
      } else if (this.javaSingleEditor) {
        this.javaSingleEditor.setValue(this.getJavaArraySingleText())
      }
      // Java 多行
      if (this.$refs.javaMultiMonacoRef && !this.javaMultiEditor) {
        this.javaMultiEditor = monaco.editor.create(this.$refs.javaMultiMonacoRef, {
          value: this.getJavaArrayMultiText(),
          ...options
        })
      } else if (this.javaMultiEditor) {
        this.javaMultiEditor.setValue(this.getJavaArrayMultiText())
      }
      // JS 单行
      if (this.$refs.jsSingleMonacoRef && !this.jsSingleEditor) {
        this.jsSingleEditor = monaco.editor.create(this.$refs.jsSingleMonacoRef, {
          value: this.getJsArraySingleText(),
          ...options
        })
      } else if (this.jsSingleEditor) {
        this.jsSingleEditor.setValue(this.getJsArraySingleText())
      }
      // JS 多行
      if (this.$refs.jsMultiMonacoRef && !this.jsMultiEditor) {
        this.jsMultiEditor = monaco.editor.create(this.$refs.jsMultiMonacoRef, {
          value: this.getJsArrayMultiText(),
          ...options
        })
      } else if (this.jsMultiEditor) {
        this.jsMultiEditor.setValue(this.getJsArrayMultiText())
      }
      // SQL 单行
      if (this.$refs.sqlSimpleSingleMonacoRef && !this.sqlSimpleSingleEditor) {
        this.sqlSimpleSingleEditor = monaco.editor.create(this.$refs.sqlSimpleSingleMonacoRef, {
          value: this.getSqlSimpleSingleText(),
          ...options
        })
      } else if (this.sqlSimpleSingleEditor) {
        this.sqlSimpleSingleEditor.setValue(this.getSqlSimpleSingleText())
      }
      // SQL 多行
      if (this.$refs.sqlSimpleMultiMonacoRef && !this.sqlSimpleMultiEditor) {
        this.sqlSimpleMultiEditor = monaco.editor.create(this.$refs.sqlSimpleMultiMonacoRef, {
          value: this.getSqlSimpleMultiText(),
          ...options
        })
      } else if (this.sqlSimpleMultiEditor) {
        this.sqlSimpleMultiEditor.setValue(this.getSqlSimpleMultiText())
      }
      // 字段名标题
      if (this.$refs.nameTitleMonacoRef && !this.nameTitleEditor) {
        this.nameTitleEditor = monaco.editor.create(this.$refs.nameTitleMonacoRef, {
          value: this.getNameTitleText(),
          ...options
        })
      } else if (this.nameTitleEditor) {
        this.nameTitleEditor.setValue(this.getNameTitleText())
      }
      // SQL 高级
      if (this.$refs.sqlAdvancedMonacoRef && !this.sqlAdvancedEditor) {
        this.sqlAdvancedEditor = monaco.editor.create(this.$refs.sqlAdvancedMonacoRef, {
          value: this.getSqlAdvancedText(),
          ...options
        })
      } else if (this.sqlAdvancedEditor) {
        this.sqlAdvancedEditor.setValue(this.getSqlAdvancedText())
      }
      setTimeout(() => {
        this.layoutFieldPreviewEditors()
      }, 100)
    },
    layoutFieldPreviewEditors() {
      if (this.javaSingleEditor) this.javaSingleEditor.layout()
      if (this.javaMultiEditor) this.javaMultiEditor.layout()
      if (this.sqlSimpleSingleEditor) this.sqlSimpleSingleEditor.layout()
      if (this.sqlSimpleMultiEditor) this.sqlSimpleMultiEditor.layout()
      if (this.jsSingleEditor) this.jsSingleEditor.layout()
      if (this.jsMultiEditor) this.jsMultiEditor.layout()
      if (this.nameTitleEditor) this.nameTitleEditor.layout()
      if (this.sqlAdvancedEditor) this.sqlAdvancedEditor.layout()
    },
    disposeFieldPreviewEditors() {
      if (this.javaSingleEditor) {
        this.javaSingleEditor.dispose()
        this.javaSingleEditor = null
      }
      if (this.javaMultiEditor) {
        this.javaMultiEditor.dispose()
        this.javaMultiEditor = null
      }
      if (this.sqlSimpleSingleEditor) {
        this.sqlSimpleSingleEditor.dispose()
        this.sqlSimpleSingleEditor = null
      }
      if (this.sqlSimpleMultiEditor) {
        this.sqlSimpleMultiEditor.dispose()
        this.sqlSimpleMultiEditor = null
      }
      if (this.jsSingleEditor) {
        this.jsSingleEditor.dispose()
        this.jsSingleEditor = null
      }
      if (this.jsMultiEditor) {
        this.jsMultiEditor.dispose()
        this.jsMultiEditor = null
      }
      if (this.nameTitleEditor) {
        this.nameTitleEditor.dispose()
        this.nameTitleEditor = null
      }
      if (this.sqlAdvancedEditor) {
        this.sqlAdvancedEditor.dispose()
        this.sqlAdvancedEditor = null
      }
      this.fieldPreviewMonacoLoaded = false
      this._fieldPreviewMonaco = null
    },
    copyFieldPreview(type) {
      let text = ''
      let label = ''
      if (type === 'javaSingle') {
        text = this.javaSingleEditor ? this.javaSingleEditor.getValue() : this.getJavaArraySingleText()
        label = 'Java数组(单行)'
      } else if (type === 'javaMulti') {
        text = this.javaMultiEditor ? this.javaMultiEditor.getValue() : this.getJavaArrayMultiText()
        label = 'Java数组(多行)'
      } else if (type === 'jsSingle') {
        text = this.jsSingleEditor ? this.jsSingleEditor.getValue() : this.getJsArraySingleText()
        label = 'JS数组(单行)'
      } else if (type === 'jsMulti') {
        text = this.jsMultiEditor ? this.jsMultiEditor.getValue() : this.getJsArrayMultiText()
        label = 'JS数组(多行)'
      } else if (type === 'sqlSimpleSingle') {
        text = this.sqlSimpleSingleEditor ? this.sqlSimpleSingleEditor.getValue() : this.getSqlSimpleSingleText()
        label = 'SQL字段名(单行)'
      } else if (type === 'sqlSimpleMulti') {
        text = this.sqlSimpleMultiEditor ? this.sqlSimpleMultiEditor.getValue() : this.getSqlSimpleMultiText()
        label = 'SQL字段名(多行)'
      } else if (type === 'nameTitle') {
        text = this.nameTitleEditor ? this.nameTitleEditor.getValue() : this.getNameTitleText()
        label = '字段名标题'
      } else if (type === 'sqlAdvanced') {
        text = this.sqlAdvancedEditor ? this.sqlAdvancedEditor.getValue() : this.getSqlAdvancedText()
        label = 'SQL字段名(高级)'
      }
      if (text) this.copyToClipboard(text, label)
    }
  },
  mounted() {
    this.initLanguages()
    if (this.mainTable) {
      this.mainTable.onPageChange = (page, limit) => {
        this.handlePageChange(page, limit)
      }
    }
  }
}
</script>

<style lang="scss">
.query-page {
  padding: 16px;
}
.page-header-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 16px;
}
.page-summary {
  color: #606266;
  margin: 0;
  font-size: 13px;
}
.result-panel {
  margin-top: 20px;
}

.wrap-cell {
  white-space: normal;
  word-break: break-word;
}

.wrap-cell .cell {
  white-space: normal;
  word-break: break-word;
}

.el-table .cell.el-tooltip {
  white-space: normal !important;
  word-break: break-word !important;
}

.el-table__body tr {
  cursor: pointer;
}

.el-table__body tr.current-row>td {
  background-color: #DCDCDC !important;
  color: #000000;
}

.el-table__body tr:hover>td {
  background-color: #d7dcdc !important;
}

.json-tabs {
  margin-top: 16px;
}
.json-toolbar {
  margin-bottom: 8px;
  text-align: right;
}
.monaco-container {
  height: 350px;
  border: 1px solid #dcdfe6;
  border-radius: 4px;
}
.monaco-wrapper {
  position: relative;
}

/* 多语言列: 当前语言高亮, 无译文占位 */
.ml-current {
  color: #409eff;
  font-weight: 600;
}
.ml-empty {
  color: #c0c4cc;
}
</style>
