import Vue from 'vue'
import Router from 'vue-router'

Vue.use(Router)

/* Layout */
import Layout from '/src/layout'
import ParentView from '/src/components/ParentView'

/**
 * Note: 路由配置项
 *
 * hidden: true                   // 当设置 true 的时候该路由不会再侧边栏出现 如401，login等页面，或者如一些编辑页面/edit/1
 * alwaysShow: true               // 当你一个路由下面的 children 声明的路由大于1个时，自动会变成嵌套的模式--如组件页面
 *                                // 只有一个时，会将那个子路由当做根路由显示在侧边栏--如引导页面
 *                                // 若你想不管路由下面的 children 声明的个数都显示你的根路由
 *                                // 你可以设置 alwaysShow: true，这样它就会忽略之前定义的规则，一直显示根路由
 * redirect: noRedirect           // 当设置 noRedirect 的时候该路由在面包屑导航中不可被点击
 * name:'router-name'             // 设定路由的名字，一定要填写不然使用<keep-alive>时会出现各种问题
 * meta : {
    noCache: true                // 如果设置为true，则不会被 <keep-alive> 缓存(默认 false)
    title: 'title'               // 设置该路由在侧边栏和面包屑中展示的名字
    icon: 'svg-name'             // 设置该路由的图标，对应路径src/assets/icons/svg
    breadcrumb: false            // 如果设置为false，则不会在breadcrumb面包屑中显示
  }
 */


