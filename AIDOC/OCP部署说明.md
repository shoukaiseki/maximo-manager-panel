# Maximo Management Panel — OCP 部署说明

## 1. 概述

本文档说明如何在 Red Hat OpenShift Container Platform（OCP）上部署 **Maximo Management Panel**（Vue 2 + Element UI 前端 + Solon / Java 17 后端的 Maximo 运维面板，用于对象结构浏览、菜单管理、自动化脚本诊断、实时日志监控等场景）。

容器镜像内置以下组件，由 supervisord 统一托管：

| 组件 | 说明 |
|------|------|
| nginx | 前端静态资源与 `/solonapi` 反向代理，监听 80 |
| Solon 后端 | Java 17 + Solon，监听 8081 |
| MySQL | 面板本地数据存储 |
| 运维工具 | vim、bash-completion、curl 等，便于容器内排障 |

部署使用的容器镜像已就绪，直接引用 3.1 的镜像地址即可；命名空间、集群域名、节点 IP 等按实际环境替换，资源命名规则见 1.1。

### 1.1 命名约定

文档中的命令与 YAML 统一采用下表命名（以 dev 环境为准），部署到其他环境时整体替换前缀即可。

| 对象 | 名称 | 说明 |
|------|------|------|
| 命名空间 | `mas-dev-manage` | dev 环境与 Maximo 同命名空间；独立项目场景可自建后整体替换 |
| Deployment / Service | `dev-sksmas-tool` | 应用对象，Pod 名形如 `dev-sksmas-tool-7f8b5c498c-2bwrp` |
| Pod 标签 | `app=dev-sksmas-tool` | Deployment selector、Service selector、NetworkPolicy podSelector 三处必须一致 |
| 容器名 | `panel` | `oc logs` / `oc exec` / `oc rsync` 都要带 `-c panel` |
| Route | `dev-sksmas-tool-route` | host `dev-sksmas-tool-mas-dev-manage.apps.<集群域名>`，edge 终止；另有仅作兼容保留的旧 Route `dev-panel-route` |
| ServiceAccount | `dev-panel-sa` | 绑定 anyuid SCC |
| PVC（面板数据） | `dev-panel-data` | 10Gi RWO `lvms-vg1`，容器内挂 `/var/lib/mysql` |
| ConfigMap（nginx 模板） | `dev-panel-nginx-tpl` | 挂 `/etc/nginx/templates`，由 entrypoint 渲染成 `conf.d/default.conf` |
| Secret（应用配置） | `dev-panel-secret` | DB2 口令、MySQL 口令、`SOLON_API_KEY` |

命名规则：

- 应用对象（Deployment、Service、Route、Pod 标签）用 `<环境>-sksmas-tool` 形态；24 段 test 环境对应 `test-panel`，27 段 prod 对应 `prod-sksmas-tool`（PVC `prod-main-pvc-sksmas-tool`）。
- 存储、配置与 ServiceAccount 沿用早期 `dev-panel-*` 前缀，改名等于动 PVC——**PVC 换名会新建卷，MySQL 数据需要重新初始化**，所以这几类对象刻意保持原样。
- 容器名固定 `panel`，与镜像内 nginx / Solon / MySQL 的 supervisord 进程组对应。

## 2. 前置条件

- OCP 集群（示例基于 OCP 4.x，已配置默认 IngressController / Router）
- `oc` CLI 已登录目标集群
- 可用的容器镜像：阿里云 ACR 公开镜像（地址见 3.1），集群节点可访问公网即可直接拉取
- 若集群无法访问公网，需先将镜像搬运至企业内部私有仓库（见 3.2）

## 3. 镜像准备

### 3.1 已就绪的镜像地址

部署直接引用以下镜像地址（已推送至阿里云 ACR，公网可拉取即用）：

```
crpi-k3zustt1jsdfcw7c.cn-hangzhou.personal.cr.aliyuncs.com/shoukaiseki/jdk17_nginx_mysql:latest
```

集群节点能访问公网即可直接拉取，无需额外配置 Secret；4.4 的 Deployment YAML 中 `image` 已直接使用该地址。

### 3.2 私有镜像仓库场景（可选）

若集群无法访问公网、或镜像需经企业内部私有库拉取，先在本地从阿里云拉取镜像，再推送至私有库：

