# Fiche

<img src="docs/icon.svg" width="96" align="right" alt="Fiche 图标" />

把 Anki 牌组（`.apkg`）收进一张干净的卡片。

Fiche 是一个独立的 Android 原生闪卡应用（Kotlin + Jetpack Compose + Material3）：**本地导入 `.apkg`、按字段角色重新排版、用 FSRS-6 安排复习**。名字取自法语 *fiche*（索引卡）。数据只存本机；只有用户主动点击「检查更新 / 下载 APK」时才会访问 GitHub（直连失败时自动改用备用镜像）。

当前版本：**v0.7.0**（Android 13+，GPL-3.0）

<p>
  <img src="docs/screenshots/home.png" width="200" alt="主页：卡包 → 卡册 → 牌组" />
  <img src="docs/screenshots/home-volumes.png" width="200" alt="卡册折叠" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="学习卡片" />
  <img src="docs/screenshots/custom-fields.png" width="200" alt="自定义字段" />
  <img src="docs/screenshots/rename.png" width="200" alt="卡包重命名" />
  <img src="docs/screenshots/updates.png" width="200" alt="下载与更新" />
</p>

## 它是什么，不是什么

AnkiDroid 的卡片界面依赖 WebView 渲染用户模板 HTML/CSS/JS。Fiche 不做模板引擎：**导入时把每条笔记拆成字段角色，再用 Compose 原生组件重新排版**。因此它更干净、更可控，但也意味着**有损**。

- **是**：`.apkg` 的离线阅读 / 闪卡复习工具；支持把「附加」拆成任意多个自定义字段；支持自定义字体与主题；自带更新检查与 APK 下载。
- **不是**：Anki 的完整替代品或同步客户端；不渲染 Anki 模板 / CSS / JS；不联网同步、不做账号、不做 AI、不做订阅或广告。

## 功能

- **导入 `.apkg`**：支持现代官方导出（`collection.anki21b`，schema 18）、旧版官方导出（`collection.anki21`）、第三方导出（genanki 等，`collection.anki2`）。导入预览列出包格式、牌组、笔记类型与字段猜测，可当场调整版式与映射。按 `guid` 去重：重导入只更新正文，**保留已有复习进度**；媒体解压带目录穿越防护。
- **卡包 → 卡册 → 牌组**（v0.7.0）
  - 牌组路径里包名下的第一层子文件夹就是**卡册**（例如 `西语速通 ELE A1A2::A1`、`::A2`）；主页按三级展示，卡包与卡册都可以独立折叠，折叠状态持久化，下次打开保持一致。
  - 只有一层直属牌组的包不显示多余层级；卡册内牌组缩进显示卡册内路径，名字保持叶子名。
  - **卡包重命名**：主页包行 → 设置 → 「重命名」。只改 Fiche 里的显示名称，不改牌组路径，学习进度、包配置与导入去重都不受影响；包设置里会标注「原始名称」；留空或点「恢复原名」即恢复；重新导入同一个 `.apkg` 仍会归到这个卡包。
  - **自动定位最新到期**：冷启动时找到最新到期的卡片，自动展开它所在的卡包与卡册并滚动到对应牌组，牌组卡上标注「最新到期」徽标；从学习页、包设置、卡片库返回主页时保持原来的滚动位置。
- **字段模型与自定义字段**（v0.6.0）
  - 14 个内置分类：6 个固定角色（`词条 / 释义 / 翻译 / 例句 / 读音 / 图片`）+ 8 个附加分类（`词性 / 同义词 / 反义词 / 搭配 / 词形 / 词源 / 备注 / 附加`）。
  - 内置分类**不能删除，但可以禁用**；禁用后即使字段仍映射到它，也不会出现在卡片上。
  - **自定义字段**：在包设置 → 字段映射里，可以把任意原始字段（如「变位形式」「原形」「不规则变化」）直接拆成自己命名的独立字段，可改名、删除、新建多个；每个自定义字段各自成段、可单独开关。
  - 字段映射用下拉菜单选择：内置分类带提示与 ✓ 标记，下方列出已有自定义字段，或「＋ 新建自定义字段「字段名」」。固定角色重复指定会互换；附加类与自定义字段可重复使用。
  - 应用映射后按 `notes.raw_fields` 重写该笔记类型的正文，**卡片与复习进度不变**。
