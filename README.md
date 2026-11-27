# 智约实验室

校园实验室预约课程项目，界面依据 Paper「Vibrant mountain」的 1440 × 900 画板。学生和教师共用预约端，管理员使用独立的管理端。

## 启动

需要 Node.js 20.19+ 或 22.12+、pnpm 10、JDK 17+。数据库可用 Docker Compose 启动，端口为 3307，后端端口为 8080。

```powershell
docker compose up -d --wait
./backend/mvnw.cmd -f backend/pom.xml spring-boot:run
```

macOS 或 Linux 在相同命令中使用 `./backend/mvnw`。另开终端启动前端。

```powershell
pnpm install
pnpm dev
```

打开 http://localhost:5173。Spring Boot 首次启动会创建数据表并载入课程演示数据。使用已有 MySQL 时，先创建数据库，再在运行后端的终端设置 `DB_URL`、`DB_USER` 和 `DB_PASSWORD`。

## 本地演示账号

下表账号仅用于本地初始化的演示数据库。

| 登录身份 | 账号 | 密码 |
| --- | --- | --- |
| 学生 | `demo-student` | `LocalDemo2026Q7` |
| 教师 | `demo-teacher` | `LocalDemo2026Q7` |
| 管理员 | `demo-admin` | `LocalDemo2026Q7` |

## 九个小组模块

每行对应一名组员。前端都从 `src/views/` 下对应目录进入，后端入口位于 `backend/src/main/java/cn/edu/lab/`。

| 组员 | 模块 | 前端目录 | 负责内容 | 后端入口 |
| --- | --- | --- | --- | --- |
| 1 | 账号与身份 | `auth/` | 学生与教师注册、三种身份登录、记住登录 | `AuthController.java` |
| 2 | 首页与查找空闲 | `home/` | 今日空闲、查询条件、公告摘要、下次预约、常用实验室 | 复用实验室、预约、公告查询接口 |
| 3 | 实验室浏览 | `labs/` | 分类、搜索与筛选、实验室详情、设备与近期空闲 | `CatalogController.java` |
| 4 | 我的预约 | `bookings/` | 选日期时段、填写资料、提交、记录、详情、取消 | `BookingController.java`、`BookingService.java` |
| 5 | 预约审核 | `review/` | 审核筛选、详情、通过和填写驳回原因 | `ReviewController.java` |
| 6 | 实验室管理 | `lab-management/` | 新增、编辑、上传图片和删除实验室 | `LabAdminController.java` |
| 7 | 设备管理 | `equipment/` | 搜索和筛选、新增与编辑、数量和维护状态 | `EquipmentController.java` |
| 8 | 公告 | `notices/` | 用户阅读公告，管理员编辑、保存草稿、发布和撤回 | `NoticeController.java` |
| 9 | 数据统计 | `stats/` | 日期范围、统计卡片、预约趋势、使用率 | `StatsController.java` |

路由、Vuex、Axios、导航、状态标签和分页是共用代码。日常功能修改从各自模块目录入手。

## 阅读代码

- `src/router.js` 定义预约端和管理端的二级路由。进入页面前，`beforeEach` 读取登录会话并检查角色。
- `src/store.js` 管理用户信息。登录页用 `dispatch` 调用登录 action，退出登录用 `commit` 更新 state。
- `src/views/bookings/BookingForm.vue` 从组件的 `ref` 和 `v-model:value.number` 开始，依次展示选择日期、填写人数、`axios.post` 以及读取 `response.data`。
- `backend/src/main/java/cn/edu/lab/` 内的 Controller 处理 HTTP 请求，Mapper 写 MyBatis SQL。预约人数、可用时段和状态流转由服务端检查，MySQL 唯一索引保证同一时段只能有一条有效预约。

`pnpm build` 构建前端（产物在 `dist/`），`./backend/mvnw.cmd -f backend/pom.xml clean package` 将前端和后端一起打包到 `backend/target/lab-booking-1.1.6.jar`。

## 实验室图片与代码格式

实验室列表和详情优先显示管理员上传的图片。没有上传图片时，网站按实验室类别配上照片，A-305 使用单独的机房照片。图片保存在项目里，来源和授权见[配图来源](public/lab-photos/CREDITS.md)。

在项目根目录运行以下命令。Prettier 会统一 Vue、JavaScript、CSS、Java、MySQL SQL 和项目配置的格式。

```powershell
pnpm format
pnpm format:check
```


## 后台用户管理

管理员登录后，从侧栏进入「用户管理」。页面支持按关键词、角色、启用状态查找账号，可新增账号、修改姓名和院系、变更角色、停用或启用账号。被预约或公告引用的账号可以停用，系统保留历史记录。未被引用的账号可删除。系统至少保留一位启用的管理员。

停用、重新启用及角色变更会使该账号此前的会话失效。MySQL 初始化脚本会为已有用户表补充启用状态和会话版本字段，旧账号默认保持启用。首次启动新版需要数据库账号具备 ALTER 权限。