```bash
# 1) 从阿里云拉取公开镜像
docker pull crpi-k3zustt1jsdfcw7c.cn-hangzhou.personal.cr.aliyuncs.com/shoukaiseki/jdk17_nginx_mysql:latest

# 2) 打上私有库标签（<私有库地址> 按实际替换，例如 registry.example.com:5000/mas/jdk17_nginx_mysql:latest）
docker tag crpi-k3zustt1jsdfcw7c.cn-hangzhou.personal.cr.aliyuncs.com/shoukaiseki/jdk17_nginx_mysql:latest <私有库地址>/jdk17_nginx_mysql:latest

# 3) 推送至私有库
docker push <私有库地址>/jdk17_nginx_mysql:latest
```

> 私有库场景下：4.4 部署 YAML 的 `image` 改为私有库地址，并按 4.3 创建 ImagePullSecret。

## 4. OCP 部署

### 4.1 进入命名空间

dev 环境与 Maximo 同处 `mas-dev-manage`，直接切过去即可；若是独立集群或独立项目，先 `oc new-project <项目名>`，再把下文所有 `mas-dev-manage` 替换成该项目名。

```bash
oc project mas-dev-manage
```

### 4.2 创建 ServiceAccount 并绑定 anyuid SCC

面板容器以 root 启动 supervisord，需要授予 `anyuid` SCC：

```bash
oc create sa dev-panel-sa -n mas-dev-manage
oc adm policy add-scc-to-user anyuid -z dev-panel-sa -n mas-dev-manage
```

> 未绑 anyuid 时，容器内 entrypoint 写 `/etc/nginx/conf.d` 会 `Permission denied`，Pod 反复重启。补绑后 `oc rollout restart` 即可。

### 4.3 创建 ImagePullSecret（仅私有仓库需要）

> 使用 3.1 的公开镜像时**无需**创建 Secret；仅当镜像存放在企业私有库时才需要，将 `--docker-server` 指向私有库地址：

```bash
oc create secret docker-registry acr-secret \
  --docker-server=<私有库地址> \
  --docker-username=<私有库账号> \
  --docker-password=<私有库访问凭证> \
  -n mas-dev-manage

oc patch serviceaccount dev-panel-sa -n mas-dev-manage \
  -p '{"imagePullSecrets": [{"name": "acr-secret"}]}'
```

### 4.4 部署 Deployment

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: dev-sksmas-tool
  namespace: mas-dev-manage
  labels:
    app: dev-sksmas-tool
spec:
  replicas: 1
  selector:
    matchLabels:
      app: dev-sksmas-tool
  template:
    metadata:
      labels:
        app: dev-sksmas-tool
    spec:
      serviceAccountName: dev-panel-sa
      containers:
        - name: panel
          image: crpi-k3zustt1jsdfcw7c.cn-hangzhou.personal.cr.aliyuncs.com/shoukaiseki/jdk17_nginx_mysql:latest
          ports:
            - name: http
              containerPort: 80
          volumeMounts:
            # 面板 MySQL 数据目录；首次启动会自动初始化表结构
            - name: data
              mountPath: /var/lib/mysql
            # nginx 模板由 ConfigMap 提供，entrypoint 用 envsubst 渲染到 conf.d/default.conf
            - name: nginx-tpl
              mountPath: /etc/nginx/templates
              readOnly: true
          # 按需开启存活/就绪探针
          # readinessProbe:
          #   httpGet:
          #     path: /
          #     port: 80
          #   initialDelaySeconds: 10
          #   periodSeconds: 10
      volumes:
        - name: data
          # 若使用 ReadWriteOnce(RWO) 的共享 PVC，请配合 podAffinity 固定到 PVC 所在节点，
          # 避免跨节点挂载产生 Multi-Attach 错误，详见 6.2
          persistentVolumeClaim:
            claimName: dev-panel-data
        - name: nginx-tpl
          configMap:
            name: dev-panel-nginx-tpl
```

> 如需在启动前初始化共享目录，可另加 initContainer；不需要共享存储时，删掉 `volumeMounts` / `volumes` 即可。
>
> 改 `default.conf` 不要直接进容器改——容器内 `/etc/nginx/conf.d` 每次启动都由模板重新生成，改 ConfigMap `dev-panel-nginx-tpl` 后 `oc rollout restart` 才生效。

### 4.5 创建 Service

```bash
oc create service clusterip dev-sksmas-tool \
  --tcp=80:80 \
  -n mas-dev-manage
