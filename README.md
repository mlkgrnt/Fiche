# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![Icon license: CC BY-SA 4.0](https://img.shields.io/badge/icon_license-CC_BY--SA_4.0-orange.svg)](docs/icon/LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

简体中文 | [English](README.en.md) | [Español](README.es.md) | [Français](README.fr.md)

<img src="docs/icon/icon.svg" width="96" align="right" alt="Fiche 图标" />

Fiche 是一个独立的 Android 原生闪卡应用（Kotlin + Jetpack Compose + Material3），把 Anki 卡组（`.apkg`）收进干净的原生界面：**本地导入、按字段角色重新排版、用 FSRS-6 安排复习**，并支持**选择题作答、带学习进度的 `.apkg` 迁移备份，以及按卡包查看统计与卡片库**。

- 当前版本：**v1.1.1**（Android 13+ / API 33+；代码 GPL-3.0，图标 CC BY-SA 4.0）
- 默认离线：不登录账号、不含广告、不渲染 Anki 模板 / CSS / JS，数据只存本机
- 名字取自法语 *fiche*（索引卡）

## 功能

### 学习与复习

- **FSRS-6 排程**：与 py-fsrs 对齐（含黄金序列单测）；四键评分（重来 / 困难 / 良好 / 简单）带间隔预览；可启用自定义评分间隔（分钟 / 小时 / 天）；卡组左滑可「↻ 重置 / ✓ 已学会」。
- **五种原生版式**：`词汇卡`、`问答卡`、`填空卡`、`选择题`、`字段卡`（兜底全字段列表）。
- **选择题**：自动识别常见结构并通过 Compose 原生交互作答——点选（支持多选）→「提交答案」即时判分 → 展示解析 → 再用 FSRS 四键评分；卡片库详情同步展示正确项。无法识别时自动回退普通版式。详见 [选择题样本分析](docs/mcq-analysis.md)。
- **统计**：今日新学 / 今日复习 / 连续天数、今日评分次数、现在待复习与待学新卡、累计已学 / 累计评分；7 / 14 / 30 天未来复习预测柱状图与每日新学 / 复习学习曲线。全部由本机 `revlogs` 与 `cards.due / last_review` 聚合，不额外建表、不联网。
- **按卡包切换**：存在多个卡包时，统计页和卡片库顶部提供「全部卡包 + 各卡包」筛选条；统计数据、卡片库搜索与卡组浏览只显示所选卡包，选择保存在本机，重启后保持。

### 卡包与内容

- **卡包 → 卡册 → 卡组**：卡组路径中包名后的第一层子文件夹是卡册（例如 `西语速通 ELE A1A2::A1`、`::A2`）；主页面包与卡册均可独立折叠并持久化，只有单层卡组时不显示多余层级。冷启动时自动展开「最新到期」的已学卡组并标注徽标。
- **包重命名**：只保存显示别名，不改卡组路径、进度、包配置与导入去重；可随时恢复原名。
- **字段模型与一对一映射**：13 个内置分类——6 个固定角色（词条 / 释义 / 翻译 / 例句 / 读音 / 图片）与 7 个附加分类（词性 / 同义词 / 反义词 / 搭配 / 词形 / 词源 / 备注）。导入时按别名打分自动匹配；未匹配的原始字段各自建为同名的独立自定义字段，每个字段只映射到一个目标。包设置 →「卡面与答案字段」中可点按切换显示、长按修改映射 / 改自定义字段 / 删除映射，或从已删除字段恢复；应用映射会按原始字段重写正文，卡片与复习进度不变。
- **包设置**：学习顺序（按顺序 / 打乱）、学习方向（看词想义 / 看义想词）、卡面与答案字段、单包导出 `.apkg`、删除卡包（二次确认后清理该包全部卡册、卡组、卡片、复习记录、映射、设置与折叠状态，媒体保留）。
- **卡片库（只读）**：搜索词条 / 释义 / 翻译 / 例句 / 附加字段 / 标签；按卡包与卡组折叠浏览；点按笔记查看卡片详情（按当前包设置渲染正反面与学习状态）。内容修改请回到 Anki 等工具编辑后重新导入，已学进度会保留。
- **导入向导**：支持现代官方导出（`collection.anki21b`，schema 18）、旧版官方导出（`collection.anki21`）、第三方导出（genanki 等，`collection.anki2`）。导入预览列出包格式、卡组、笔记类型与字段匹配结果；重导入同一卡包且字段未变时沿用已保存映射。