本地发行版启动后，在 source 目录运行 python scripts/user-admin-smoke.py，输入本地管理员账号即可验证普通账号创建、启停、角色变更、会话失效和删除。脚本仅连接 127.0.0.1:8081，并删除它创建的测试账号。


## 1.1.0 功能与部署

管理侧栏包含设备分类与删除、用户账号、开放时段、实验项目、维修工单和耗材库存。学生与教师侧栏可提交并查看自己的报修。未开始且待审核的预约可以编辑。已取消、驳回或结束的记录可从个人列表移除，管理端继续保留预约和审批历史。重新审核需填写理由，并重新校验预约时段。

时段按实验室配置每周开放时间，可添加指定日期停开，并保护仍有效的预约。存量实验室未配置时沿用原来的时段规则。已删除的设备及从个人列表移除的预约保留业务关联，耗材归档保留出入库历史。实验项目及分类经管理员确认后删除记录，仍有关联项目的分类需先处理项目。审批历史记录处理人、状态、时间和说明。旧审批回填可用的结果与时间，旧版未保存处理人。耗材出入库以流水更新库存。

生产环境设置 SPRING_SQL_INIT_DATA_LOCATIONS=classpath:production-data.sql，启动只运行幂等结构迁移和审批台账回填。保留现有 MySQL 卷，升级前备份数据库和应用版本。


子路径 `/ma/` 的 Nginx 反向代理示例见 `deploy/nginx-ma.example.conf`。应用镜像仍运行在自身根路径，Nginx 移除请求前缀、替换 HTML base，并给会话 Cookie 限定 /ma/ 路径。宿主机仅在回环地址 127.0.0.1:18082 映射容器 8080。

## AI 智能助手

登录后每个页面右下角都有「AI 智能助手」长条，点击后从底部展开对话面板。学生和教师可以用自然语言查询实验室、空闲时段、设备和自己的预约，确认后由助手直接提交或取消预约；管理员只能查询。收起面板或切换页面时会话和输入框内容保持不变，刷新页面后从浏览器会话存储恢复。

| 部分 | 位置 | 说明 |
| --- | --- | --- |
| 悬浮组件 | `src/components/AiAssistant/` | 基于 Ant Design X Vue 的 Bubble.List、Sender、Welcome、Prompts、Actions、XStream 和 XMarkdown，状态放在 Vuex 的 `ai` 模块 |
| 接口层 | `src/components/AiAssistant/aiProvider.js` | 界面只调用 `streamChat`、`fetchStatus`、`clearSession`，换模型服务时保持事件约定即可 |
| 后台设置 | `src/views/ai-settings/` | 管理端侧栏「AI 助手设置」 |
| 后端模块 | `backend/src/main/java/cn/edu/lab/ai/` | Spring AI 2.1 + DeepSeek，SSE 流式输出，工具调用复用现有实验室和预约业务 |

### 设置 DeepSeek API Key

1. 在 https://platform.deepseek.com 创建 API Key。
2. 管理员登录后进入侧栏「AI 助手设置」，填写 API Key，点击「保存设置」，再点「测试连接」。
3. 默认模型为 `deepseek-flash`（DeepSeek 当前的 Flash 模型 V4.1-Flash），服务地址为 `https://api.deepseek.com`。模型名、温度、最大 Token 和思考模式都可以在同一页面修改，保存后下一次提问立即使用新配置，无需重启。

API Key 保存在 `ai_settings` 表，页面和接口只返回掩码。未配置 Key 或助手被关闭时，对话面板显示提示，聊天接口返回 `error` 事件。

### 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/ai/chat` | `{ sessionId, message, regenerate }`，返回 `text/event-stream`：`delta` 回复片段、`tool` 正在执行的查询、`error` 失败原因、`done` 结束 |
| GET | `/api/ai/status` | 是否启用、是否已配置 Key、当前模型 |
| DELETE | `/api/ai/sessions/{sessionId}` | 新建会话时清除旧会话记忆 |
| GET / PUT | `/api/admin/ai/settings` | 管理员读取和保存配置 |
| POST | `/api/admin/ai/settings/test` | 管理员测试连接 |

多轮会话记忆由 Spring AI Session JDBC 保存在 MySQL 的 `AI_SESSION`、`AI_SESSION_EVENT` 表，按「用户 + 会话」隔离，保留最近 10 轮并在 7 天后过期。预约人数、时段和状态仍由 `BookingService` 校验。

### Docker Compose 部署

在项目根目录运行下面的命令，会从源码构建后端和前端镜像，并启动 MySQL、Spring Boot 和 Nginx。

```bash
docker compose -f deploy/docker-compose.yml up -d --build
```

打开 http://localhost:8080。Nginx 托管前端并把 `/api` 转发给后端，AI 聊天接口关闭了代理缓冲以保证流式输出。端口和数据库密码可通过环境变量 `WEB_PORT`、`MYSQL_PASSWORD`、`MYSQL_ROOT_PASSWORD` 修改。

## 参与贡献

欢迎 Fork 后提交 Pull Request。操作见[提交代码](CONTRIBUTING.md)。