```

或使用 YAML：

```yaml
apiVersion: v1
kind: Service
metadata:
  name: dev-sksmas-tool
  namespace: mas-dev-manage
spec:
  selector:
    app: dev-sksmas-tool
  ports:
    - name: http
      port: 80
      targetPort: 80
  type: ClusterIP
```

### 4.6 创建 Route（edge 终止）

```bash
oc create route edge dev-sksmas-tool-route \
  --service=dev-sksmas-tool \
  --port=http \
  -n mas-dev-manage
```

创建后查看访问地址：

```bash
oc get route dev-sksmas-tool-route -n mas-dev-manage
# NAME                    HOST/PORT                                                      ...
# dev-sksmas-tool-route   dev-sksmas-tool-mas-dev-manage.apps.<集群域名>
```

### 4.7 NetworkPolicy 放行入口流量（关键）

如果项目内存在 **默认拒绝全部流量** 的 NetworkPolicy（例如项目其他组件带有的 deny-all 策略），Router 转发到 Pod 的流量会被拦截，访问会出现 `Application is not available`（503）。

> 注意：OCP Router 为 **hostNetwork** 部署，源 IP 是节点 IP 而非 Pod IP。仅用 `kubernetes.io/metadata.name: openshift-ingress` 的 namespaceSelector，在 Router 与 Pod 跨节点场景下可能匹配不到流量，需使用 OpenShift 官方 `network.openshift.io/policy-group: ingress` 标签，或使用 Router 节点 IP 的 ipBlock 兜底。

```yaml
apiVersion: networking.k8s.io/v1
kind: NetworkPolicy
metadata:
  name: allow-from-ingress-to-sksmas-tool
  namespace: mas-dev-manage
spec:
  podSelector:
    matchLabels:
      app: dev-sksmas-tool
  policyTypes:
    - Ingress
  ingress:
    - from:
        - namespaceSelector:
            matchLabels:
              network.openshift.io/policy-group: ingress
      ports:
        - port: 80
          protocol: TCP
    # 兜底：放行 Router 所在节点 IP（按实际节点 IP 替换，多副本时需列出所有节点）
    - from:
        - ipBlock:
            cidr: <Router节点IP>/32
      ports:
        - port: 80
          protocol: TCP
```

应用：

```bash
oc apply -f allow-ingress.yaml
```

> 面板还需要访问 DB2 与外部接口，若命名空间有 egress deny-all，另建一条 egress 策略（dev 环境为 `dev-sksmas-tool-egress`）。

## 5. 访问验证

```bash
# 1) 检查 Pod 就绪
oc get pods -n mas-dev-manage -l app=dev-sksmas-tool -o wide

# 2) 集群内通过 Service 访问（应返回 200）
oc exec -n mas-dev-manage deploy/dev-sksmas-tool -c panel -- \
  curl -s -o /dev/null -w '%{http_code}\n' \
  http://dev-sksmas-tool.mas-dev-manage.svc:80/

# 3) 通过 Router 侧验证（模拟外部访问链路，应返回 200）
oc exec -n openshift-ingress deploy/router-default -- \
  curl -s -o /dev/null -w '%{http_code}\n' \
  -H 'Host: dev-sksmas-tool-mas-dev-manage.apps.<集群域名>' \
  http://<Pod IP>:80/

# 4) 浏览器访问 Route 地址
open https://dev-sksmas-tool-mas-dev-manage.apps.<集群域名>
```

## 6. 常见问题排查

### 6.1 访问出现 "Application is not available"

页面来自 Router 的 503 默认页，说明 Route/Service/Pod 通常正常，但 **Router 到后端 Pod 的流量被拦截**。

排查顺序：

```bash
# 看 Pod/Service/Endpoints 是否都有
oc get pods,svc,endpoints -n mas-dev-manage -l app=dev-sksmas-tool

# 看项目内是否默认拒绝全部流量的 NetworkPolicy
oc get networkpolicy -n mas-dev-manage