- **版式**：`词汇卡` / `问答卡` / `填空卡` / `字段卡`（兜底全字段列表）。
- **包设置**（主页包行右侧「设置」）：学习顺序（按顺序 / 打乱）、学习方向（看词想义 / 看义想词）、自定义显示字段（分别勾选卡面 / 答案要显示的分类，含内置分类与自定义字段）、字段映射编辑器。
- **复习**：FSRS-6 排程（与 py-fsrs 对齐，有黄金序列单测）；四键评分（重来 / 困难 / 良好 / 简单）带间隔预览；自定义评分间隔（分钟 / 小时 / 天）；卡组左滑「↻ 重置 / ✓ 已学会」。
- **卡片库与编辑**：搜索（词条 / 释义 / 翻译 / 例句 / 附加 / 标签）；按包 → 卡组折叠浏览；编辑笔记、重置单卡进度、删除笔记。
- **外观**：跟随系统 / 浅色 / 深色；**自定义字体**（`.ttf` / `.otf`，同时作用于应用界面和卡片正文，损坏或无法解析时自动回退系统默认字体并提示）。
- **本机数据**：导出备份 `.zip`、清空全部数据（保留主题、字体、评分间隔与包设置）。
- **下载与更新**：设置 → 关于与更新 → 「下载与更新」。手动检查 GitHub Releases 最新版本、应用内下载 `.apk`、引导安装；附仓库地址与发布页入口。**GitHub 直连失败或限流时自动改用备用镜像**（`gh-proxy.org` / `gh-proxy.com` / `ghfile.geekertao.top`），检查更新与下载 APK 都会自动回退，界面会标明「已通过备用镜像获取更新信息」/「· 备用镜像」。

## 能力边界

这一节说明 Fiche 明确**不做**或**不保证**的事，避免误解。

### 导入与渲染

| 项目 | 说明 |
| --- | --- |
| 模板 / CSS / JS | **完全不使用**。Anki 笔记模板（Front/Back Template）与样式表在导入时被忽略，卡片由 Fiche 根据字段映射与版式重新排版，不是 Anki 卡片的像素级复刻。 |
| 模板逻辑 | 不执行 Anki 的条件模板（`{{#Field}}`）、过滤器（`{{cloze:...}}` 之外）与自定义脚本。 |
| 一个笔记类型多种模板 | 合并为同一种版式；`ord` 仅用于填空卡选择挖空序号。 |
| 笔记类型 | 仅保存**已导入笔记**用到的笔记类型；未导入的牌组/笔记类型/模板不会出现在 Fiche 中。 |
| HTML 降级 | 只保留语义子集：段落、标题、粗体 / 斜体、列表、引用、代码、图片、换行；`[sound:]` 抽成音频区；LaTeX 以等宽文本显示；未知标签、脚本、内联样式丢弃。 |
| 媒体 | 提取并显示图片与音频；其他媒体类型只保存不展示。 |
| 图片遮挡（Image Occlusion） | 没有专门支持，按普通字段 / 图片处理。 |
| `.colpkg`（Anki 集合备份） | **不保证支持**；请使用导出的 `.apkg` 牌组包。 |
| 超大包 | 解析在手机内存中进行，未针对数百 MB 级的包做流式优化。 |

### 排程与复习

| 项目 | 说明 |
| --- | --- |
| 调度算法 | 导入后所有卡片由 Fiche 内置的 **FSRS-6** 安排复习。Anki 的 SM-2 / FSRS 状态在导入时**近似映射**（`new/learning → 新卡`、`review → 复习` 并估算稳定度 / 难度、`suspended → 暂停`），之后与 Anki 的到期时间**不保证一致**。 |
| 回写 | 复习记录只存本机，**不会写回 Anki**，也不兼容 Anki 的导出格式。 |
| 牌组选项 | 不读取 Anki 的每日新卡上限、复习上限、学习步骤、易度加成等牌组选项；Fiche 使用自己的 FSRS-6 默认参数与可选的固定评分间隔。 |
| 筛选牌组 / 动态牌组 | 只作为普通牌组导入，不重新计算筛选条件。 |
| 笔记类型 / 牌组管理 | 不支持在应用内新建牌组、移动卡片、合并牌组；牌组结构来自导入的 `.apkg`。 |
| 备份恢复 | 可以**导出** `.zip` 备份（数据库 + 媒体），但**还没有做从备份恢复**。 |
| AnkiWeb / AnkiHub | 不支持任何同步或共享牌组订阅。 |

### 字段映射与自定义字段

- 别名猜测只是便利：英文别名按长度 ≥ 4、中文别名长度 ≥ 3 才允许子串匹配，猜不准时在导入预览或包设置里手动指定即可。
- 固定角色（词条 / 释义 / 翻译 / 例句 / 读音 / 图片）各只落在一个原始字段上；其余分类与自定义字段可以有多个字段。
- 自定义字段的正文保存在 `notes.extras` 中并带分类 `key`；**应用的显示以映射结果为准**，之后在映射里改名或删除后需要点「应用映射」重写正文，才会反映到卡片上。
- 修改映射会重写 `notes` 的字段与 `extras`（依据保存的 `raw_fields`）；如果你在 Fiche 的「编辑笔记」里手动改过正文，再改映射会以原始字段为准覆盖这些改动。

