# 更新日志

## 1.27.0 — 2026-11-30

### 后台返回首页与前台后台入口

- 管理后台左上角移除站点 Logo 与站名，改为「返回首页」整页链接，直接回到主题首页；侧边栏折叠时保留箭头按钮。
- 修复主题账号菜单的后台入口长期隐藏：`/apis/uc.api.halo.run/v1alpha1/users/-` 对管理员返回 `super-role` 角色信息，主题账号菜单会在“用户中心 / 通知中心”之后显示后台入口。
- 后台入口指向 `/admin`，文案沿用主题国际化键 `nav.console`：中文显示「后台管理」，英文显示「Console」；普通用户不显示该入口。
- 内置 Mochi 主题包的账号菜单同步更新，重新导入主题包或新部署均可生效。

## 1.26.0 — 2026-11-30

### 前台移除旧 Vue，Vue 收缩为纯后台

- 删除旧 Vue 前台全部页面：`Home`、`PostDetail`、`About`、`Notifications`、`Login`、`Register`、`ForgotPassword`、`ResetPassword`、`Profile`、`Setup`、`NotFound`。
- 删除公开前台组件 `NavBar`、`PostCard`、`Pagination`、`CommentSection`、`SiteMusic`，以及旧前台专属的 `covers.js`、`notices.js`、`utils/music.js`、9 张封面图和 `mochi.css`、`editorial.css`。
- `router.js` 只保留 `/admin/**` 管理后台路由；根路径与未知路径统一跳转 `/admin`，不再注册任何公开前台路由。
- 后台未登录守卫与 `api.js` 401 处理从 Vue Router 内部跳转改为整页跳转 `/login?redirect=...`，避免落回已删除的 Vue 登录页。
- 主题登录/自动登录成功后同步写入 `blog_token`、`blog_user` 本地会话，保证嵌入的后台能直接识别登录态；`/logout` 落地页清理同一份本地会话。
- 后端删除 `APP_PUBLIC_RENDERER` 开关与 `spaIndex()` 回退；`PublicThemeController` 始终接管公开前台，模板异常返回服务端错误页，不再返回 Vue `index.html`。
- `WebConfig` 只允许 `/admin` 及其子路径回退到 Vue；公开前台未知路径不再落到 Vue 空壳，`GlobalExceptionHandler` 将未匹配公开路径统一转为 404 HTML。
- 后台退出改为整页回到 `/login?logout` 并清理本地 token，避免退出后仍停留在后台仪表盘。
- 前端构建产物从全站 Vue 改为后台专用 bundle，旧公开页面 chunk 已从 `static/assets` 清除。

## 1.25.0 — 2026-11-30

### 前台全量 Thymeleaf 适配

- 新增登录、注册、找回密码、重置密码、通知中心、个人中心与初始化向导七套 Mochi 主题模板，全部通过 `layout.html` 复用头部、页脚、主题脚本与样式。
- 登录与注册接入真实接口：邮箱/旧用户名登录、HttpOnly Cookie、图形验证码、邮箱验证码倒计时、邀请码、审核开关、最短密码长度与 `redirect` 回跳。
- 找回密码与重置密码接入 `/api/auth/forgot-password`、`/api/auth/reset-password`；开发模式直接展示重置链接，重置页校验 `token` 与新密码确认。
- 通知中心由 `NotificationService.publicPage` 服务端分页渲染，支持全部/公告/系统/版本更新分类、关键词搜索、置顶、NEW 与空状态；页面同步 `blog_notice_seen`，已读后不再显示 NEW。
- 个人中心支持头像上传、昵称/简介保存、密码修改与收藏/喜欢列表；`/profile`、`/uc` 未登录 302 到登录页，`/logout` 清除 `blog_token` 后回到 `/login?logout`。
- 新增 `/setup` 主题初始化向导：管理员账号、H2/MySQL、Redis 可选配置，完成后引导登录；初始化状态由 `/api/setup/status` 判断。
- 修复作者页上下文缺少 `author.spec` 导致的模板渲染回退；`/authors/{name}` 现可正常输出头像、简介与文章列表。
- 顶部账户菜单新增“通知中心”；新增 `auth.css`、`auth-forms.js`、`profile.js`、`setup-forms.js`。
- 公开前台页面已全部由主题渲染；`/admin/**` 管理后台、REST API 与 `spa` 回退模式保持不变。

## 1.24.0 — 2026-11-30