// 公共路由
export const constantRoutes = [
    {
        path: '/redirect',
        component: Layout,
        hidden: true,
        children: [
            {
                path: '/redirect/:path(.*)',
                component: (resolve) => require(['@/views/redirect'], resolve)
            }
        ]
    },
    {
        path: '/login',
        component: (resolve) => require(['@/views/login'], resolve),
        hidden: true
    },
    {
        path: '/404',
        component: (resolve) => require(['@/views/error/404'], resolve),
        hidden: true
    },
    {
        path: '/401',
        component: (resolve) => require(['@/views/error/401'], resolve),
        hidden: true
    },
    {
        path: '',
        component: Layout,
        redirect: 'index',
        children: [
            {
                path: 'index',
                component: (resolve) => require(['/src/views/index'], resolve),
                name: '首页',
                meta: { title: '首页', icon: 'dashboard', noCache: false, affix: true }
            },
        ]
    },
     {
        path: '/sks-components',
        component: Layout,
        name: 'SksComponents',
        meta: { title: '组件示例', icon: '' ,noCache: false},
        hidden: false,
        children: [
            {
                path: 'index',
                component: (resolve) => require(['/src/views/components/index'], resolve),
                name: 'sksComponentIconsIndex',
                meta: { title: '组件首页', icon: '' ,noCache: false}
            },
            {
                path: 'icons',
                component: (resolve) => require(['/src/views/components/icons/index'], resolve),
                name: 'WangbaoComponentsIndex',
                meta: { title: '图标', icon: '' ,noCache: false}
            },
            {
                path: 'echarts/bar',
                component: (resolve) => require(['/src/views/components/echarts/bar/index'], resolve),
                name: 'WangbaoComponentsEchartsBar',
                meta: { title: '柱状图', icon: '' ,noCache: false},
            },
            {
                path: 'test-excel',
                component: (resolve) => require(['/src/views/test/testExcel/index'], resolve),
                name: 'TestExcelPaste',
                meta: { title: 'Excel粘贴测试', icon: '' ,noCache: false},
            },
        ]
    },
    {
        path: '/v1',
        name: "v1",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "V1",
            "icon": "el-icon-s-order",
            "noCache": false
        },
        children: [
            {
                path: 'maxsys',
                name: 'V1MaxSys',
                component: ParentView,
                redirect: 'noRedirect',
                alwaysShow: true,
                meta: { title: 'maximo系统工具', icon: 'tool', noCache: false },
                children: [
                    {
                        path: 'messages',
                        component: (resolve) => require(['/src/views/maximo/MessagesQuery'], resolve),
                        name: 'MaxMessageV1',
                        meta: { title: '消息查询', icon: 'message', noCache: false }
                    }
                ]
            },
            {
                path: 'maxobject',
                name: 'V1MaxObject',
                component: ParentView,
                redirect: 'noRedirect',
                alwaysShow: true,
                meta: { title: 'Max配置', icon: 'table', noCache: false },
                children: [
                    {
                        path: 'index',
                        component: (resolve) => require(['/src/views/maximo/maxobject/MaxObjectList'], resolve),
                        name: 'V1MaxObjectList',
                        meta: { title: '对象列表', icon: 'list', noCache: false }
                    },
                    {
                        path: 'detail/index/:objectname',
                        hidden: true,
                        component: (resolve) => require(['/src/views/maximo/maxobject/MaxObjectDetail'], resolve),
                        name: 'V1MaxObjectDetail',
                        meta: { title: '对象详情', activeMenu: '/v1/maxobject/index', noCache: false }
                    },
                    {
                        path: 'attr',
                        component: (resolve) => require(['/src/views/maximo/maxattr/index'], resolve),
                        name: 'V1MaxAttrList',
                        meta: { title: '字段查询', icon: 'tickets', noCache: false }
                    },
                    {
                        path: 'domain',
                        component: (resolve) => require(['/src/views/maximo/domain/index'], resolve),
                        name: 'V1DomainQuery',
                        meta: { title: '域查询', icon: 'link', noCache: false }
                    }
                ]
            }
        ]
    },
    {
        path: '/maxsys',
        name: "maxsys",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "maximo系统工具",
            "icon": "tool",
            "noCache": false
        },
        children: [
            {
                path: 'messages',
                component: (resolve) => require(['/src/views/maximo_v2/maxmessage/index'], resolve),
                name: 'MessagesQuery',
                meta: { title: '消息查询', icon: 'message', noCache: false }
            },
            {
                path: 'maxscript',
                component: (resolve) => require(['/src/views/maximo/maxscript/AutoScriptQuery'], resolve),
                name: 'AutoScriptQuery',
                meta: { title: '脚本查询', icon: 'code', noCache: false }
            },
            {
                path: 'maxscriptcompare',
                hidden: true,
                component: (resolve) => require(['/src/views/maximo/maxscript/AutoScriptCompare'], resolve),
                name: 'AutoScriptCompare',
                meta: { title: '脚本版本比较', activeMenu: '/maxsys/maxscript', noCache: false }
            },
            {
                path: 'maxscriptaudit',
                component: (resolve) => require(['/src/views/maximo/maxscript/AutoScriptAudit'], resolve),
                name: 'AutoScriptAudit',
                meta: { title: '脚本审计记录', icon: 'log', noCache: false }
            },
            {
                path: 'maxscripthistory',
                component: (resolve) => require(['/src/views/maximo/maxscript/AutoScriptHistory'], resolve),
                name: 'AutoScriptHistory',
                meta: { title: '脚本历史记录', icon: 'time', noCache: false }
            },
            {
                path: 'maxmenu',
                component: (resolve) => require(['/src/views/maximo/maxmenu/MaxMenuTree'], resolve),
                name: 'MaxMenuTree',
                meta: { title: '菜单管理', icon: 'tree', noCache: false }
            },
            {
                path: 'mafappdata',
                component: (resolve) => require(['/src/views/maximo/mafappdata/index'], resolve),
                name: 'MafAppData',
                meta: { title: 'MAF应用包', icon: 'upload', noCache: false }
            },
            {
                path: 'maxsession',
                component: (resolve) => require(['/src/views/maximo/maxsession/MaxSession'], resolve),
                name: 'MaxSession',
                meta: { title: '在线用户', icon: 'user', noCache: false }
            },
            {
                path: 'maxcache',
                component: (resolve) => require(['/src/views/maximo/maxcache/index'], resolve),
                name: 'MaxCache',
                meta: { title: '缓存管理', icon: 'tool', noCache: false }
            },
            {
                path: 'maxsequence',
                component: (resolve) => require(['/src/views/maximo/maxsequence/index'], resolve),
                name: 'MaxSequence',
                meta: { title: '序列诊断', icon: 'tool', noCache: false }
            }
        ]
    },
    {
        path: '/baseconfig',
        name: "baseconfig",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "基础配置",
            "icon": "component",
            "noCache": false
        },
        children: [
            {
                path: 'autokey',
                component: (resolve) => require(['/src/views/maximo_v2/autokey/index'], resolve),
                name: 'AutokeyQuery',
                meta: { title: 'AUTOKEY自动编号', icon: 'number', noCache: false }
            }
        ]
    },
    {
        path: '/security',
        name: "security",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "安全性",
            "icon": "password",
            "noCache": false
        },
        children: [
            {
                path: 'maxgroup',
                component: (resolve) => require(['/src/views/maximo_v2/maxgroup/index'], resolve),
                name: 'SecurGroupQuery',
                meta: { title: '安全组查询', icon: 'lock', noCache: false }
            },
            {
                path: 'maxgroupPermissionExport',
                component: (resolve) => require(['/src/views/maximo_v2/maxgroup/permission-export'], resolve),
                name: 'SecurGroupPermissionExport',
                meta: { title: '安全组应用权限导出', icon: 'lock', noCache: false }
            },
            {
                path: 'appauth',
                component: (resolve) => require(['/src/views/maximo_v2/appauth/index'], resolve),
                name: 'AppAuthQuery',
                meta: { title: '应用安全组授权查询', icon: 'lock', noCache: false }
            }
        ]
    },
    {
        path: '/maslog',
        name: "maslog",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "maximo日志",
            "icon": "log",
            "noCache": false
        },
        children: [
            {
                path: 'masLogViewer',
                component: (resolve) => require(['/src/views/maximo/maslog/MasLogViewer'], resolve),
                name: 'MasLogViewer',
                meta: { title: '日志查询', icon: 'log', noCache: false }
            },
            {
                path: 'maximoLogViewer',
                component: (resolve) => require(['/src/views/maximo/maslog/MaximoLogViewer'], resolve),
                name: 'MaximoLogViewer',
                meta: { title: 'Maximo日志', icon: 'log', noCache: false }
            },
            {
                path: 'masLogMarker',
                component: (resolve) => require(['/src/views/maximo/maslog/MasLogMarker'], resolve),
                name: 'MasLogMarker',
                meta: { title: '日志标记', icon: 'mark', noCache: false }
            },
            {
                path: 'loggerLevel',
                component: (resolve) => require(['/src/views/maximo/maslog/LoggerLevelManager'], resolve),
                name: 'LoggerLevelManager',
                meta: { title: '日志级别', icon: 'edit', noCache: false }
            }
        ]
    },
    {
        path: '/maxobject',
        name: "maxobject",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "Max配置",
            "icon": "table",
            "noCache": false
        },
        children: [
            {
                path: 'index',
                component: (resolve) => require(['/src/views/maximo_v2/maxobject/MaxObjectList'], resolve),
                name: 'MaxObjectList',
                meta: { title: '对象列表', icon: 'list', noCache: false }
            },
            {
                path: 'attr',
                component: (resolve) => require(['/src/views/maximo_v2/maxattr/index'], resolve),
                name: 'MaxAttrList',
                meta: { title: '字段查询', icon: 'tickets', noCache: false }
            },
            {
                path: 'attrcfg',
                component: (resolve) => require(['/src/views/maximo_v2/maxattrcfg/index'], resolve),
                name: 'MaxAttrCfgList',
                meta: { title: '字段查询(cfg)', icon: 'tickets', noCache: false }
            },
            {
                path: 'querydb',
                component: (resolve) => require(['/src/views/maximo/querydb/querydb'], resolve),
                name: 'QueryDb',
                meta: { title: '数据库搜索', icon: 'search', noCache: false }
            },
            {
                path: 'relationship',
                component: (resolve) => require(['/src/views/maximo/relationship/index'], resolve),
                name: 'MaxRelationship',
                meta: { title: '关系查询', icon: 'link', noCache: false }
            },
            {
                path: 'domainV2',
                component: (resolve) => require(['/src/views/maximo_v2/maxdomain/index'], resolve),
                name: 'DomainV2Query',
                meta: { title: '域查询', icon: 'link', noCache: false }
            },
            {
                path: 'maxprop',
                component: (resolve) => require(['/src/views/maximo/maxprop/index'], resolve),
                name: 'MaxPropQuery',
                meta: { title: '属性查询', icon: 'link', noCache: false }
            },
            {
                path: 'condition',
                component: (resolve) => require(['/src/views/maximo/condition/index'], resolve),
                name: 'ConditionList',
                meta: { title: '条件表达式', icon: 'link', noCache: false }
            },
            {
                path: 'conditionDebug',
                component: (resolve) => require(['/src/views/maximo/condition/debug'], resolve),
                name: 'ConditionDebug',
                meta: { title: '条件表达式调试', icon: 'edit', noCache: false }
            },
            {
                path: 'maxintobject',
                component: (resolve) => require(['/src/views/maximo/maxintobject/index'], resolve),
                name: 'MaxIntObject',
                meta: { title: '对象结构', icon: 'link', noCache: false }
            },
            {
                path: 'maxapps',
                component: (resolve) => require(['/src/views/maximo/maxapps/index'], resolve),
                name: 'MaxApps',
                meta: { title: '应用查询', icon: 'document', noCache: false }
            },
            {
                path: 'maxappxml',
                component: (resolve) => require(['/src/views/maximo/maxappxml/index'], resolve),
                name: 'MaxAppXml',
                meta: { title: '应用XML', icon: 'document', noCache: false }
            },
            {
                path: 'maxappxmlaudit',
                component: (resolve) => require(['/src/views/maximo/maxappxml/audit'], resolve),
                name: 'MaxAppXmlAudit',
                meta: { title: '应用XML审计记录', icon: 'log', noCache: false }
            },
            {
                path: 'ifacelog',
                component: (resolve) => require(['/src/views/maximo/ifacelog/index'], resolve),
                name: 'IfaceLog',
                meta: { title: 'IFACE日志', icon: 'log', noCache: false }
            },
            {
                path: 'db2lock',
                component: (resolve) => require(['/src/views/maximo/db2lock/index'], resolve),
                name: 'Db2Lock',
                meta: { title: 'DB2锁表', icon: 'lock', noCache: false }
            },
            {
                path: 'dbconnpool',
                component: (resolve) => require(['/src/views/maximo/dbconnpool/index'], resolve),
                name: 'DbConnPool',
                meta: { title: '数据库连接池', icon: 'server', noCache: false }
            },
            {
                path: 'tablestats',
                component: (resolve) => require(['/src/views/maximo/tablestats/index'], resolve),
                name: 'TableStats',
                meta: { title: '表数据统计', icon: 'data-analysis', noCache: false }
            }
        ]
    },
    {
        path: '/maxobject-detail',
        component: Layout,
        hidden: true,
        children: [
            {
                path: 'index/:objectname',
                component: (resolve) => require(['/src/views/maximo_v2/maxobject/MaxObjectDetail'], resolve),
                name: 'MaxObjectDetail',
                meta: { title: '对象详情', activeMenu: '/maxobject', noCache: false }
            }
        ]
    },
    {
        path: '/sysconfig',
        name: "sysconfig",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "系统配置",
            "icon": "system",
            "noCache": false
        },
        children: [
            {
                path: 'platform',
                component: ParentView,
                name: 'PlatformConfig',
                redirect: 'noRedirect',
                alwaysShow: true,
                meta: { title: '平台配置', icon: 'tool', noCache: false },
                children: [
                    {
                        path: 'wfdesign',
                        component: (resolve) => require(['/src/views/maximo/wfdesign/index'], resolve),
                        name: 'WfDesign',
                        meta: { title: '工作流设计', icon: 'tree-table', noCache: false }
                    },
                    {
                        path: 'maxrole',
                        component: (resolve) => require(['/src/views/maximo/maxrole/index'], resolve),
                        name: 'MaxRole',
                        meta: { title: '角色管理', icon: 'peoples', noCache: false }
                    },
                    {
                        path: 'maxaction',
                        component: (resolve) => require(['/src/views/maximo/maxaction/index'], resolve),
                        name: 'MaxAction',
                        meta: { title: '操作管理', icon: 'button', noCache: false }
                    },
                    {
                        path: 'maxvars',
                        component: (resolve) => require(['/src/views/maximo_v2/maxvars/index'], resolve),
                        name: 'MaxVars',
                        meta: { title: '变量管理', icon: 'form', noCache: false }
                    }
                ]
            }
        ]
    },
    {
        path: '/wfdesign-detail',
        component: Layout,
        hidden: true,
        children: [
            {
                path: 'index/:processName/:processRev',
                component: (resolve) => require(['/src/views/maximo/wfdesign/detail'], resolve),
                name: 'WfDesignDetail',
                meta: { title: '工作流详情', activeMenu: '/sysconfig/platform/wfdesign', noCache: false }
            }
        ]
    },
    {
        path: '/inventory',
        name: "inventory",
        component: Layout,
        hidden: false,
        redirect: "noRedirect",
        alwaysShow: true,
        meta: {
            "title": "库存管理",
            "icon": "shopping",
            "noCache": false
        },
        children: [
            {
                path: 'wpmaterialstock',
                component: (resolve) => require(['/src/views/maximo/wpmaterialstock/index'], resolve),
                name: 'WpMaterialStock',
                meta: { title: '工单库存余量分析', icon: 'list', noCache: false }
            }
        ]
    },
    {
        path: '/tools',
        name: 'tools',
        component: Layout,
        hidden: false,
        redirect: 'noRedirect',
        alwaysShow: true,
        meta: {
            title: '通用工具',
            icon: 'skill',
            noCache: false
        },
        children: [
            {
                path: 'excelimport',
                component: (resolve) => require(['/src/views/common/excelimport/ExcelImportConfig'], resolve),
                name: 'ExcelImportConfig',
                meta: { title: 'Excel导入', icon: 'excel', noCache: false }
            },
            {
                path: 'jsonpreview',
                component: (resolve) => require(['/src/views/common/excelimport/ExcelPreview'], resolve),
                name: 'JsonPreview',
                meta: { title: 'JSON预览', icon: 'clipboard', noCache: false }
            },
            {
                path: 'dataformat',
                component: (resolve) => require(['/src/views/common/dataformat/index'], resolve),
                name: 'DataFormat',
                meta: { title: '数据处理', icon: 'edit', noCache: false }
            },
            {
                path: 'apicaller',
                component: (resolve) => require(['/src/views/common/apicaller/ApiCaller'], resolve),
                name: 'ApiCaller',
                meta: { title: 'API调用', icon: 'link', noCache: false }
            },
            {
                path: 'pubfile',
                component: (resolve) => require(['/src/views/common/pubfile/index'], resolve),
                name: 'PublicFile',
                meta: { title: '公开文件管理', icon: 'image', noCache: false }
            }
        ]
    },
    {
        path: '/mlmaint',
        name: 'MlMaintain',
        component: Layout,
        hidden: false,
        redirect: 'noRedirect',
        alwaysShow: true,
        meta: {
            title: '多语言维护',
            icon: 'international',
            noCache: false
        },
        children: [
            {
                path: 'appxml',
                component: (resolve) => require(['/src/views/maximo/maxapps/labels'], resolve),
                name: 'MaxAppLabels',
                meta: { title: '应用XML多语言', icon: 'document', noCache: false }
            },
            {
                path: 'maxapps',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/maxapps'], resolve),
                name: 'MaxAppsMlMaintain',
                meta: { title: 'MAXAPPS 多语言', icon: 'document', noCache: false }
            },
            {
                path: 'modules',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/modules'], resolve),
                name: 'MaxModulesMlMaintain',
                meta: { title: 'MAXMODULES 多语言', icon: 'document', noCache: false }
            },
            {
                path: 'menu',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/menu'], resolve),
                name: 'MaxMenuMlMaintain',
                meta: { title: 'MAXMENU 多语言', icon: 'document', noCache: false }
            },
            {
                path: 'sigoption',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/sigoption'], resolve),
                name: 'SigOptionMlMaintain',
                meta: { title: 'SIGOPTION 多语言', icon: 'document', noCache: false }
            },
            {
                path: 'maxobjectcfg',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/maxobjectcfg'], resolve),
                name: 'MaxObjectCfgMlMaintain',
                meta: { title: 'MAXOBJECTCFG 多语言', icon: 'document', noCache: false }
            },
            {
                path: 'maxattributecfg',
                component: (resolve) => require(['/src/views/maximo_v2/mlmaint/maxattributecfg'], resolve),
                name: 'MaxAttributeCfgMlMaintain',
                meta: { title: 'MAXATTRIBUTECFG 多语言', icon: 'document', noCache: false }
            }
        ]
    },
    {
        path: '/multilingual',
        name: 'MultilingualExcel',
        component: Layout,
        hidden: false,
        redirect: 'noRedirect',
        alwaysShow: true,
        meta: {
            title: '多语言Excel维护',
            icon: 'language',
            noCache: false
        },
        children: [
            {
                path: 'messageimport',
                component: (resolve) => require(['/src/views/maximo/messageimport/index'], resolve),
                name: 'MessageImport',
                meta: { title: '多语言消息excel导入', icon: 'excel', noCache: false }
            },
            {
                path: 'attributeimport',
                component: (resolve) => require(['/src/views/maximo/messageimport/index'], resolve),
                name: 'AttributeImport',
                props: { attribute: true },
                meta: { title: '表结构多语言 Excel 导入', icon: 'excel', noCache: false }
            },
            ...[
                { target: 'domain', name: 'DomainTranslationImport', sheet: 'ALN 域', table: 'ALNDOMAIN', field: 'DESCRIPTION' },
                { target: 'synonym', name: 'SynonymDomainTranslationImport', sheet: '同义词域', table: 'SYNONYMDOMAIN', field: 'DESCRIPTION' },
                { target: 'app', name: 'AppNameTranslationImport', sheet: '应用名', table: 'MAXAPPS', field: 'DESCRIPTION' },
                { target: 'module', name: 'ModuleTranslationImport', sheet: '模块', table: 'MAXMODULES', field: 'DESCRIPTION' },
                { target: 'menu', name: 'AppMenuTranslationImport', sheet: '应用菜单', table: 'MAXMENU', field: 'HEADERDESCRIPTION' },
                { target: 'sigoption', name: 'SigOptionTranslationImport', sheet: '签名选项', table: 'SIGOPTION', field: 'DESCRIPTION' }
            ].map(translation => ({
                path: translation.target + 'import',
                component: (resolve) => require(['/src/views/maximo/messageimport/index'], resolve),
                name: translation.name,
                props: { translation },
                meta: { title: translation.sheet + '多语言 Excel 导入', icon: 'excel', noCache: false }
            }))
        ]
    },
]

export default new Router({
    mode: 'history', // 去掉url中的#
    scrollBehavior: () => ({ y: 0 }),
    routes: constantRoutes
})