### 字体与外观

- 字体文件上限 32 MB，只支持 `.ttf` / `.ttc` / `.otf` 容器；变量字体、彩色字体未专门验证。
- 字体无法解析时**自动回退为系统默认字体**并提示，不会导致应用崩溃。
- 自定义字体同时作用于应用界面和卡片正文；个别文本（如 Emoji、图标字形）仍由系统回退字体显示。

### 网络、隐私与更新

- **默认完全离线**：除「下载与更新」页外，应用不发起任何网络请求（Manifest 中声明了 `INTERNET` 权限，仅用于检查更新与下载 APK）。
- 检查更新默认访问 `api.github.com/repos/mlkgrnt/Fiche/releases/latest`；下载默认访问 Release 附件地址；设置页的仓库 / 发布页按钮只是交给系统浏览器打开。
- **备用镜像兜底**：直连 GitHub 失败（HTTP 非 2xx、限流 403、连接超时、DNS 失败、内容无法解析）时，按顺序改走 `https://gh-proxy.org/`、`https://gh-proxy.com/`、`https://ghfile.geekertao.top/` 这三个第三方反代（把原始 GitHub 地址原样拼在镜像前缀后面），第一个成功即返回。检查更新与下载 APK 各自独立回退；全部失败时提示「GitHub 与备用镜像均不可用」。镜像由第三方运营，Fiche 只发送公开的 Release 请求，不携带账号、设备信息或用户数据，但请求本身会经过镜像服务器。仓库还没有发布任何 Release（HTTP 404）属于确定结论，不会回退镜像。
- **不自动检查更新**，也不后台下载；没有统计、埋点、账号或广告。
- 更新只识别 Release 中**第一个 `.apk` 附件**，不支持增量更新；安装需要用户允许 Fiche「安装未知应用」。
- 正式版使用固定发布密钥签名；**debug 构建与正式版签名不同，不能互相覆盖安装**。卸载应用会同时删除本机全部数据（牌组、进度、字体）。
- 版本比较只比较点分数字段，忽略 `-rc` / `-beta` 等预发布后缀（`v0.6.0` 与 `0.6.0-rc.1` 视为同一版本）。

### 卡包、卡册与重命名

- **卡册**只是 Fiche 对牌组路径的展示分组：包名之后的第一段就是卡册（`包::卡册::…牌组`）。不会改名、移动或合并导入的牌组，也不改变 Anki 里的任何结构；包下只有直属牌组、没有子文件夹时不会凭空产生卡册。
- **重命名**只保存显示别名（`meta` 表 `package_alias:<原始包名>`），`decks.name` 与完整牌组路径保持原样；因此导出备份、学习进度、包配置、字段映射与重导入去重都以原始包名为准。别名可以随时改回原名或清除。
- 冷启动的「最新到期」按卡片到期时间（`due`）倒序取最新一张未暂停的到期卡（含新卡）所在牌组；若没有任何已到期卡片则不滚动。折叠状态与别名都只存在本机。
- 从学习页返回保持滚动位置依赖主页列表实例在本次进程生命周期内保持存活；应用被系统回收后重新启动会回到冷启动逻辑（定位到最新到期牌组）。

### 平台

- 仅 Android 13（API 33）及以上；没有 iOS、桌面或网页版。
- 应用界面与文档以简体中文为主；目标语言内容取决于导入的牌组。

## 下载与安装