### 主题内容模型与 Halo 兼容层

- 新增瞬间、相册、友链、独立页、分类、留言六类内容模型与后台「扩展内容」页；友链与留言支持审核，独立页支持选择 `page.html`、`page_home.html`、`page_message.html`、`page_about.html` 模板。
- 新增 `/moments`、`/photos`、`/links`、`/links/apply`、`/pages/{slug}`、`/page_home`、`/page_message`、`/archives/{year}`、`/archives/{year}/{month}` 等主题页面，并同步主题预览路由。
- 启动时自动创建「个人主页」与「留言板」独立页；默认导航加入瞬间、相册、友链。
- 新增 Halo 最小兼容层：文章、独立页、文章评论、留言墙、相册、点赞与当前用户接口，主题自带的 JS 可以直接读取数据。
- 主题上下文补齐真实瞬间、相册、友链、分类树、年/月归档、多分类文章与独立页；`HaloDialect` 新增 `#sets`、`#annotations`。
- 主题设置支持数组/对象 JSON 字段；菜单、独立页、用户、分类、标签选择器接入真实候选；新增搜索浮层与友链申请自动弹窗；文章评论支持登录后发表与回复。
- 修复相册页 `groups` 被友链分组覆盖的问题。

## 1.23.0 — 2026-11-30

### 服务端主题运行时

- 新增 Thymeleaf 主题运行时：从主题包 `templates/` 直接渲染 Halo 主题，不再只做 Vue 端视觉适配；Spring Boot 后台、Vue 管理端与现有 API 保持原样。
- 新增安全解压 `ThemePackageExtractor`：只允许 `templates/`、`i18n/`、`assets/`，拒绝路径穿越，限制单文件 20MB、总解压 64MB、4000 个条目，并要求 `templates/index.html`。
- 新增 `ThemeRuntimeService`、`ThemeMessageSource`、`HaloDialect`、`ThemeViewContextFactory`、`ThemeHtmlRewriter`、`ThemeAssetController`，支持 `halo:footer`、`halo:comment`、`#theme.assets`、`sec:authorize`、主题 i18n 与 Halo 形状的 `theme`/`site`/`post`/`menu` 上下文。
- 新增 `/theme-preview/{id}` 预览路由，覆盖首页、文章、归档、标签、分类、作者、搜索、关于与自定义页面；后台主题详情页加入「主题预览」入口。
- 新增 `PublicThemeController`：`APP_PUBLIC_RENDERER=theme` 时由服务端主题接管公开前台，渲染失败回退 Vue `index.html`；默认 `spa` 保持原行为。
- 内置 Mochi 改为 `theme-presets/theme-mochi/package.zip` 分发，启动时复制并解压；导入任意完整 Halo 主题 zip 均可预览、启用。
- 新增 CommonMark 服务端 Markdown 渲染与评论只读运行时（`/theme-runtime/comments.js`、`comments.css`）。
- 实测：Mochi 与 Halo theme-starter 最小主题均可在预览与公开前台渲染；文章、归档、标签、分类、搜索、关于页与主题静态资源返回正常。

## 1.8.0 — 2026-11-20

### 技术栈

- 后端升级到 Spring Boot 4.2.0（Spring Framework 7 / Hibernate 7 / Tomcat 11），保持 Java 17。
- 引入 MyBatis 4.1，用于后台互动通知的写入、列表与未读计数；原有 JPA 数据访问保持不变。
- 前端引入 Tailwind CSS 3.4（关闭 preflight，只提供工具类），与现有薄荷绿视觉基线共存。
- 登录、注册同时下发 HttpOnly Cookie，JWT 过滤器兼容 `Authorization` 头与 Cookie；刷新页面可直接恢复会话。

### 注册与账号

- 注册页移除用户名与昵称：邮箱即用户名，注册后昵称默认取邮箱前缀，可在个人中心修改。
- `users.username` 长度扩到 128，兼容长邮箱；MySQL 旧库启动时自动扩宽字段。
- 新增本地离线图形验证码：服务端生成算术题 SVG，5 分钟有效、一次性核销、最多 3 次尝试，不依赖第三方。
- 开启邮箱验证时，注册必须填写邮箱验证码；关闭时隐藏验证码输入框，注册只需邮箱、密码与图形验证码。
- 邮箱验证关闭时，找回密码接口与页面同步停用，提示携带账号凭证联系管理员；重新开启后恢复邮件重置。

### 邮件工作台