### 外观与语言

- **主题**：跟随系统 / 浅色 / 深色；浅色与深色可分别选择主题色（靛蓝 / 青绿 / 翠绿 / 琥珀 / 玫红 / 紫罗兰 / 天蓝），由种子色推导整套 Material 3 配色。
- **自定义字体**：支持 `.ttf` / `.ttc` / `.otf`（上限 32 MB），可分别控制是否作用于应用界面与卡片内容；损坏或无法解析时自动回退系统字体并提示。
- **界面语言**：简体中文 / English / Français / Русский / Español，可跟随系统或手动切换。

### 备份与迁移（仅 `.apkg`）

Fiche 使用 **Anki 兼容的 `.apkg`** 作为唯一的备份与迁移格式，不再使用单独的 `.zip` 备份：

- **导出**：设置 → 备份与迁移 →「导出 .apkg（含学习进度）」会弹出卡包选择，允许导出**全部卡包**或**任意一个卡包**；卡包设置 → 备份也提供该卡包的单包导出。导出包写出标准 Anki 旧版容器（meta=2、`collection.anki21`、schema 11）及 `models / decks / notes / cards / revlog`、媒体文件，包含调度状态、ease、reps/lapses、暂停状态和复习记录，并在 `cards.data` 写入 Anki 的 FSRS 记忆状态（`s`/`d`）。
- **Fiche 精确回导**：Fiche 导出的 `.apkg` 额外包含 `fiche_progress.json`（Anki 会忽略该条目），再次导入 Fiche 时恢复精确 FSRS 状态、`suspended`、复习日志、字段映射（含选择结构）、包配置与别名；换机或重装后导入即可完整恢复。
- **导入外部 Anki 包**：读取 `crt` 与调度列——复习卡按「创建日 + due 天数」还原到期时间，学习 / 重学卡还原到期时间，解析 revlog 还原统计历史；`cards.data` 带 FSRS `s`/`d` 时直接采用；新卡保持未学。
- **进度合并**：重导入已有卡片时优先保留本机进度，只更新正文；复习日志按（卡片、时间、评分）去重。
- **与 Anki 双向互操作**：导出的 `.apkg` 可直接导入 Anki 桌面 / AnkiDroid（导入时勾选「包含调度信息 / Include scheduling information」）；官方 `anki` Python 后端验证脚本见 [tools/validate_export_with_anki.py](tools/validate_export_with_anki.py)。
- **导入入口**：主页右下角「导入 .apkg」，以及 设置 → 备份与迁移 →「导入 .apkg」。
- **边界**：不内置 AnkiWeb / AnkiHub 同步；不保证支持 `.colpkg`。未来可能加入 WebDAV 备份。

## 快速开始

