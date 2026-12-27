<template>
  <section class="query-page">
    <el-card>
      <div class="page-header-row">
        <div>
          <h2>应用安全组授权查询</h2>
          <p class="page-summary">只显示安全组中已配置应用授权的应用（APPLICATIONAUTH），点击行查看权限信息与安全组权限。</p>
        </div>
        <div class="header-actions">
          <saved-query-panel ref="savedQuery" appname="MAXAPPS" :default-where="buildFilterWhere()" @whereChange="handleQuery" />
        </div>
      </div>

      <el-form ref="queryForm" :model="formData" :inline="true" label-width="80px" @submit.native.prevent>
        <el-form-item label="APP">
          <el-input v-model="formData.app" placeholder="=精确/%模糊" clearable style="width: 200px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="formData.description" placeholder="描述关键词" clearable style="width: 200px;" @keyup.enter.native="handleQuery" />
        </el-form-item>
        <el-form-item>
          <el-button type="cyan" icon="el-icon-search" size="mini" :loading="loading" @click="handleQuery">搜索</el-button>
          <el-button icon="el-icon-refresh" size="mini" @click="resetForm">重置</el-button>
          <el-select v-model="groupDisplayMode" size="mini" style="width: 190px; margin-left: 10px;">
            <el-option label="显示安全组名称" value="name" />
            <el-option label="显示安全组描述" value="desc" />
            <el-option label="显示安全组名称(描述)" value="both" />
          </el-select>
          <span class="inline-label">隐藏安全组</span>
          <el-select
            v-model="hiddenGroupNames"
            multiple
            collapse-tags
            filterable
            clearable
            size="mini"
            style="width: 220px; margin-left: 6px;"
            placeholder="选择要隐藏的安全组"
            :loading="groupOptionsLoading"
            @visible-change="handleGroupOptionsVisible"
            @change="handleHiddenGroupsChange">
            <el-option v-for="name in groupOptions" :key="name" :label="name" :value="name" />
          </el-select>
          <el-button size="mini" icon="el-icon-s-operation" style="margin-left: 10px;" @click="openSchemeManager">隐藏方案</el-button>
          <span v-if="selectedFilterSchemeName" class="scheme-name">{{ selectedFilterSchemeName }}</span>
        </el-form-item>
      </el-form>

      <el-tabs v-model="listTab" class="filter-tabs" @tab-click="handleTabChange">
        <el-tab-pane label="所有" name="all" />
        <el-tab-pane label="应用XML" name="xml" />
        <el-tab-pane label="MAFAPP" name="mafapp" />
      </el-tabs>

      <div class="result-panel">
        <SksTable
          width="100%"
          :showTableColumnButton="true"
          :showRefreshButton="false"
          :mainTable="mainTable"
          :visibleTop="true"
          :highlight-current-row="true"
          @rowClickAfter="openDetail"
          @refresh="fetchList">
          <template slot="none-GROUPS" slot-scope="scope">
            <span v-if="!visibleGroups(scope.row.GROUPS).length" class="empty-cell">-</span>
            <div v-else class="group-cell">
              <el-tooltip
                v-for="g in visibleGroups(scope.row.GROUPS)"
                :key="g.GROUPNAME"
                :content="g.GROUPNAME + (g.DESCRIPTION ? '：' + g.DESCRIPTION : '')"
                placement="top">
                <el-tag size="mini" class="group-tag">{{ groupTagText(g, groupDisplayMode) }}</el-tag>
              </el-tooltip>
            </div>
          </template>
          <template slot="default"></template>
        </SksTable>
        <el-empty v-if="!loading && total === 0 && hasSearched" description="暂无查询结果" />
        <el-empty v-if="!loading && total === 0 && !hasSearched" description="请输入关键词后点击搜索" />
      </div>
    </el-card>

    <!-- 应用安全组授权详情 -->
    <el-dialog
      :title="'应用安全组授权 - ' + (dialog.app || '')"
      :visible.sync="dialog.visible"
      width="1200px"
      top="5vh"
      :close-on-click-modal="false">
      <div v-loading="dialog.loading" element-loading-text="加载中...">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="应用">{{ appInfo.APP || dialog.app }}</el-descriptions-item>
          <el-descriptions-item label="应用类型">{{ appInfo.APPTYPE || '-' }}</el-descriptions-item>
          <el-descriptions-item label="描述">{{ appInfo.DESCRIPTION || '-' }}</el-descriptions-item>
          <el-descriptions-item label="应用ID">{{ appInfo.MAXAPPSID || '-' }}</el-descriptions-item>
        </el-descriptions>

        <el-tabs v-if="!dialog.loading" v-model="dialog.activeTab" type="border-card" class="detail-tabs">
          <!-- 权限信息 -->
          <el-tab-pane :label="'权限信息(' + optionRows.length + ')'" name="options">
            <div class="subtable-filter-bar">
              <el-input v-model="dialog.optionKeyword" placeholder="权限/描述/安全组过滤" size="mini" clearable style="width: 260px;" />
              <el-select v-model="dialog.optionGroupDisplayMode" size="mini" style="width: 190px;">
                <el-option label="显示安全组名称" value="name" />
                <el-option label="显示安全组描述" value="desc" />
                <el-option label="显示安全组名称(描述)" value="both" />
              </el-select>
              <span class="filter-count">显示 {{ filteredOptions.length }} / {{ optionRows.length }} 个权限</span>
            </div>
            <el-table :data="filteredOptions" border stripe size="mini" max-height="460" style="width: 100%;">
              <el-table-column prop="OPTIONNAME" label="权限(签名)" min-width="200" show-overflow-tooltip />
              <el-table-column prop="DESCRIPTION" label="权限描述" min-width="240" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span :class="{ 'empty-cell': !scope.row.DESCRIPTION }">{{ scope.row.DESCRIPTION || '-' }}</span>
                </template>
              </el-table-column>
              <el-table-column label="拥有该权限的安全组" min-width="320">
                <template slot-scope="scope">
                  <span v-if="!visibleGroups(scope.row.GROUPS).length" class="empty-cell">-</span>
                  <div v-else class="group-cell">
                    <el-tooltip
                      v-for="g in visibleGroups(scope.row.GROUPS)"
                      :key="g.GROUPNAME"
                      :content="g.GROUPNAME + (g.DESCRIPTION ? '：' + g.DESCRIPTION : '')"
                      placement="top">
                      <el-tag size="mini" class="group-tag">{{ groupTagText(g, dialog.optionGroupDisplayMode) }}</el-tag>
                    </el-tooltip>
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </el-tab-pane>

          <!-- 安全组权限 -->
          <el-tab-pane :label="'安全组权限(' + groupRows.length + ')'" name="groups">
            <div class="group-auth-layout">
              <div class="group-auth-left">
                <div class="subtable-filter-bar">
                  <el-input v-model="dialog.groupKeyword" placeholder="组名/描述过滤" size="mini" clearable style="width: 180px;" />
                  <el-checkbox v-model="dialog.showPermissionName">显示权限名称</el-checkbox>
                </div>
                <el-table
                  :data="filteredGroups"
                  border
                  stripe
                  size="mini"
                  max-height="440"
                  highlight-current-row
                  row-key="GROUPNAME"
                  @row-click="handleGroupClick">
                  <el-table-column prop="GROUPNAME" label="安全组" min-width="150" show-overflow-tooltip />
                  <el-table-column prop="DESCRIPTION" label="描述" min-width="170" show-overflow-tooltip>
                    <template slot-scope="scope">
                      <span :class="{ 'empty-cell': !scope.row.DESCRIPTION }">{{ scope.row.DESCRIPTION || '-' }}</span>
                    </template>
                  </el-table-column>
                  <el-table-column v-if="dialog.showPermissionName" label="权限(描述)" min-width="260">
                    <template slot-scope="scope">
                      <div v-for="opt in scope.row.OPTIONS" :key="opt.OPTIONNAME" class="perm-line">
                        <span class="perm-name">{{ opt.OPTIONNAME }}</span>
                        <span class="perm-desc">{{ opt.DESCRIPTION || '' }}</span>
                      </div>
                    </template>
                  </el-table-column>
                </el-table>
              </div>
              <div class="group-auth-right">
                <div class="subtable-filter-bar">
                  <span class="filter-count">
                    {{ selectedGroup ? '安全组 ' + selectedGroup.GROUPNAME + '（' + (selectedGroup.DESCRIPTION || '-') + '）的权限' : '点击左侧安全组查看拥有的权限' }}
                  </span>
                </div>
                <el-table :data="selectedGroup ? selectedGroup.OPTIONS : []" border stripe size="mini" max-height="440" style="width: 100%;">
                  <el-table-column prop="OPTIONNAME" label="权限(签名)" min-width="180" show-overflow-tooltip />
                  <el-table-column prop="DESCRIPTION" label="权限描述" min-width="220" show-overflow-tooltip>
                    <template slot-scope="scope">
                      <span :class="{ 'empty-cell': !scope.row.DESCRIPTION }">{{ scope.row.DESCRIPTION || '-' }}</span>
                    </template>
                  </el-table-column>
                </el-table>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
      <span slot="footer" class="dialog-footer">
        <el-button @click="dialog.visible = false">关 闭</el-button>
      </span>
    </el-dialog>

    <!-- 隐藏方案管理 -->
    <el-dialog title="隐藏方案管理" :visible.sync="schemeManageDialog.visible" width="760px" append-to-body :close-on-click-modal="false">
      <div class="scheme-save-bar">
        <el-input
          v-model="schemeManageDialog.saveName"
          size="mini"
          placeholder="输入方案名称保存当前隐藏选项（同名覆盖）"
          maxlength="200"
          style="width: 300px;"
          @keyup.enter.native="saveCurrentScheme" />
        <el-button type="primary" size="mini" :disabled="!hiddenGroupNames.length" @click="saveCurrentScheme">保存当前选择</el-button>
        <span class="filter-count">当前已选 {{ hiddenGroupNames.length }} 个安全组</span>
      </div>
      <el-table :data="filterSchemeList" border stripe size="mini" max-height="380" v-loading="schemeManageDialog.loading">
        <el-table-column prop="name" label="方案名称" min-width="140" show-overflow-tooltip />
        <el-table-column label="隐藏的安全组" min-width="260" show-overflow-tooltip>
          <template slot-scope="scope">
            <span :class="{ 'empty-cell': !scope.row.hiddenCount }">{{ schemeGroupText(scope.row) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="hiddenCount" label="数量" width="70" />
        <el-table-column prop="updatedAt" label="更新时间" width="170" />
        <el-table-column label="操作" width="130" fixed="right">
          <template slot-scope="scope">
            <el-button type="text" size="mini" @click="applyScheme(scope.row)">应用</el-button>
            <el-button type="text" size="mini" class="danger-text" @click="deleteScheme(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <span slot="footer" class="dialog-footer">
        <el-button @click="schemeManageDialog.visible = false">关 闭</el-button>
      </span>
    </el-dialog>
  </section>
</template>

<script>
import { deleteGroupFilterScheme, getAppAuthDetail, listGroupFilterSchemes, queryAppAuthList, saveGroupFilterScheme } from '@/api/appauth'
import { querySecurGroup } from '@/api/securgroup'
import { sksPageMixin } from 'sks-plugin-el-erp/lib/sks-page'
import { getDefaultLangcode, loadLanguageConfig } from '@/utils/mmp/mmp-config'
import { handleApiError } from '@/utils/mmp/api-error'
import SavedQueryPanel from '@/views/components/SavedQueryPanel.vue'

export default {
  name: 'AppAuthQuery',
  mixins: [sksPageMixin],
  components: { SavedQueryPanel },
  data() {
    return {
      loading: false,
      hasSearched: false,
      total: 0,
      listTab: 'all',
      // 授权安全组显示方式: name=名称 / desc=描述 / both=名称(描述)
      groupDisplayMode: 'name',
      // 隐藏安全组(仅显示过滤): 选中的安全组名称
      hiddenGroupNames: [],
      // 所有安全组名称(下拉选项, 首次展开时加载)
      groupOptions: [],
      groupOptionsLoading: false,
      // 隐藏安全组方案(MySQL)
      filterSchemeList: [],
      selectedFilterSchemeId: null,
      schemeManageDialog: {
        visible: false,
        loading: false,
        saveName: ''
      },
      formData: {
        app: '',
        description: ''
      },
      dialog: {
        visible: false,
        loading: false,
        app: '',
        activeTab: 'options',
        optionKeyword: '',
        optionGroupDisplayMode: 'name',
        groupKeyword: '',
        showPermissionName: false,
        selectedGroupName: '',
        data: {}
      }
    }
  },
  computed: {
    // 应用主信息(appauthDetail 返回的 maxappsList[0])
    appInfo() {
      const data = this.dialog.data || {}
      const list = Array.isArray(data.maxappsList) ? data.maxappsList : []
      return list.length ? list[0] : {}
    },
    // 权限视角: [{OPTIONNAME, DESCRIPTION, GROUPS:[{GROUPNAME,DESCRIPTION}]}]
    optionRows() {
      const data = this.dialog.data || {}
      return Array.isArray(data.OPTIONS) ? data.OPTIONS : []
    },
    // 安全组视角: [{GROUPNAME, DESCRIPTION, OPTIONS:[{OPTIONNAME,DESCRIPTION}]}]
    groupRows() {
      const data = this.dialog.data || {}
      return Array.isArray(data.GROUPS) ? data.GROUPS : []
    },
    filteredOptions() {
      const keyword = String(this.dialog.optionKeyword || '').trim().toLowerCase()
      if (!keyword) return this.optionRows
      return this.optionRows.filter(opt => {
        if (this.matchText(opt.OPTIONNAME, keyword) || this.matchText(opt.DESCRIPTION, keyword)) return true
        const groups = Array.isArray(opt.GROUPS) ? opt.GROUPS : []
        return groups.some(g => this.matchText(g.GROUPNAME, keyword) || this.matchText(g.DESCRIPTION, keyword))
      })
    },
    filteredGroups() {
      const keyword = String(this.dialog.groupKeyword || '').trim().toLowerCase()
      if (!keyword) return this.groupRows
      return this.groupRows.filter(g => {
        if (this.matchText(g.GROUPNAME, keyword) || this.matchText(g.DESCRIPTION, keyword)) return true
        const options = Array.isArray(g.OPTIONS) ? g.OPTIONS : []
        return options.some(opt => this.matchText(opt.OPTIONNAME, keyword) || this.matchText(opt.DESCRIPTION, keyword))
      })
    },
    selectedGroup() {
      const name = this.dialog.selectedGroupName
      if (!name) return null
      return this.groupRows.find(g => g.GROUPNAME === name) || null
    },
    // 需要隐藏的安全组集合
    hiddenGroupSet() {
      return new Set(this.hiddenGroupNames || [])
    },
    // 当前生效的隐藏方案名称(未选择/已手动修改则为空)
    selectedFilterSchemeName() {
      if (!this.selectedFilterSchemeId) return ''
      const scheme = this.filterSchemeList.find(s => s.id === this.selectedFilterSchemeId)
      return scheme ? scheme.name : ''
    }
  },
  created() {
    loadLanguageConfig()
  },
  mounted() {
    if (this.mainTable) {
      this.mainTable.onPageChange = (page, limit) => {
        this.handlePageChange(page, limit)
      }
    }
    this.handleQuery()
    this.loadFilterSchemes()
  },
  methods: {
    matchText(value, keyword) {
      if (value === null || value === undefined) return false
      return String(value).toLowerCase().indexOf(keyword) >= 0
    },
    // 按显示方式返回安全组标签文本: name=名称 / desc=描述(无描述回退名称) / both=名称(描述)
    groupTagText(group, mode) {
      if (!group) return ''
      const name = group.GROUPNAME || ''
      const desc = group.DESCRIPTION || ''
      if (mode === 'desc') return desc || name
      if (mode === 'both') return desc ? name + '(' + desc + ')' : name
      return name
    },
    // 按「隐藏安全组」过滤后的安全组列表(仅显示过滤)
    visibleGroups(groups) {
      if (!Array.isArray(groups)) return []
      const hidden = this.hiddenGroupSet
      if (!hidden.size) return groups
      return groups.filter(g => !hidden.has(g.GROUPNAME))
    },
    // 安全组下拉展开时加载所有安全组名称(只加载一次)
    handleGroupOptionsVisible(visible) {
      if (visible) {
        this.loadGroupOptions()
      }
    },
    loadGroupOptions() {
      if (this.groupOptions.length || this.groupOptionsLoading) return
      this.groupOptionsLoading = true
      querySecurGroup({
        _action: 'query',
        _langcode: getDefaultLangcode(),
        pageNum: 1,
        pageSize: 3000
      }).then(res => {
        const data = res.data || res
        if (data && data.status === 'error') {
          handleApiError(data, '查询安全组列表失败: ' + (data.message || '未知错误'))
          return
        }
        const payload = (data && data.data) || data || {}
        const list = payload.maxgroupList || payload.groups || []
        this.groupOptions = list.map(item => item.GROUPNAME).filter(name => !!name).sort()
      }).catch(err => {
        const respData = err.response && err.response.data
        handleApiError(respData && typeof respData === 'object' ? respData : null, '查询安全组列表失败: ' + (err.message || String(err)))
      }).finally(() => {
        this.groupOptionsLoading = false
      })
    },
    // 隐藏方案列表(MySQL)
    loadFilterSchemes(showLoading) {
      if (showLoading) {
        this.schemeManageDialog.loading = true
      }
      listGroupFilterSchemes().then(res => {
        if (res.code === 200) {
          this.filterSchemeList = res.data || []
          if (this.selectedFilterSchemeId && !this.filterSchemeList.some(s => s.id === this.selectedFilterSchemeId)) {
            this.selectedFilterSchemeId = null
          }
        }
      }).catch(err => {
        console.warn('加载隐藏安全组方案失败:', err)
      }).finally(() => {
        this.schemeManageDialog.loading = false
      })
    },
    // 打开隐藏方案管理弹窗
    openSchemeManager() {
      this.schemeManageDialog.saveName = this.selectedFilterSchemeName || ''
      this.schemeManageDialog.visible = true
      this.loadFilterSchemes(true)
    },
    // 方案包含的安全组文本(管理弹窗列显示)
    schemeGroupText(scheme) {
      const names = Array.isArray(scheme.hiddenGroups) ? scheme.hiddenGroups : []
      return names.length ? names.join('、') : '-'
    },
    // 应用方案: 当前隐藏选项替换为方案内容
    applyScheme(scheme) {
      if (!scheme) return
      this.hiddenGroupNames = Array.isArray(scheme.hiddenGroups) ? [...scheme.hiddenGroups] : []
      this.selectedFilterSchemeId = scheme.id
      this.schemeManageDialog.visible = false
      if (this.hiddenGroupNames.length) {
        this.$message.success('已应用隐藏方案「' + scheme.name + '」，隐藏 ' + this.hiddenGroupNames.length + ' 个安全组')
      } else {
        this.$message.info('方案「' + scheme.name + '」未包含安全组')
      }
    },
    // 保存当前隐藏选项为方案(同名覆盖)
    saveCurrentScheme() {
      if (!this.hiddenGroupNames.length) {
        this.$message.warning('请先选择要隐藏的安全组')
        return
      }
      const name = String(this.schemeManageDialog.saveName || '').trim()
      if (!name) {
        this.$message.warning('请输入方案名称')
        return
      }
      saveGroupFilterScheme({
        name,
        hiddenGroups: this.hiddenGroupNames
      }).then(res => {
        if (res.code === 200) {
          this.$message.success('保存方案成功')
          if (res.data && res.data.id) {
            this.selectedFilterSchemeId = res.data.id
          }
          this.loadFilterSchemes(true)
        } else {
          this.$message.error('保存方案失败: ' + (res.message || '未知错误'))
        }
      }).catch(err => {
        this.$message.error('保存方案失败: ' + (err.message || String(err)))
      })
    },
    // 删除方案
    deleteScheme(scheme) {
      if (!scheme) return
      this.$confirm('确定删除隐藏方案「' + scheme.name + '」吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        deleteGroupFilterScheme(scheme.id).then(res => {
          if (res.code === 200) {
            this.$message.success('删除成功')
            if (this.selectedFilterSchemeId === scheme.id) {
              this.selectedFilterSchemeId = null
            }
            this.loadFilterSchemes(true)
          } else {
            this.$message.error('删除失败: ' + (res.message || '未知错误'))
          }
        }).catch(err => {
          this.$message.error('删除失败: ' + (err.message || String(err)))
        })
      }).catch(() => {})
    },
    // 手动修改隐藏选项后, 已应用的方案标记失效
    handleHiddenGroupsChange() {
      this.selectedFilterSchemeId = null
    },
    initMainTableParam() {
      return {
        ownerName: 'MAXAPPS',
        uniqueId: 'appauth-app',
        sksAppName: 'appauth',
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
            { prop: 'APP', label: 'APP', minWidth: 200 },
            { prop: 'APPTYPE', label: 'APPTYPE', width: 110 },
            { prop: 'DESCRIPTION', label: '描述', minWidth: 240 },
            { prop: 'GROUPS', label: '授权安全组', minWidth: 320, htmlType: 'none' },
            { prop: 'MAXAPPSID', label: 'MAXAPPSID', width: 120 }
          ]),
        queryParamsColumnListEnable: false,
        queryParamsColumnList: []
      }
    },
    // 保存查询预填条件: 主表别名用 MAXAPPS(脚本 MboSet 的 where 别名)
    buildFilterWhere() {
      const esc = value => String(value).replace(/'/g, "''")
      const conds = ['exists (select 1 from applicationauth aa where aa.app = MAXAPPS.APP)']
      const app = String(this.formData.app || '').trim()
      if (app) {
        if (app.charAt(0) === '=') {
          conds.push("upper(MAXAPPS.APP) = '" + esc(app.substring(1).toUpperCase()) + "'")
        } else {
          conds.push("upper(MAXAPPS.APP) like '%" + esc(app.toUpperCase()) + "%'")
        }
      }
      const description = String(this.formData.description || '').trim()
      if (description) {
        const like = '%' + esc(description.toUpperCase()) + '%'
        conds.push("upper(MAXAPPS.DESCRIPTION) like '" + like + "'")
      }
      if (this.listTab === 'xml') {
        conds.push('exists (select 1 from maxpresentation xp where xp.app = MAXAPPS.APP)')
      } else if (this.listTab === 'mafapp') {
        conds.push("MAXAPPS.APPTYPE in ('WC')")
      }
      return conds.join(' and ')
    },
    handleQuery() {
      this.hasSearched = true
      this.mainTable.queryParams.pageNum = 1
      this.fetchList()
    },
    handleTabChange() {
      this.hasSearched = true
      this.mainTable.queryParams.pageNum = 1
      this.fetchList()
    },
    fetchList() {
      this.loading = true
      const params = {
        app: this.formData.app || undefined,
        description: this.formData.description || undefined,
        tab: this.listTab,
        pageNum: this.mainTable.queryParams.pageNum,
        pageSize: this.mainTable.queryParams.pageSize
      }
      const customWhere = this.$refs.savedQuery ? this.$refs.savedQuery.getWhere() : ''
      if (customWhere) {
        params.where = customWhere
      }
      queryAppAuthList(params, getDefaultLangcode())
        .then(res => {
          const data = res.data || res
          if (data && data.status === 'error') {
            this.mainTable.list = []
            this.mainTable.total = 0
            this.total = 0
            handleApiError(data, '查询失败: ' + (data.message || '未知错误'))
            return
          }
          const payload = (data && data.data) || data || {}
          this.mainTable.list = payload.maxappsList || []
          this.mainTable.total = payload.total || 0
          this.total = payload.total || 0
        })
        .catch(err => {
          const respData = err.response && err.response.data
          handleApiError(respData && typeof respData === 'object' ? respData : null, '查询失败: ' + (err.message || String(err)))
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
        app: '',
        description: ''
      }
      this.listTab = 'all'
      this.hasSearched = false
      if (this.$refs.savedQuery) {
        this.$refs.savedQuery.setWhere('')
      }
      this.mainTable.list = []
      this.mainTable.total = 0
      this.total = 0
      this.mainTable.queryParams.pageNum = 1
    },
    openDetail(row) {
      if (!row || !row.APP) return
      this.dialog.visible = true
      this.dialog.loading = true
      this.dialog.app = row.APP
      this.dialog.activeTab = 'options'
      this.dialog.optionKeyword = ''
      this.dialog.groupKeyword = ''
      this.dialog.showPermissionName = false
      this.dialog.selectedGroupName = ''
      this.dialog.data = {}
      getAppAuthDetail(row.APP, getDefaultLangcode()).then(res => {
        const data = res.data || res
        if (data && data.status === 'error') {
          this.dialog.data = {}
          handleApiError(data, '查询授权详情失败: ' + (data.message || '未知错误'))
          return
        }
        this.dialog.data = (data && data.data) || data || {}
      }).catch(err => {
        const respData = err.response && err.response.data
        handleApiError(respData && typeof respData === 'object' ? respData : null, '查询授权详情失败: ' + (err.message || String(err)))
      }).finally(() => {
        this.dialog.loading = false
      })
    },
    handleGroupClick(row) {
      this.dialog.selectedGroupName = row.GROUPNAME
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
  h2 {
    margin: 0 0 4px 0;
    font-size: 18px;
    font-weight: 600;
  }
}
.page-summary {
  color: #606266;
  margin: 0;
  font-size: 13px;
}
.header-actions {
  display: flex;
  align-items: center;
}
.result-panel {
  margin-top: 8px;
}
.group-tag {
  margin: 0 6px 4px 0;
}
.group-cell {
  white-space: normal;
  word-break: break-word;
  line-height: 22px;
}
.inline-label {
  color: #606266;
  font-size: 13px;
  margin-left: 10px;
}
.scheme-name {
  color: #e6a23c;
  font-size: 13px;
  font-weight: 600;
  margin-left: 8px;
}
.scheme-save-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.danger-text {
  color: #f56c6c;
}
.empty-cell {
  color: #909399;
}
.detail-tabs {
  margin-top: 12px;
}
.subtable-filter-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 8px;
}
.filter-count {
  color: #606266;
  font-size: 12px;
}
.group-auth-layout {
  display: flex;
  gap: 16px;
}
.group-auth-left,
.group-auth-right {
  flex: 1;
  min-width: 0;
}
.perm-line {
  line-height: 20px;
}
.perm-name {
  font-weight: 600;
  margin-right: 6px;
}
.perm-desc {
  color: #909399;
}
</style>