- SMTP 页不再展示主机、端口、账号、发件人等细节，只保留状态与“配置邮箱”按钮。
- 配置弹窗改为双栏工作台：左侧发信参数与 HTML 模板编辑，右侧 iframe 实时预览。
- 内置注册验证码、找回密码、测试邮件三套默认 HTML 模板，支持 `{{siteName}}`、`{{code}}`、`{{link}}` 等变量与一键恢复默认。
- 启用 SMTP 改为普通勾选框；弹窗内的修改使用草稿副本，只有点击“保存设置”才写入并生效。
- 测试邮件移入配置弹窗，“保存并发送测试”会先保存草稿再发送；邮件改为 HTML 发送。

### 互动通知

- 新增 `activity_notices` 表与 `/api/admin/activity-notices` 接口，区分点赞、收藏、评论、版本更新四种类型。
- 文章被点赞、收藏或收到评论时自动写入后台通知；评论待审核时会在内容中标注。
- 仪表盘移除“快捷入口”，新增“互动通知”卡片：未读计数、类型图标、时间、原文摘要、全部已读。
- 前台点赞/收藏/评论成功后给出明确提示，告知作者会收到通知。

### 版本更新

- 启动时读取当前 jar 版本，与 `lastNotifiedVersion` 比对；版本变化时自动创建公开 `UPDATE` 通知和后台互动通知，重启不会重复发布。
- 内置 `release-notes/1.8.0.md`，版本通知会附带更新摘要。

## 1.7.0 — 2026-11-20

### 站点更新

- 当前版本改为读取正在运行的 jar：优先 `META-INF/MANIFEST.MF` 的 `Implementation-Version`，其次 `build-info.properties` 与 `pom.properties`，不再被旧的 `APP_VERSION` 环境变量覆盖。手动替换 jar 并重启后会显示真实版本。
- 站点更新页右上角新增“本地升级”，弹窗选择并上传 `.jar`，显示文件大小、上传进度与校验结果；校验通过后只进入待安装区。
- “清除缓存”改为清理当前已下载的待安装包、staging 残留、下载任务记录与 Release 列表缓存；本地上传的待安装包保留，下载任务运行中拒绝清理。
- 更新成功启动后自动清理 `updates/backups/` 历史备份、staging 残留、`updater.jar` 和下载任务历史；GitHub 历史 Release 保留用于回档。
- 待安装区显示来源（本地上传 / GitHub 在线下载 / 回档下载），更新页显示“读取自 JAR manifest”等版本来源。

### 存储管理

- 本地存储根目录改为 jar 同级 `local-storage/`，自动创建 `images/`、`audio/`、`video/`、`documents/`、`archives/`、`other/` 分类文件夹；旧 `uploads/` 文件首次启动自动复制迁移。
- 新增 `stored_files` 元数据表，记录存储提供方、对象路径、原始文件名、分类、MIME、大小、访问地址、上传人 ID / 用户名 / 昵称与上传时间。
- 本地文件列表新增上传人、文件类型、分类、大小、上传 / 修改时间、访问地址与操作列；支持按文件名、上传人、类型 / 分类关键字搜索，以及分类、上传人筛选。
- 旧文章中的 `/uploads/<文件名>` 继续可访问，新文件使用 `/uploads/<分类>/<文件名>`。
- 存储页合并为单一“存储设置”，新增 WebDAV 与 OpenList：WebDAV 使用 Basic Auth，OpenList 只填站点根地址时自动补 `/dav`，默认公开直链为 `/d/<对象路径>`。
- 线上存储模式只显示连接配置与线上摘要，不显示本地文件列表、本地统计、分类文件夹和本地路径；本地文件接口同时拒绝线上模式访问。

### 验证

- 后端 `mvn -DskipTests package` 成功，前端 Vite 生产构建成功，`META-INF/MANIFEST.MF` 显示 `Implementation-Version: 1.7.0`。
- 用 `APP_VERSION=1.6.0` 启动 1.7.0 jar，`/api/system/version` 仍返回 `1.7.0`，来源 `jar-manifest`。
- 实测旧 `uploads/` 文件迁移到 `local-storage/images/`，旧 `/uploads/<文件名>` 与新分类地址均返回 200；上传后列表显示上传人 `deek`、类型“图片 · WEBP”，搜索 `legacy / avatar / WEBP / 图片 / deek` 与分类筛选均正确。
- 实测 WebDAV 与 OpenList（本地 WebDAV 服务）连接测试、分类目录创建、文件上传与公开地址拼接；线上模式本地列表接口返回“已隐藏”，页面不渲染本地内容。
- 实测本地上传进入待安装区，清除缓存保留本地上传包；伪造下载来源待安装包后，清除缓存返回 `removedPending=true` 并删除 staging。
- 用同代码、版本改为 1.7.1 的测试 jar 完成更新重启，启动日志显示自动清理 `backups=2, staged=1, updater=true`，`historyCleanedForSha` 写入状态文件，页面版本变为 1.7.1。