# 从 Router 侧测试到 Pod 的连通性（对比同/跨节点）
oc exec -n openshift-ingress deploy/router-default -- \
  curl -s -o /dev/null -w '%{http_code}\n' --max-time 5 http://<Pod IP>:80/
```

- 若返回 `000`（超时）且 Pod 本身正常：按 4.7 补 NetworkPolicy。
- 跨节点仍不通时，优先使用 `network.openshift.io/policy-group: ingress` 标签 + Router 节点 IP `ipBlock`。

### 6.2 Pod 卡在 Init:0/1，事件报 Multi-Attach error

现象：事件提示 `Multi-Attach error for volume "pvc-xxx" ... Volume is already used by pod(s) ...`

原因：共享 PVC 为 ReadWriteOnce（RWO），同一时间只能被一个节点挂载；新 Pod 与已占用 PVC 的 Pod 调度到不同节点时挂载失败。

解决：

1. 确认 PVC 的 accessModes 为 RWO；
2. 给 Deployment 增加 podAffinity，让新 Pod 与占用 PVC 的 Pod 落在同一节点：

```yaml
spec:
  template:
    spec:
      affinity:
        podAffinity:
          requiredDuringSchedulingIgnoredDuringExecution:
            - labelSelector:
                matchLabels:
                  # 换成实际占用共享 PVC 的 Pod 标签
                  app: <占用共享卷的应用名>
              topologyKey: kubernetes.io/hostname
```

### 6.3 容器内无 vim / Tab 补全

- 构建镜像时安装 vim 与 bash-completion；
- Docker Desktop / OCP 交互终端默认可能使用 `/bin/sh`（dash），无补全；
- 建议在镜像中执行 `ln -sf /bin/bash /bin/sh`，并通过 `ENV ENV=/etc/bash_completion.env` 使 bash-completion 在交互式 sh 会话中自动加载。

## 7. 附录：常用命令

```bash
# 查看部署状态与事件
oc get deploy,rs,pods -n mas-dev-manage -l app=dev-sksmas-tool
oc get events -n mas-dev-manage --sort-by=.lastTimestamp | tail -20

# 查看日志
oc logs deploy/dev-sksmas-tool -c panel -n mas-dev-manage

# 进入容器
oc exec -it deploy/dev-sksmas-tool -c panel -n mas-dev-manage -- /bin/bash

# 滚动更新
oc rollout restart deploy/dev-sksmas-tool -n mas-dev-manage

# 回滚
oc rollout undo deploy/dev-sksmas-tool -n mas-dev-manage

# 删除应用对象（PVC dev-panel-data 与 Secret、ConfigMap 需单独处理，删 PVC 会丢 MySQL 数据）
oc delete deploy,svc,route -l app=dev-sksmas-tool -n mas-dev-manage
```

## 修改代码后更新到ocp
```cmd
rem 1) 查看 dev Pod 名称，复制输出中的 Pod 名，替换下面命令里的 <POD>
set OCP_NAMESPACE=mas-dev-manage
oc get pod -n %OCP_NAMESPACE% -l app=dev-sksmas-tool

rem 根据查询的pod名称,设置实际的值（Pod 名随每次重建变化）
set OCP_PODNAME=dev-sksmas-tool-7f8b5c498c-2bwrp

rem 2) 上传前端产物 dist-masdev（--mode masdev 构建）-> 容器内 /usr/share/nginx/html
oc rsync .\dist-masdev\ %OCP_PODNAME%:/usr/share/nginx/html/ -n %OCP_NAMESPACE% -c panel

rem 3) 上传后端产物 app -> 容器内 /app
oc rsync .\server\target\lib\ %OCP_PODNAME%:/app/lib/ -n %OCP_NAMESPACE% -c panel
oc cp .\server\target\classes\app.yml %OCP_PODNAME%:/app/config/app-dev.yml -n %OCP_NAMESPACE% -c panel
oc cp .\server\target\solon-server-1.0.0.jar %OCP_PODNAME%:/app/solon-server-1.0.0.jar -n %OCP_NAMESPACE% -c panel

rem 4) 重建 Pod，让 entrypoint 重新渲染 nginx 配置、后端找到 jar 启动
oc delete pod %OCP_PODNAME% -n %OCP_NAMESPACE%
```