1. 从 [Releases](https://github.com/mlkgrnt/Fiche/releases) 下载最新 `fiche-x.y.z.apk`。
2. 在手机上允许浏览器 / 文件管理器「安装未知应用」，点击 APK 安装。
3. 首次打开点「选择 .apkg 文件」；已有卡组时点右下角「导入 .apkg」。
4. 升级时直接安装新版 APK，或在应用内打开 设置 → 关于与更新 → 下载与更新；**卡组与复习进度会保留**。

> 正式版使用固定发布密钥签名；debug 构建与正式版签名不同，不能互相覆盖安装。卸载应用会删除本机全部数据，请先导出 `.apkg`。

## 截图

<p>
  <img src="docs/screenshots/home.png" width="200" alt="主页：卡包 → 卡册 → 卡组" />
  <img src="docs/screenshots/stats.png" width="200" alt="统计：今日新学 / 复习与未来复习预测" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="统计：近 30 天学习曲线" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="学习卡片" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="卡片库：只读卡片详情" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="设置：关于与更新" />
</p>

## `.apkg` 支持范围

| 形态 | 识别依据 | 支持内容 |
| --- | --- | --- |
| 现代官方导出（meta=3） | `collection.anki21b`（zstd）+ schema 18 表 | 笔记类型 / 模板 / CSS、卡组、笔记、卡片、媒体清单（protobuf）+ 按 SHA-1 匹配压缩条目 |
| 旧版官方导出（meta=2） | `collection.anki21`（或 `anki2`）+ `col.models/decks` JSON | 同上，媒体用 JSON 映射 |
| 第三方导出（genanki 等） | `collection.anki2`，无 `meta` | 同上 |

实现要点：

- 手写最小 protobuf wire 解码（`ProtoReader`），不引入 AGPL 的 `.proto` 生成代码。
- zstd 解压使用 `com.qyntrax:unzstd`（纯 Java，`VarHandle`，要求 API 33+ → minSdk 33）。
- schema 18 的 Anki 自定义 `COLLATE unicase` 在临时副本上改写掉；卡组名中的 `\x1f` 规范化为 `::`。
- 解析、导出与备份校验均在本地完成；导出 SQLite 写入在单事务内完成。

## 能力边界

### 渲染与模板

- 不执行 Anki 模板 HTML/CSS/JS、条件模板（`{{#Field}}`）、过滤器（`{{cloze:...}}` 除外）或自定义脚本；卡片由 Fiche 按字段映射与版式原生排版，并非 Anki 卡片的像素级复刻。
- 一个笔记类型的多个模板合并为一种版式；`ord` 仅用于填空卡选择挖空序号。
- HTML 只保留语义子集：段落、标题、粗体 / 斜体、列表、引用、代码、图片、换行；`[sound:]` 抽成音频区；LaTeX 以等宽文本显示；样式与脚本丢弃。
- 图片遮挡（Image Occlusion）没有专门支持；`.colpkg`（Anki 集合备份）不保证支持；超大包在内存中解析，未针对数百 MB 级做流式优化。
- 选择题不执行模板 JS、不随机选项顺序、选项按纯文本呈现，不实现部分得分；无法识别时回退普通版式。样本与结构说明见 [docs/mcq-analysis.md](docs/mcq-analysis.md)。

### 排程与互操作

- 导入后由 Fiche 内置 **FSRS-6** 排程。Anki 的复习到期日、学习到期时间、`reps/lapses`、暂停状态、`cards.data` 中的 FSRS `s`/`d` 与 revlog 会被还原；没有 FSRS 状态时由 `ivl` 与 ease 近似稳定度 / 难度。之后与 Anki 的到期时间不保证一致。
- 只支持导出 Anki 兼容 `.apkg` 并导入 Anki / AnkiDroid；不直接回写本机已有 Anki 集合，不实现 AnkiWeb / AnkiHub 账号同步。
- 不读取 Anki 的每日新卡 / 复习上限、学习步骤、易度加成等卡组选项；筛选 / 动态卡组按普通卡组导入，不重新计算筛选条件。
- 不支持在应用内新建或合并卡组；卡组结构来自导入的 `.apkg`。卡片库为只读，不能修改笔记或重置单卡进度。

### 数据与隐私

- 默认完全离线：除手动检查更新 / 下载 APK 外不发起网络请求；设置页的 GitHub / Star 等外链只交给系统浏览器打开。没有账号、埋点、统计上传或广告。
- 检查更新访问 `api.github.com/repos/mlkgrnt/Fiche/releases/latest`，下载访问 Release 附件；GitHub 直连失败时按顺序尝试 `gh-proxy.org`、`gh-proxy.com`、`ghfile.geekertao.top` 镜像，界面会标明来源。镜像只接收公开 Release 请求，不携带账号或用户数据。
- 不自动检查更新、不后台下载；只识别 Release 中第一个 `.apk` 附件，安装需允许「安装未知应用」。
- 清理全部数据会删除卡组、笔记、卡片、复习记录与媒体，主题、字体、评分间隔与包设置保留。
- 字体文件上限 32 MB；无法解析时回退系统字体；Emoji、图标或字体缺失字形由系统回退显示。

## 数据与存储

- 本地 SQLite（`FicheDb`，schema **v6**）：`decks` / `notes`（含 `raw_fields`、`choice`）/ `note_types`（含 `roles`、`custom_fields`、`disabled`、`choice_spec`）/ `cards` / `revlogs` / `meta`。
- `meta` 保存：主题、自定义字体名与作用范围（`font_use_ui` / `font_use_cards`）、评分间隔、包配置（`package_config:<包名>`）、主页折叠状态（`home_expanded` / `home_expanded_volumes`）、卡包别名（`package_alias:<包名>`）、统计 / 卡片库所选卡包（`stats_package` / `browse_package`，空值为全部）。
- 数据库升级自动执行：v4 → v5 将旧映射迁移为严格一对一模型；v5 → v6 增加 `note_types.choice_spec` 与 `notes.choice`（补列幂等检查，在映射迁移前完成），已有卡片与复习进度保留。
- 导出的 `.apkg` 额外带 `fiche_progress.json`（精确 FSRS、日志、映射、选择结构、包配置、别名），用于 Fiche 精确回导；Anki 会忽略该条目。
- 应用私有目录存储，不申请存储权限；导入导出通过系统文件选择器读写用户指定位置。

## 工程结构

```
app/     Android 应用（Compose + Material3）
  data/    FicheDb / FicheMigration / AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats
           AnkiTransfer（Anki 调度映射、Fiche 扩展编解码、PackageExporter）
  ui/      FicheApp / FicheController / 各 Screen / Blocks / FieldMappingDialogs / Accents
  ui/theme/Theme、ThemePalette、CustomFont
  update/  Updater（GitHub Releases 检查、APK 下载与备用镜像）
  i18n/    五语言界面文案
apkg/    纯 JVM 的 .apkg 解析与导出模块（ProtoReader、zstd 媒体、Anki 旧版 schema 11 导出）
srs/     纯 JVM 的 FSRS-6 调度器（与 py-fsrs 对齐）
render/  纯 JVM 的降级 HTML 解析、字段映射与一对一模型、五种版式（含选择题 ChoiceParser）
docs/    截图、选择题分析（mcq-analysis.md）、各版本 release notes（release-notes/）
samples/ 测试卡组脚本与社区样本（samples/community/mcq 附 ATTRIBUTION.md）
tools/   validate_export_with_anki.py（用官方 Anki 后端验证导出包）
.github/workflows/  CI 与 Release APK 工作流
```

## 构建与测试

环境：JDK 17，Android SDK（`local.properties` 指向 SDK，含 `platforms;android-37.0` 与 `build-tools;37.0.0`），Gradle 8.13 wrapper。

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 单测 84 个
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # 需要 keystore.properties，见下
```

单元测试分布（共 84 个，全部通过）：

| 模块 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `:apkg` | 7 | 现代 / 旧版 / 第三方 `.apkg` 解析、zstd 与 protobuf 媒体清单、`ProtoReader`、Anki 兼容导出往返（调度 / revlog / 媒体） |
| `:srs` | 6 | FSRS-6 与 py-fsrs 黄金序列对齐、四键评分、状态流转 |
| `:render` | 26 | 降级 HTML、字段自动匹配与一对一映射、自定义卡面 / 反向 / 填空；`ChoiceTest`（5：星标、答案文本、字母答案、位掩码多选、非法回退） |
| `:app` | 45 | `UpdaterTest`（12）、`HomeGroupingTest`（5）、`FieldMappingStoreTest`（7）、`StudyStatsTest`（6）、`StringsTest`（6）、`ThemePaletteTest`（3）、`AnkiTransferTest`（6：Anki 状态 / 日志映射、导出调度约定、扩展编解码与选择结构存储） |

发布签名：在仓库根目录创建 `keystore.properties`（已加入 `.gitignore`，**不要提交**）：

```properties
storeFile=E:/path/to/fiche-release.keystore
storePassword=******
keyAlias=fiche
keyPassword=******
```

存在该文件时 `assembleRelease` 自动使用它签名（`storeFile` 相对路径按仓库根目录解析）；不存在时产出未签名 APK。

本机注意（路径含中文时）：

```bash
cd /x/better-anki && GRADLE_USER_HOME='E:\fiche-tools\gradle-home' ./gradlew :app:assembleDebug
```

`gradle.properties` 已设 `android.overridePathCheck=true`；`GRADLE_USER_HOME` 不能指向含中文的目录。依赖版本固定为 AGP 8.13.2 / Kotlin 2.2.21 / Gradle 8.13、Compose BOM 2025.06.01、core-ktx 1.16.0、activity-compose 1.10.1、lifecycle 2.9.1、kotlinx-serialization-json 1.9.0；compileSdk 37 / targetSdk 36 / minSdk 33。

## CI/CD

- **CI**（[.github/workflows/ci.yml](.github/workflows/ci.yml)）：推送到 `main`、PR 与手动触发时，使用 runner 自带 Android SDK 并安装 `platform-tools`、`platforms;android-37.0`、`build-tools;37.0.0`；运行全部 JVM 单测，随后构建并上传 `fiche-debug-apk` 与测试报告。
- **Release**（[.github/workflows/release.yml](.github/workflows/release.yml)）：推送 `v*` 标签或手动触发时，先运行全部单测，再用 Secrets 中的 keystore 构建签名 Release APK，发布为 `fiche-X.Y.Z.apk`。
- **Release 规范**：标题统一为 `Fiche vX.Y.Z`；简短说明从 `docs/release-notes/vX.Y.Z.md` 读取（不存在时生成极简默认说明），不使用自动 commit 列表。示例见 [v1.1.1 release notes](docs/release-notes/v1.1.1.md)。
- 在 GitHub 仓库 **Settings → Secrets and variables → Actions** 配置以下 Secret：

  | Secret | 内容 |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | 发布 keystore 文件的 base64（`base64 -w0 fiche-release.keystore`） |
  | `KEYSTORE_PASSWORD` | keystore 密码 |
  | `KEY_ALIAS` | 密钥别名（如 `fiche`） |
  | `KEY_PASSWORD` | 密钥密码 |

## 版本历史

- **v1.1.1** — 精简备份与迁移：移除 AnkiWeb / AnkiHub 设置区块与全部 `.zip` 备份导入导出，统一使用 `.apkg`；设置页导出 `.apkg` 时可选择全部卡包或单个卡包；规范化 README 结构与内容；统一 Release 标题为 `Fiche vX.Y.Z` 并使用简短 release notes；单测 84 个。
- **v1.1.0** — 统计 / 卡片库按卡包切换；Anki 兼容的带进度 `.apkg` 导入导出与 Fiche 精确回导；原生选择题版式与作答；多语言 README、勋章与 GitHub Actions CI/CD；schema v6。
- **v1.0.0** — 五语言界面（中 / 英 / 法 / 俄 / 西）；界面文案统一「卡组」；浅色与深色独立主题色；新增 `StringsTest`、`ThemePaletteTest`。
- **v0.10.0** — 底部「统计」页：今日新学 / 复习、连续天数、未来复习预测柱状图、近 7 / 14 / 30 天学习曲线；设置页新增「给 Fiche 点 Star」。
- **v0.9.0** — 卡片库改为只读搜索与浏览，新增「卡片详情」；主页导入按钮随滚动自动隐藏；「最新到期」只统计已学卡片。
- **v0.8.0** — 字段模型改为严格一对一映射；未匹配字段成为自定义字段；包设置支持长按改映射、新增 / 恢复字段与删除单个卡包；自定义字体分界面 / 卡片开关；schema v5。
- **v0.7.0** — 卡包 → 卡册 → 卡组三级结构；卡包重命名；冷启动定位最新到期；更新镜像兜底。
- **v0.6.0** — 自定义字段与字体；更新检查与 APK 下载页；schema v4。
- **v0.5.0** — 卡组左滑重置 / 已学会；自定义评分间隔；schema v3。
- **v0.4.0** — 包折叠与底部导航；包设置与卡片库重构。
- **v0.3.0 / M3** — 卡片库搜索、主题、备份导出与清空数据。
- **v0.2.0 / M2** — `:srs` / `:render` 接入，媒体提取与四种版式。
- **v0.1.0 / M1** — `.apkg` 解析、FSRS-6、降级渲染、SQLite 数据层、导入向导与学习页。

## 路线图

- 考虑加入 WebDAV 备份 / 还原
- 单独删除卡组；暂停 / 归档卡片
- 更多真实 `.apkg` 与选择题卡组回归样本

## 许可

- **代码与应用程序**：[GPL-3.0](LICENSE)。
- **Fiche 图标**（`docs/icon/icon.svg` 及其 Android 矢量衍生资源，详见 [docs/icon/README.md](docs/icon/README.md)）：[CC BY-SA 4.0](docs/icon/LICENSE)，署名 **mlkgrnt（Fiche）**。CC BY-SA 4.0 与 GPLv3 单向兼容，因此图标可随 GPL-3.0 应用一起分发；单独复用或改编图标时，请遵守署名与相同方式共享要求，许可不授予商标权或暗示背书。

Fiche 是独立项目，与 Anki、AnkiDroid、AnkiWeb、AnkiHub 没有隶属关系；Anki 是 Damien Elmes 的商标。其他语言版本：[English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md)。