## 1.6.0 — 2026-11-20

### 站点更新

- 移除全部“在线更新”按钮、更新说明下的操作按钮与“查看 Release”入口，版本操作统一到右上角主按钮。
- 检查状态改为：无更新显示“暂无更新”，有更新显示“下载安装”；下载时按钮变为带进度填充的“下载 xx%”。
- 下载改为后端持久化任务，进度写入 `ota_download_tasks` 表；切换后台页面或刷新浏览器后继续显示原进度。
- 下载完成并通过 jar 校验后，主按钮变为“安装 vX”，点击后再备份、替换并重启。
- 新增“清理缓存”，清除 GitHub Releases 列表缓存并重新读取。
- 新增“代理前缀”设置并保存到数据库：留空直连，输入域名自动补全协议与末尾斜杠，默认推荐 `https://ghfast.top/`。
- 历史版本移除“在 GitHub 查看”，新增“回档到此版本”；下载前展示数据兼容、功能缺失与服务中断风险，下载完成后需再次确认安装。
- 服务重启会把未完成的下载任务标记为失败，避免显示虚假进度。

### 验证

- 后端 Maven `-DskipTests package` 成功，前端 Vite 生产构建成功。
- 真实 H2 实例验证下载任务进度从 12% 连续更新到 69%、87%，切换后台页面与刷新浏览器后进度保持。
- 验证代理前缀持久化、代理下载、清理 Release 缓存、历史版本回档风险弹窗、下载完成后的“安装”状态。
- 验证无更新、下载中、下载完成三种主按钮状态与更新说明收起、历史版本无 GitHub 按钮。

## 1.5.0 — 2026-11-20

### 首页导航

- 顶部导航头像与深浅色按钮左侧新增通知按钮，显示未读数量，下拉查看已发布通知。
- 新增可向左展开的搜索框，输入后模糊搜索文章标题、摘要与标签，结果直接下拉展示。
- 搜索支持回车打开第一条结果；“查看全部搜索结果”进入首页筛选。

### 后台管理

- 侧边导航新增“通知设置”和“标签管理”。
- 通知支持标题、内容、信息 / 更新 / 系统类型、置顶、发布状态、编辑与删除；公开通知经后端从数据库读取。
- 标签支持名称、颜色、排序、Slug、描述、前台显示、编辑与删除；文章保存自动同步标签目录，旧文章标签启动时自动回填。
- 标签改名与删除会同步更新所有文章中的标签。

### AI 设置

- AI 文章、AI 评论、AI 摘要增加独立功能开关，开关状态保存到数据库。
- 五类 AI 能力均提供数据库默认提示词：文章生成、文章审核、评论审核、评论总结、文章摘要。
- 后台设置与各类 AI 操作弹窗均可编辑本次提示词，并支持恢复默认。
- AI 功能关闭时对应操作会明确提示，不再直接发起请求。

### 站点更新与注册

- 移除站点更新页全部“本地上传 jar”入口与上传弹窗，仅保留 GitHub Release 在线更新。
- 最新 Release 的“更新内容”默认收起，可点击展开；历史版本展开逻辑保留。
- 修复“注册必须验证邮箱”开关无反应：开关可独立切换、保存，后端按数据库配置决定是否要求邮箱验证码。

### 数据与兼容

- 新增 `notifications` 与 `tags` 表，通知、标签、AI 开关和提示词全部持久化到数据库，后续新增功能沿用后端读取模式。
- 启动时自动把已有文章里的标签补进标签目录，兼容从旧版本升级的数据库。

### 验证

- 后端 Maven `-DskipTests package` 成功，前端 Vite 生产构建成功。
- 全新 H2 实例完成初始化与真实接口验证：标签回填、通知公开读取、AI 默认提示词、注册邮箱开关持久化。
- 浏览器验收首页通知与导航搜索、后台 AI 能力卡与提示词弹窗、注册开关、站点更新折叠、标签与通知管理页。

