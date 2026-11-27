# 智约实验室开发约定

- Paper「Vibrant mountain」的 1440 × 900 画板是 UI 的依据。改界面先核对对应画板的布局、颜色、边距、文字、控件和弹层，完成后用同尺寸浏览器复核。保持学生端顶栏和管理端侧栏的结构。
- 前端使用 pnpm、Vue 3、JavaScript、Vue Router、Vuex、Axios 和 Ant Design Vue。按钮、输入框、表单、搜索、选择、日期、分页、标签、表格、卡片、抽屉和弹窗使用 Ant Design Vue 组件，用主题和少量 CSS 对齐 Paper。
- 以学生能顺着代码读懂为准。页面用 ref、computed、v-model、v-model.number、v-if、v-for 和 @click。查询、校验、提交和结果处理留在对应业务组件。采用清楚的变量名和简单的判断，避免为了几行代码拆小函数、通用页面生成器和多层封装。
- 按业务页面拆分组件。导航、分页等明确复用的区域共用组件，新增和编辑共享同一张业务表单。
- 用 children 定义学生端、管理端二级路由，router.push 跳转，beforeEach 判断身份。Vuex 集中保存登录状态，示范 state、getters、mutations、actions、commit 和 dispatch。
- Axios 请求直接读取 response.data，表单提交使用 axios.post。后端使用 Spring Boot、MySQL、MyBatis，按业务写接口与 SQL。涉及权限、预约可用性和状态变更时由服务端校验。
- 已有 CodeGraph 索引时优先用 CodeGraph 阅读代码。运行 transitions-agent 修复前先取得用户选择。

## 实现原则

1. 删掉已淘汰的实现。当前项目采用单一实现，避免兼容层、迁移脚本和备用回退路径。
2. 选择能满足当前需求的最简单实现。新抽象和配置要解决已有问题。
3. 先跑通一条浏览器到数据库的完整流程，再逐步增加功能。以当前需求决定是否拆分已有代码。
4. 按页面和业务分模块。公共组件只承担清晰的重复职责，服务端按接口、业务规则和 SQL 划分职责。
5. 优先使用成熟且持续维护的库。项目里的依赖能实现的控件或能力直接复用。
6. 新增依赖或自写功能前，先核对项目已有依赖和组件文档。
7. 关键规则采用可持续使用的正式实现，尤其是登录权限、预约冲突和数据持久化。
8. 先参考 Ant Design Vue 的官方示例和成熟做法。遇到不熟悉的用法先联网查官方文档，再动手。

- 通用控件使用 Ant Design Vue。补充实验室分类图标时使用 Lucide，品牌标志沿用网站同一份资源。

## 小组分工

`src/views/` 依业务分成九个模块：auth、home、labs、bookings、review、lab-management、equipment、notices、stats。对应页面、后端入口和组员分工见 README。路由、Vuex、Axios 和复用组件由各模块共用。全局 AI 智能助手是独立模块：前端在 `src/components/AiAssistant/` 与 `src/views/ai-settings/`，后端在 `cn.edu.lab.ai` 包，工具调用复用现有业务方法。