1. 前往 [Releases](https://github.com/mlkgrnt/Fiche/releases) 下载最新 `fiche-x.y.z.apk`。
2. 在手机上允许浏览器 / 文件管理器「安装未知应用」，点击 APK 安装。
3. 首次打开后在主页点「导入 .apkg」或「选择 .apkg 文件」，从系统文件选择器里选包即可。

升级：已安装旧版本时，在旧版本内打开「设置 → 关于与更新 → 下载与更新」，或直接安装新版 APK 覆盖；**牌组与复习进度会保留**。

## `.apkg` 支持范围

| 形态 | 识别依据 | 支持 |
| --- | --- | --- |
| 现代官方导出（meta=3） | `collection.anki21b`（zstd）+ schema 18 表 | 笔记类型 / 模板 / CSS、牌组、笔记、卡片、媒体清单（protobuf）+ 按 SHA-1 匹配压缩条目 |
| 旧版官方导出（meta=2） | `collection.anki21`（或 `anki2`）+ `col.models/decks` JSON | 同上，媒体用 JSON 映射 |
| 第三方导出（genanki 等） | `collection.anki2`，无 `meta` | 同上 |

实现要点：

- 手写最小 protobuf wire 解码（`ProtoReader`），不引入 AGPL 的 `.proto` 生成代码。
- zstd 解压用 `com.qyntrax:unzstd`（纯 Java，`VarHandle`，要求 API 33+ → 因此 minSdk 33）。
- SQLite 仅在测试期用 `sqlite-jdbc`；应用内使用框架 SQLite（`AndroidSqlDriver`）。
- schema 18 表带 Anki 自定义 `COLLATE unicase`：解析前在临时副本上改写 `sqlite_master` 去掉该排序规则。
- 牌组名里的 `\x1f` 分层分隔符规范化为 `::`。

## 字段模型

| 分类 | 常量 | 存储 | 说明 |
| --- | --- | --- | --- |
| 词条 | `WORD` | 固定列 | 正面显示的目标词（词汇卡以大字标题呈现） |
| 释义 | `DEFINITION` | 固定列 | 用目标语言解释这个词 |
| 翻译 | `TRANSLATION` | 固定列 | 母语翻译 |
| 例句 | `EXAMPLE` | 固定列 | 例句 / 用法 |
| 读音 | `PRONUNCIATION` | 固定列 | 音标或读音（含音频标签时保留音频） |
| 图片 | `IMAGE` | 固定列 | 图片字段（文件名 / URL / `<img>`） |
| 词性 | `PART_OF_SPEECH` | 附加 | `n. / v. / adj.`，在卡面以弱化行显示 |
| 同义词 | `SYNONYM` | 附加 | 同义词 / 近义词 |
| 反义词 | `ANTONYM` | 附加 | 反义词 |
| 搭配 | `COLLOCATION` | 附加 | 搭配 / 短语 / 词组 |
| 词形 | `FORM` | 附加 | 变形 / 变位 / 复数 / 时态（别名含 `conjugation`、`变位形式` 等） |
| 词源 | `ETYMOLOGY` | 附加 | 词根词缀 / 词源 |
| 备注 | `NOTE` | 附加 | 备注 / 记忆技巧 / 笔记 |
| 附加 | `EXTRA` | 附加 | 未归入其他分类的字段，保留原字段名成段显示 |
| （自定义） | `CustomField(id, label)` | 附加（带 `key`） | 用户命名的分类，每个字段独立成段、可单独开关 |

补充说明：

- 内置分类不可删除但可在映射编辑器里禁用；禁用后 `toContent()` 会把对应固定字段置空或跳过该附加分类。
- 默认版式（未启用自定义显示字段时）：词汇卡「看词想义」正面 = 词条 + 读音 + 词性，答案 = 释义 / 翻译 / 例句 / 搭配 / 同义词 / 反义词 / 词形 / 词源 / 备注 / 附加 + 全部自定义字段，图片始终最后。
- 数据库 `note_types.roles` 以 token 数组保存映射：内置分类存角色名，自定义映射存 `custom:<id>`；`note_types.custom_fields` 存自定义字段定义，`note_types.disabled` 存被禁用的内置分类与自定义字段。

## 工程结构

```
app/     Android 应用（Compose + Material3）
  data/    FicheDb / AndroidSqlDriver / FicheStore / Domain / PackageImporter
  ui/      FicheApp（导航 + 主题）/ FicheController（状态机）/ 各 Screen / Blocks / MappingDialog
  ui/theme/Theme、CustomFont（自定义字体加载与回退）
  update/  Updater（GitHub Releases 检查、解析、APK 下载与备用镜像回退）
  src/test/ UpdaterTest（版本比较、镜像回退）、HomeGroupingTest（卡包 / 卡册 / 牌组分组）
apkg/    纯 JVM 的 .apkg 解析模块（无 Android 依赖，JUnit 可单测）
srs/     纯 JVM 的 FSRS-6 调度器（与 py-fsrs 对齐，黄金序列单测）
render/  纯 JVM 的降级 HTML 解析 + 字段映射猜测 + 四种版式渲染（jsoup）
docs/    图标源文件与界面截图
samples/ 生成的测试牌组脚本与社区真实样本
research/ 早期开源方案与竞品调研（不参与构建）
gradle/libs.versions.toml 版本清单
```

## 数据与存储

- 本地 SQLite（`FicheDb`，schema **v4**）：`decks` / `notes`（含 `raw_fields`）/ `note_types`（含 `roles`、`custom_fields`、`disabled`）/ `cards` / `revlogs` / `meta`。
- `meta` 里保存：主题、自定义字体名、评分间隔、包配置（`package_config:<包名>`）、主页折叠状态（`home_expanded` 卡包、`home_expanded_volumes` 卡册）与卡包显示别名（`package_alias:<包名>`）等。
- 从 v3 升级到 v4 时自动 `ALTER TABLE note_types` 增加 `custom_fields`、`disabled` 两列，已有数据与复习进度保留。
- 应用私有目录存储，不申请存储权限；备份导出通过系统文件选择器写到用户指定位置。

## 构建与测试

环境：JDK 17，Android SDK（`local.properties` 指向 SDK 路径），Gradle 8.13（wrapper）。

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 单测 49 个
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # 需要 keystore.properties，见下
```

单元测试分布（共 49 个，全部通过）：

| 模块 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `:apkg` | 6 | 现代 / 旧版 / 第三方 `.apkg` 解析、zstd 与 protobuf 媒体清单、`ProtoReader` |
| `:srs` | 6 | FSRS-6 与 py-fsrs 黄金序列对齐、四键评分、状态流转 |
| `:render` | 20 | 降级 HTML、字段角色猜测（含西语变位表真实字段）、自定义字段拆分与改名、内置分类禁用、自定义卡面、反向、填空 |
| `:app` | 17 | `UpdaterTest`（版本比较、User-Agent、仓库常量、镜像地址拼接、检查更新与下载的回退 / 直连成功 / 404 不回退 / 全部失败）；`HomeGroupingTest`（路径拆分、卡册分组、直属牌组与卡册共存、单牌组包、排序） |

发布签名：在仓库根目录创建 `keystore.properties`（已加入 `.gitignore`，**不要提交**）：

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

存在该文件时 `assembleRelease` 自动使用它签名；不存在时产出未签名 APK。

本机注意（路径含中文时）：

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` 里已设 `android.overridePathCheck=true`；`GRADLE_USER_HOME` 不能指向含中文的目录。

版本锁定说明：Compose BOM `2026.12.00` 等最新 AndroidX 要求 AGP 9.1+，当前用 AGP 8.13.2 + Gradle 8.13，因此固定在 Compose BOM `2025.06.01`、core-ktx `1.16.0`、activity-compose `1.10.1`、lifecycle `2.9.1`；kotlinx-serialization-json 固定 `1.9.0`；compileSdk 37 / targetSdk 36 / minSdk 33。

## 版本历史

- **v0.7.0** — 卡包 → 卡册 → 牌组三级层级（卡册 = 包下第一层子文件夹，可独立折叠并记住状态）；卡包重命名（仅显示别名，不改路径与进度）；学习页返回主页保持滚动位置；冷启动自动展开并定位到最新到期卡所在牌组，牌组标注「最新到期」；检查更新与下载 APK 增加备用镜像兜底（gh-proxy 等）。
- **v0.6.0** — 字段模型重构：内置 14 分类可禁用不可删 + 自定义字段（命名、改名、删除、新建、独立成段、卡面/答案分别开关）；西语「变位形式」等字段自动识别为词形；映射编辑器重做（下拉菜单 + 内置分类开关 + 自定义字段管理）；schema v4；自定义字体（界面 + 卡片，异常回退）；新图标与启动器图标；「下载与更新」页（检查更新、应用内下载 APK、安装引导、GitHub 仓库入口）。
- **v0.5.0** — 卡组左滑「↻ 重置 / ✓ 已学会」；四键统一风格与「分钟」标签；自定义评分间隔；字段映射改为下拉菜单与 14 种字段角色；schema v3。
- **v0.4.0** — 包折叠与底部导航；包设置（学习顺序 / 方向 / 自定义卡面与答案字段 / 映射调整重算正文）；卡片库改为包 → 卡组折叠；移除低信息量标语。
- **v0.3.0 / M3** — 卡片库搜索、笔记编辑 / 重置 / 删除、主题、备份导出、清空数据。
- **v0.2.0 / M2** — `:srs` / `:render` 接入应用，媒体提取，四种版式，重导入保留排程。
- **v0.1.0 / M1** — `.apkg` 解析、FSRS-6、降级渲染、SQLite 数据层、导入向导、学习页。

路线图（之后可选）：从备份恢复；主页长按删除牌组 / 包；暂停 / 归档卡片；更多真实 `.apkg` 回归样本。

## 许可

[GPL-3.0](LICENSE)。Fiche 是独立项目，与 Anki、AnkiDroid 没有隶属关系；Anki 是 Damien Elmes 的商标。