## 1.4.0 — 2026-11-20

### 后台体验

- 内容区自适应铺满，补齐深色模式下统计胶囊、搜索框、表头、状态标签、模型列表、AI 结果、弹窗与存储页面的遗漏。
- 删除各后台页面顶部标题块，改为轻量工具栏。
- SMTP 与 AI 设置改为摘要卡 + 按钮 + 弹窗；修复弹窗遮罩不覆盖顶栏与侧栏的问题。

### 站点更新

- 支持从 GitHub Release 在线下载 `blog.jar`，校验启动类、应用配置与 SHA-256 后进入待更新区。
- 本地上传改为按钮 + 弹窗，位于在线更新旁；移除“当前运行”和“更新流程”侧栏。
- 当前运行信息并入运行维护。

### AI 能力

- AI 模型获取：从 Base URL 读取可用模型并回填。
- AI 文章：生成草稿、审核文章。
- AI 评论：审核单条评论、按文章总结评论区并在前台展示。

### 注册与存储

- 新增注册开关；开放注册可强制邮箱验证码（6 位、10 分钟、60 秒冷却、最多 6 次尝试）。
- 新增存储管理：本地存储文件列表/删除，线上 S3 兼容存储配置与连接测试。

### 验证

- 前后端构建通过，版本探针返回 `1.4.0`。
- 真实 H2 实例验证 AI、评论总结、存储与配置接口。
- 从 `v1.3.0` Release 实测在线下载和 SHA-256 校验通过。

## 1.3.0 — 2026-11-20

### 新增

- 初始化向导连接 MySQL 时，数据库不存在会自动创建 `utf8mb4` 库，不再要求提前手工建库。
- 连接测试会检测目标库已有表数量：空库提示重启后建表并写入初始化数据，已有库提示自动更新表结构、保留数据。
- 生成的 MySQL 连接串带 `createDatabaseIfNotExist=true`，重启时目标库被删除也能自动重建。

### 修复

- MySQL 已有库升级时，启动阶段自动把 `posts.content` 的非 `LONGTEXT` 类型升级为 `LONGTEXT`，避免长文章写入时报 `Data truncation`。
- 初始化向导补充建库权限、已有库更新和 H2 数据迁移边界提示。

### 验证

- 真实 MariaDB 10.6：空库自动创建；重启后自动建表、创建管理员并写入 4 篇演示文章。
- 已有库删除 `users.bio` 后重启，字段自动补回，用户与 4 篇文章数据保留，原管理员可正常登录。
- 旧版 `posts.content=TINYTEXT` 的库重启后自动升级为 `LONGTEXT`。

## 1.2.0 — 2026-11-20

### 新增

- 后台「更新」页接入 GitHub Releases：读取 `1823774778/blogYking` 的最新版本、发布时间与更新内容。
- 展示历史版本列表，可展开查看每个版本的完整更新说明，并提供 GitHub Release 与 jar 资产入口。
- GitHub 发布信息带 10 分钟缓存；接口失败时回退到上一次成功缓存，并显示缓存时间与错误原因。

### 改进

- 版本探针继续返回 `version / buildTime / instanceId / pid`，更新成功后页面会重新计算「当前已是最新 / 可更新」。
- README 增加 GitHub Release 发布流程、`GITHUB_TOKEN` 限额说明和 OTA 新接口。

### 验证

- 使用 GitHub Release 模拟数据验证最新版本、历史版本、更新内容 Markdown 渲染、刷新与错误回退。
- 前端 `vite build` 与后端 Maven 打包通过，jar 启动后 `/api/admin/ota/releases` 可返回发布数据。

## 1.1.0 — 2026-11-20

### 新增

- 后台「更新」页支持本地上传 `blog.jar`，校验后由独立更新进程备份、替换、重启。
- 独立运行模式健康检查失败自动回滚；systemd / Docker 模式交由进程管理器拉起。
- 版本探针新增 `instanceId` 与 `pid`，用于确认新实例确实上线。

### 主题

- Firefly 风格薄荷绿主题：悬浮导航、横幅、三栏首页、文章卡、关于页、移动端 dock 与深色模式。

## 1.0.0 — 初始版本

- Spring Boot 3 + Vue 3 个人博客：初始化向导、文章、评论、点赞、收藏、后台、站点配置、H2 / MySQL、可选 Redis。
