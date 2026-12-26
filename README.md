# Fiche

[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-blue.svg)](LICENSE)
[![](https://img.shields.io/badge/powered_by-dsh-4D6BFE?style=flat-square&logo=deepseek&logoColor=white)](https://github.com/deepseek-ai/deepseek-harness)
[![CI](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml/badge.svg)](https://github.com/mlkgrnt/Fiche/actions/workflows/ci.yml)

简体中文 | [English](README.en.md) | [Español](README.es.md) | [Français](README.fr.md)

<img src="docs/icon.svg" width="96" align="right" alt="Fiche 图标" />

把 Anki 卡组（`.apkg`）收进一张干净的卡片。

Fiche 是一个独立的 Android 原生闪卡应用（Kotlin + Jetpack Compose + Material3）：**本地导入 `.apkg`、按字段角色重新排版、用 FSRS-6 安排复习**，并支持**选择题作答、带学习进度的 Anki 兼容迁移、可恢复备份与按卡包查看统计 / 卡片库**。名字取自法语 *fiche*（索引卡）。默认不联网，也不保存任何 AnkiWeb / AnkiHub 账号凭据；只有用户主动点击更新 / 下载、Star 或外部链接按钮时才会打开网络或浏览器。

当前版本：**v1.1.0**（Android 13+，GPL-3.0）

<p>
  <img src="docs/screenshots/home.png" width="200" alt="主页：卡包 → 卡册 → 卡组（底部三个入口）" />
  <img src="docs/screenshots/stats.png" width="200" alt="统计：今日新学 / 复习与未来复习预测" />
  <img src="docs/screenshots/stats-history.png" width="200" alt="统计：近 30 天学习曲线" />
  <img src="docs/screenshots/settings-star.png" width="200" alt="设置：关于与更新（含给 Fiche 点 Star）在危险操作上方" />
  <img src="docs/screenshots/note-detail.png" width="200" alt="卡片库：只读卡片详情" />
  <img src="docs/screenshots/custom-fields.png" width="200" alt="卡包设置：内置字段与自定义字段分组" />
  <img src="docs/screenshots/card-custom-fields.png" width="200" alt="学习卡片" />
  <img src="docs/screenshots/font.png" width="200" alt="自定义字体的界面 / 卡片开关" />
</p>

## 它是什么，不是什么

AnkiDroid 的卡片界面依赖 WebView 渲染用户模板 HTML/CSS/JS。Fiche 不做模板引擎：**导入时把每条笔记拆成字段角色，再用 Compose 原生组件重新排版**。因此它更干净、更可控，但也意味着**有损**。

- **是**：`.apkg` 的离线阅读 / 闪卡复习工具；导入后自动匹配内置字段，没匹配上的原始字段各自成为一个自定义字段（一对一映射）；支持自定义字体与主题、本机学习统计；自带更新检查与 APK 下载。
- **不是**：Anki 的完整替代品或自动同步客户端；不渲染 Anki 模板 / CSS / JS；不内置 AnkiWeb / AnkiHub 账号同步，不做 AI、订阅或广告。

## 功能

- **统计与卡片库按卡包切换**（v1.1.0）：存在多个卡包时，统计页与卡片库顶部出现「全部卡包 + 各卡包」筛选条；统计的今日数据、未来预测、学习曲线，以及卡片库的卡组列表、展开笔记与搜索结果都只统计 / 展示所选卡包；选择保存在本机，重启后保持；卡包删除后自动回退到全部。
- **Anki 兼容的带进度迁移**（v1.1.0）：
  - **导出**：设置 → 备份 →「导出 Anki 兼容包 .apkg」，或包设置 → 备份 →「导出这个卡包的 .apkg（含学习进度）」。写出官方 Anki 旧版容器（meta=2、`collection.anki21`、schema 11）与标准 `models/decks/cards/revlog`，包含到期日、间隔、ease、reps/lapses、暂停状态、复习记录，并在 `cards.data` 写入 Anki 的 FSRS 记忆状态（`s`/`d`）；媒体一并携带。
  - **官方 Anki 验证**：用官方 `anki` Python 后端导入该包并开启 `with_scheduling=True` 时，复习卡的 type / queue / due / ivl / factor / reps / lapses 与 revlog 均保留。复现脚本见 `tools/validate_export_with_anki.py`。
  - **导入**：读取 Anki 的 `crt` 与调度列：复习卡按 Anki 的「创建日 + due 天数」还原到期时间，学习 / 重学卡还原到期时间，并解析 Anki revlog 还原统计历史；`cards.data` 有 FSRS `s`/`d` 时直接采用；新卡导入为未学。
  - **Fiche 导出包精确回导**：Fiche 导出的 `.apkg` 额外带 `fiche_progress.json`（Anki 会忽略该条目），再次导入 Fiche 时恢复精确 FSRS 状态、`suspended`、复习日志、调好的字段映射、包配置与别名；重导入已有卡片仍优先保留本机进度，日志按卡片 / 时间 / 评分去重。
  - 导入预览与完成页会显示「包含 Fiche 学习进度与字段映射」、已导入学习进度张数与复习记录条数。
- **备份与恢复**（v1.1.0）：设置 → 备份可导出可恢复的 `.zip`（`fiche.db` + `media/` + `fiche-backup.json` 清单）；「从备份恢复 .zip」先检查文件、数据库完整性与备份版本并展示卡包 / 卡片 / 复习记录数量，用户确认后整体替换数据库与媒体，替换前自动留存回滚副本，任一环节失败都会回滚并重新打开原数据。旧 schema 备份（如 v5）在恢复后自动迁移到 v6。
- **AnkiWeb / AnkiHub 迁移路径**（v1.1.0）：AnkiWeb 同步与 AnkiHub 订阅使用各自的非公开协议，Fiche **不保存账号密码、不伪装成同步客户端**。设置中提供「AnkiWeb / AnkiHub」卡片：可导入来自 AnkiWeb / AnkiHub 的兼容 `.apkg` 还原进度，并给出一键导出带进度 `.apkg` → 在 Anki / AnkiDroid 导入（勾选包含调度信息）→ 同步到 AnkiWeb 的桥接流程，以及官网入口。详见 [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md)。
- **选择题**（v1.1.0）：新增 `选择题` 版式，自动识别常见卡组结构：单个 `Options` 字段（换行 / `<br>` 分隔，正确项以 `*` / `✓` / `[x]` 等标记）、`Options` + `Correct Answer` / `Answers`（字母、完整选项文本、`0/1` 位掩码）、或独立选项字段 `A..J` / `Option 1..N` + 答案字段。学习页先点选（支持多选）→「提交答案」即时判分并展示正确项与解析 → 再用 FSRS-6 四键评分；卡片库详情显示正确选项。识别失败自动回退普通版式。调研样本与分析见 [docs/mcq-analysis.md](docs/mcq-analysis.md)。
- **README 多语言、勋章与 CI/CD**（v1.1.0）：README 开头加入 GPL-3.0 许可勋章、官方 `powered by dsh` 勋章与 CI 状态勋章；提供 [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md) 三份完整翻译；GitHub Actions 自动运行全部单测、构建 debug APK，并在推送 `v*` 标签时用 Secrets 签名发布 Release APK。
- **导入 `.apkg`**：支持现代官方导出（`collection.anki21b`，schema 18）、旧版官方导出（`collection.anki21`）、第三方导出（genanki 等，`collection.anki2`）。导入预览列出包格式、卡组、笔记类型、字段自动匹配结果（未匹配字段自动建为自定义字段）；同一个卡包且原始字段没变时，重导入**沿用已保存的字段映射**。按 `guid` 去重：重导入只更新正文，**保留已有复习进度**；媒体解压带目录穿越防护。
- **卡包 → 卡册 → 卡组**（v0.7.0）
  - 卡组路径里包名下的第一层子文件夹就是**卡册**（例如 `西语速通 ELE A1A2::A1`、`::A2`）；主页按三级展示，卡包与卡册都可以独立折叠，折叠状态持久化，下次打开保持一致。
  - 只有一层直属卡组的包不显示多余层级；卡册内卡组缩进显示卡册内路径，名字保持叶子名。
  - **卡包重命名**：主页包行 → 设置 → 「重命名」。只改 Fiche 里的显示名称，不改卡组路径，学习进度、包配置与导入去重都不受影响；包设置里会标注「原始名称」；留空或点「恢复原名」即恢复；重新导入同一个 `.apkg` 仍会归到这个卡包。
  - **自动定位最新到期**：冷启动时在**已经复习过**的到期卡片里找到最新到期的一张，自动展开它所在的卡包与卡册并滚动到对应卡组，卡组卡上标注「最新到期」徽标；从没学过的卡组（全是新卡）不会出现这个标记。从学习页、包设置、卡片库返回主页时保持原来的滚动位置。
- **字段模型与一对一映射**（v0.8.0）
  - 13 个内置分类：6 个固定角色（`词条 / 释义 / 翻译 / 例句 / 读音 / 图片`）+ 7 个附加分类（`词性 / 同义词 / 反义词 / 搭配 / 词形 / 词源 / 备注`）；v0.6 的「附加」类已移除。
  - **导入自动匹配，一对一映射**：每个原始字段恰好映射到一个目标——一个内置分类、一个自定义字段，或「未使用」。内置分类和自定义字段都不会被两个原始字段共用。
  - 导入时按别名打分自动匹配内置分类：匹配上的字段保留；**剩下没匹配到的字段全部自动新建为同名的自定义字段**（如「例句译文」「原形」「不规则变化」「来源」各自独立成段）；若一个词条都没匹配上，则把第一个未使用字段设为词条。
  - **在包设置里直接调整**：「卡面与答案字段」下分「卡面显示」「答案显示」两块，每块再分「内置字段」与「自定义字段」两组；**点按**字段切换它是否显示在这一面，**长按**字段打开单个字段的映射编辑：改成其他内置分类、改成自定义字段（可起显示名称）、或删除映射。被占用的内置分类会互换（当前也是内置字段时）或把对方置为未使用。
  - 「＋ 新增自定义字段」可直接选择任一原始字段建为自定义字段；删除映射的原始字段收在「已删除的字段」区，点按即可恢复。删除映射不会删掉导入的原始字段数据。
  - 多个笔记类型可在包设置顶部切换；应用映射后按 `notes.raw_fields` 重写该笔记类型的正文，**卡片与复习进度不变**。
- **版式**：`词汇卡` / `问答卡` / `填空卡` / `选择题` / `字段卡`（兜底全字段列表）。
- **包设置**（主页包行右侧「设置」）：学习顺序（按顺序 / 打乱）、学习方向（看词想义 / 看义想词）、卡面与答案字段（自定义显示开关、版式切换、长按编辑映射、新增自定义字段）、备份（导出单包带进度 `.apkg`）、危险操作 → 删除卡包。
- **复习**：FSRS-6 排程（与 py-fsrs 对齐，有黄金序列单测）；四键评分（重来 / 困难 / 良好 / 简单）带间隔预览；自定义评分间隔（分钟 / 小时 / 天）；卡组左滑「↻ 重置 / ✓ 已学会」。
- **统计**（v0.10.0，底部导航「统计」）：
  - **今日**：今日新学（第一次复习发生在今天的卡片数）、今日复习（此前已学过、今天再次复习的卡片数）、连续学习天数；下方列今日评分次数、现在待复习、待学新卡、累计已学 / 累计评分。
  - **未来复习预测**：按已学卡片的下一次到期时间汇总今天起 7 / 14 / 30 天里每天要复习多少张（柱状图，已过期的计入今天）；待学新卡（从未复习的卡）另计张数，不混进预测，开始学习后才会进入排程。
  - **学习曲线**：近 7 / 14 / 30 天每日「新学 / 复习」双折线图（Canvas 绘制，随浅色 / 深色主题配色）；同一天同一张卡只记一次，评分次数单独统计。
  - 全部在本机由纯函数 `StudyStatsCalculator` 从 `revlogs` 与 `cards.due / last_review` 计算，不额外写数据库、不联网。
- **多语言界面**（v1.0.0）：内置简体中文 / English / Français / Русский / Español 五套界面文案，「设置 → 语言」可切换或「跟随系统」（按系统语言匹配，未知语言回退英文）；卡片上的内置字段标题、评分按钮与间隔预览、更新检查与下载的报错也随语言切换；界面文案统一使用「卡组」。
- **浅色 / 深色独立主题色**（v1.0.0）：「设置 → 外观」里可分别选择浅色与深色模式的主题色（靛蓝 / 青绿 / 翠绿 / 琥珀 / 玫红 / 紫罗兰 / 天蓝），由 `ThemePalette` 从种子色推导整套 Material 3 配色（primary / container / surface / outline 等）；「跟随系统」时随明暗自动使用对应的主题色。
- **删除卡包**（v0.8.0）：包设置 → 危险操作 → 「删除这个卡包」，二次确认后永久删除该包下的所有卡册、卡组、笔记、卡片、复习记录，以及该包的重命名、字段映射、显示设置与折叠状态；其他卡包与全局设置不受影响，媒体文件不自动清理。
- **卡片库（只读，v0.9.0）**：搜索（词条 / 释义 / 翻译 / 例句 / 附加字段 / 标签）；按卡包 → 卡组折叠浏览卡组与笔记；点按笔记打开**只读「卡片详情」**：按当前卡包设置渲染每一张卡片的卡面与答案，并显示学习状态。不提供编辑笔记、删除笔记或重置单卡进度——内容修改请回到 Anki 等工具编辑后重新导入（已学进度保留）。
- **导入按钮自动隐藏**（v0.9.0）：主页右下角的「导入 .apkg」在列表向下滚动时自动收起，向上滚动或回到顶部时重新出现；空状态只保留居中的「选择 .apkg 文件」按钮。
- **外观**：跟随系统 / 浅色 / 深色；**自定义字体**（`.ttf` / `.otf`）可**分别选择作用于应用界面或卡片内容**（两个独立开关，默认都开启；都关时保持字体但按系统默认显示）；字体损坏或无法解析时自动回退系统默认字体并提示。
- **本机数据**：导出 / 恢复备份 `.zip`、清空全部数据（保留主题、字体、评分间隔与包设置）。
- **下载与更新**：设置 → 关于与更新（位于「危险操作」上方）→ 「下载与更新」。手动检查 GitHub Releases 最新版本、应用内下载 `.apk`、引导安装；附仓库地址与发布页入口。**GitHub 直连失败或限流时自动改用备用镜像**（`gh-proxy.org` / `gh-proxy.com` / `ghfile.geekertao.top`），检查更新与下载 APK 都会自动回退，界面会标明「已通过备用镜像获取更新信息」/「· 备用镜像」。同一张卡片上有「给 Fiche 点 Star」按钮（交给系统浏览器打开 GitHub 仓库），文案写着「点点Star谢谢喵」。

## 能力边界

这一节说明 Fiche 明确**不做**或**不保证**的事，避免误解。

### 导入与渲染

| 项目 | 说明 |
| --- | --- |
| 模板 / CSS / JS | **完全不使用**。Anki 笔记模板（Front/Back Template）与样式表在导入时被忽略，卡片由 Fiche 根据字段映射与版式重新排版，不是 Anki 卡片的像素级复刻。 |
| 模板逻辑 | 不执行 Anki 的条件模板（`{{#Field}}`）、过滤器（`{{cloze:...}}` 之外）与自定义脚本。 |
| 一个笔记类型多种模板 | 合并为同一种版式；`ord` 仅用于填空卡选择挖空序号。 |
| 笔记类型 | 仅保存**已导入笔记**用到的笔记类型；未导入的卡组/笔记类型/模板不会出现在 Fiche 中。 |
| HTML 降级 | 只保留语义子集：段落、标题、粗体 / 斜体、列表、引用、代码、图片、换行；`[sound:]` 抽成音频区；LaTeX 以等宽文本显示；未知标签、脚本、内联样式丢弃。 |
| 媒体 | 提取并显示图片与音频；其他媒体类型只保存不展示。 |
| 图片遮挡（Image Occlusion） | 没有专门支持，按普通字段 / 图片处理。 |
| 选择题 | 支持常见字段约定的原生作答与即时判分；不执行模板 JS、不随机选项顺序、选项按纯文本呈现，不实现部分得分；私有约定无法识别时自动回退普通版式（见 [docs/mcq-analysis.md](docs/mcq-analysis.md)）。 |
| `.colpkg`（Anki 集合备份） | **不保证支持**；请使用导出的 `.apkg` 卡组包。 |
| 超大包 | 解析在手机内存中进行，未针对数百 MB 级的包做流式优化。 |

### 排程与复习

| 项目 | 说明 |
| --- | --- |
| 调度算法 | 导入后所有卡片由 Fiche 内置的 **FSRS-6** 安排复习。Anki 的复习到期日（`crt` + `due` 天）、学习到期时间、`reps/lapses` 与暂停状态会被还原；有 `cards.data` 的 FSRS `s`/`d` 时直接采用，否则由 `ivl` 与 ease 近似稳定度 / 难度。导入后 Fiche 继续用自带 FSRS-6 排程，之后与 Anki 的到期时间**不保证一致**。 |
| 回写 | 支持导出 **Anki 兼容 `.apkg`**（含调度列、FSRS 记忆状态 `cards.data`、revlog 与媒体），可导入 Anki / AnkiDroid 并同步到 AnkiWeb；不做 AnkiWeb 自动同步、不做 AnkiHub 登录，也不直接回写本机已有的 Anki 集合。 |
| 卡组选项 | 不读取 Anki 的每日新卡上限、复习上限、学习步骤、易度加成等卡组选项；Fiche 使用自己的 FSRS-6 默认参数与可选的固定评分间隔。 |
| 筛选卡组 / 动态卡组 | 只作为普通卡组导入，不重新计算筛选条件。 |
| 笔记编辑 | 卡片库只读：可以搜索和浏览卡片，但不能在应用内修改笔记正文、标签或重置单卡进度；需要修改时请回到 Anki 等工具编辑后重新导入（已学进度保留）。 |
| 笔记类型 / 卡组管理 | 不支持在应用内新建卡组、移动卡片、合并卡组；卡组结构来自导入的 `.apkg`。 |
| 备份恢复 | 支持 `.zip` 导出与恢复（数据库 + 媒体 + 清单）；恢复会整体替换本机全部卡包、进度、媒体与设置，需二次确认，失败时回滚。备份**不包含自定义字体文件**与已下载 APK；不实现自动云备份。 |
| AnkiWeb / AnkiHub | 不实现账号登录、自动同步或共享卡组订阅（两者均无面向第三方备份的公开稳定接口）；提供带进度 `.apkg` 的双向导入导出 + 官方 Anki / AnkiDroid 桥接流程，详见 [docs/ankiweb-ankihub.md](docs/ankiweb-ankihub.md)。 |

统计口径（v1.1.0）：

- 「今日新学」= 第一次复习发生在今天的卡片数（同一天多次评分仍只算一次）；「今日复习」= 今天至少评分一次、且首次复习早于今天的卡片数；「今日评分」= 今天 `revlogs` 的行数。历史曲线按同一口径逐日聚合。
- 预测只统计已复习过（`last_review` 非空）且未暂停的卡片，按 `due` 落在哪个本机自然日计数；到期早于今天的全部归入今天；窗口之外的不显示。从未复习的新卡不计入预测，只显示「待学新卡」张数。
- 「连续」= 从今天（若今天还没复习则从昨天）往前连续有复习记录的天数；今天尚未复习不会立即断签。
- 选定单个卡包后，以上所有统计只聚合该卡包下卡组（`包名` 与 `包名::…`）的卡片与日志；选「全部卡包」时为全局。

### 字段映射与自定义字段

- 别名猜测只是便利：英文别名按长度 ≥ 4、中文别名长度 ≥ 3 才允许子串匹配；猜不准时在包设置里长按字段手动改映射即可（导入预览只展示自动匹配结果，不再提供当场编辑）。
- **严格一对一**：每个原始字段只对应一个目标（内置分类、自定义字段或未使用）；每个内置分类、每个自定义字段也至多被一个原始字段使用。把一个字段改成已被占用的内置分类时：如果它自己原来也是内置字段，两者互换；否则被占用的字段变为「未使用」。
- 自定义字段的正文保存在 `notes.extras` 中并带分类 `key`（自定义字段 id）；内置附加分类同样带 `key`（角色名）。删除映射后字段不再出现在卡片上，但原始字段值仍保存在 `notes.raw_fields`，恢复映射或改成其他目标后自动重新生成正文。
- 修改映射会立即重写该笔记类型所有笔记的字段与 `extras`（依据保存的 `raw_fields`），**卡片行与复习进度不变**。
- **schema v5 → v6 迁移**：为 `note_types` 增加 `choice_spec`、为 `notes` 增加 `choice`；旧库升级时先补列（幂等检查），再执行 v4→v5 映射迁移，已有卡片与进度不变。
- **schema v4 → v5 迁移**（旧版本升级首次打开自动执行）：旧「附加」（`EXTRA`）字段与未被禁用/未删除的自定义字段全部转为各自独立的自定义字段；被禁用的内置分类、被删除的自定义字段以及禁用后的 `EXTRA` 变为「未使用」；重复映射到同一内置分类的字段（第一个除外）转为自定义字段；`package_config` 的卡面/答案 key 同步改写为新自定义字段 id，旧笔记的 `extras` 按新映射重写。v4 的自定义字段显示名（如 `Conjugacion`）会保留。
- **删除卡包**会删除该包的全部卡组、卡片、复习记录、孤立笔记、`note_types`、包配置与重命名别名，并清理主页折叠状态；解压出来的媒体文件与全局设置（主题、字体、评分间隔）保留。

### 字体与外观

- 字体文件上限 32 MB，只支持 `.ttf` / `.ttc` / `.otf` 容器；变量字体、彩色字体未专门验证。
- 字体无法解析时**自动回退为系统默认字体**并提示，不会导致应用崩溃。
- 自定义字体的作用范围分两个独立开关：**应用界面**（标题、按钮、列表等）与**卡片内容**（学习卡片正反面正文）。设置页会显示当前字体与「已应用于：应用界面与卡片内容 / 仅应用界面 / 仅卡片内容 / 尚未应用」。
- 个别文本（如 Emoji、图标字形，或自定义字体缺少的 CJK 等字形）仍由系统回退字体显示。

### 网络、隐私与更新

- **默认完全离线**：除「下载与更新」页外，应用不发起任何网络请求（Manifest 中声明了 `INTERNET` 权限，仅用于检查更新与下载 APK）。
- 检查更新默认访问 `api.github.com/repos/mlkgrnt/Fiche/releases/latest`；下载默认访问 Release 附件地址；设置页的「给Fiche点Star」、更新页的仓库 / 发布页按钮只是交给系统浏览器打开，应用本身不请求这些地址。
- **备用镜像兜底**：直连 GitHub 失败（HTTP 非 2xx、限流 403、连接超时、DNS 失败、内容无法解析）时，按顺序改走 `https://gh-proxy.org/`、`https://gh-proxy.com/`、`https://ghfile.geekertao.top/` 这三个第三方反代（把原始 GitHub 地址原样拼在镜像前缀后面），第一个成功即返回。检查更新与下载 APK 各自独立回退；全部失败时提示「GitHub 与备用镜像均不可用」。镜像由第三方运营，Fiche 只发送公开的 Release 请求，不携带账号、设备信息或用户数据，但请求本身会经过镜像服务器。仓库还没有发布任何 Release（HTTP 404）属于确定结论，不会回退镜像。
- **不自动检查更新**，也不后台下载；没有联网统计、埋点、账号或广告（「统计」页只读取本机复习记录，不联网也不上传）。
- 更新只识别 Release 中**第一个 `.apk` 附件**，不支持增量更新；安装需要用户允许 Fiche「安装未知应用」。
- 正式版使用固定发布密钥签名；**debug 构建与正式版签名不同，不能互相覆盖安装**。卸载应用会同时删除本机全部数据（卡组、进度、字体）。
- 版本比较只比较点分数字段，忽略 `-rc` / `-beta` 等预发布后缀（`v0.6.0` 与 `0.6.0-rc.1` 视为同一版本）。

### 卡包、卡册与重命名

- **卡册**只是 Fiche 对卡组路径的展示分组：包名之后的第一段就是卡册（`包::卡册::…卡组`）。不会改名、移动或合并导入的卡组，也不改变 Anki 里的任何结构；包下只有直属卡组、没有子文件夹时不会凭空产生卡册。
- **重命名**只保存显示别名（`meta` 表 `package_alias:<原始包名>`），`decks.name` 与完整卡组路径保持原样；因此导出备份、学习进度、包配置、字段映射与重导入去重都以原始包名为准。别名可以随时改回原名或清除。
- 冷启动的「最新到期」只统计**已经复习过**（`last_review` 非空）的未暂停到期卡，按 `due` 倒序取最新一张所在卡组；新卡和刚重置的卡不算（它们的 `due` 只是导入 / 重置时间），所以从没学过的卡组不会出现「最新到期」；若没有符合条件的卡片则停在列表顶部不滚动。折叠状态与别名都只存在本机。
- 从学习页返回保持滚动位置依赖主页列表实例在本次进程生命周期内保持存活；应用被系统回收后重新启动会回到冷启动逻辑（定位到最新到期卡组）。
- **删除卡包不可恢复**：确认对话框会列出该包的卡组数与卡片数；删除后原始包名即释放，重新导入同一个 `.apkg` 会得到全新的卡组与新卡进度。删除不会清理已解压的媒体文件，也不影响其他卡包。

### 平台

- 仅 Android 13（API 33）及以上；没有 iOS、桌面或网页版。
- 应用界面内置简体中文 / English / Français / Русский / Español 五种语言（默认跟随系统，可随时切换）；学习内容的语言取决于导入的卡组。

## 下载与安装

1. 前往 [Releases](https://github.com/mlkgrnt/Fiche/releases) 下载最新 `fiche-x.y.z.apk`。
2. 在手机上允许浏览器 / 文件管理器「安装未知应用」，点击 APK 安装。
3. 首次打开后在主页点「选择 .apkg 文件」；已有卡组时点右下角「导入 .apkg」（按钮在向下滚动列表时自动收起，向上滚动或回到顶部时重新出现），从系统文件选择器里选包即可。

升级：已安装旧版本时，在旧版本内打开「设置 → 关于与更新 → 下载与更新」，或直接安装新版 APK 覆盖；**卡组与复习进度会保留**。

## `.apkg` 支持范围

| 形态 | 识别依据 | 支持 |
| --- | --- | --- |
| 现代官方导出（meta=3） | `collection.anki21b`（zstd）+ schema 18 表 | 笔记类型 / 模板 / CSS、卡组、笔记、卡片、媒体清单（protobuf）+ 按 SHA-1 匹配压缩条目 |
| 旧版官方导出（meta=2） | `collection.anki21`（或 `anki2`）+ `col.models/decks` JSON | 同上，媒体用 JSON 映射 |
| 第三方导出（genanki 等） | `collection.anki2`，无 `meta` | 同上 |

实现要点：

- 手写最小 protobuf wire 解码（`ProtoReader`），不引入 AGPL 的 `.proto` 生成代码。
- zstd 解压用 `com.qyntrax:unzstd`（纯 Java，`VarHandle`，要求 API 33+ → 因此 minSdk 33）。
- SQLite 仅在测试期用 `sqlite-jdbc`；应用内使用框架 SQLite（`AndroidSqlDriver`）。
- schema 18 表带 Anki 自定义 `COLLATE unicase`：解析前在临时副本上改写 `sqlite_master` 去掉该排序规则。
- 卡组名里的 `\x1f` 分层分隔符规范化为 `::`。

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
| （自定义） | `CustomField(id, label)` | 附加（带 `key`） | 导入时未匹配内置分类的原始字段自动建成，或由用户手动新增；名字默认取原始字段名，可改名；每个自定义字段独立成段、可单独开关 |

补充说明：

- 原始字段的目标 `FieldTarget` 有三种：`BuiltIn(role)`（内置分类）、`Custom(id)`（自定义字段）、`Unused`（未映射 / 已删除）。没有「禁用」概念：删除映射即 `Unused`，可随时恢复或改映射为其他内置分类 / 自定义字段。
- 默认版式（未启用自定义显示字段时）：词汇卡「看词想义」正面 = 词条 + 读音 + 词性，答案 = 释义 / 翻译 / 例句 / 搭配 / 同义词 / 反义词 / 词形 / 词源 / 备注 + 全部自定义字段，图片始终最后；其他版式按角色固定位置或按字段顺序列出。
- 数据库 `note_types.roles` 以 token 数组保存映射：内置分类存角色名，自定义字段存 `custom:<id>`，未使用存空字符串 `""`；`note_types.custom_fields` 存 `[{"id","label"}]` 定义；`note_types.disabled` 列保留但恒为 `{}`（仅用于兼容旧库）。
- 自定义字段 id 由原始字段名生成（`cf_` + 清洗后的字段名，冲突时加 `_2`、`_3`…），后续改名不会改变 id，所以笔记 `extras` 的 `key` 与包配置的显示勾选不会失效。
- 渲染器（`CardRenderer`）不再有单独的「附加」段：自定义字段段以字段显示名为小标题；内置附加分类按角色顺序排版。

## 工程结构

```
app/     Android 应用（Compose + Material3）
  data/    FicheDb / FicheMigration（v4→v5 迁移）/ AndroidSqlDriver / FicheStore / Domain / PackageImporter / StudyStats（统计纯计算）
           AnkiTransfer（Anki 调度映射、Fiche 扩展编解码、PackageExporter）/ BackupArchive / BackupManager
  ui/      FicheApp（导航 + 主题）/ FicheController（状态机）/ 各 Screen（含 StatsScreen）/ Blocks / FieldMappingDialogs
  ui/theme/Theme（MaterialTheme + 卡片排版 LocalCardTypography）、CustomFont（字体加载、回退与 FontScope）
  update/  Updater（GitHub Releases 检查、解析、APK 下载与备用镜像回退）
  src/test/ UpdaterTest、HomeGroupingTest、FieldMappingStoreTest、StudyStatsTest、StringsTest、
            ThemePaletteTest、AnkiTransferTest（进度映射 / 扩展编解码）、BackupArchiveTest（备份校验 / 路径穿越）
apkg/    纯 JVM 的 .apkg 解析 + 导出模块（ProtoReader、zstd 媒体、Anki 旧版 schema 11 导出，无 Android 依赖）
srs/     纯 JVM 的 FSRS-6 调度器（与 py-fsrs 对齐，黄金序列单测）
render/  纯 JVM 的降级 HTML 解析 + 字段映射猜测 / 一对一映射模型 + 五种版式（含选择题 ChoiceParser，jsoup）
docs/    图标源文件、界面截图、AnkiWeb / AnkiHub 边界说明（ankiweb-ankihub.md）、选择题样本分析（mcq-analysis.md）
samples/ 生成的测试卡组脚本与社区真实样本（samples/community/mcq 为 CC-BY-4.0 选择题样本，附 ATTRIBUTION.md）
tools/   validate_export_with_anki.py（用官方 Anki 后端验证导出包）
.github/workflows/ CI（单测 + Debug APK）与 Release APK（v* 标签签名发布）
research/ 早期开源方案与竞品调研（不参与构建）
gradle/libs.versions.toml 版本清单
```

## 数据与存储

- 本地 SQLite（`FicheDb`，schema **v6**）：`decks` / `notes`（含 `raw_fields`、`choice`）/ `note_types`（含 `roles`、`custom_fields`、`disabled`、`choice_spec`）/ `cards` / `revlogs` / `meta`。
- `meta` 里保存：主题、自定义字体名与字体作用范围（`font_use_ui` / `font_use_cards`，`"0"` 为关闭，缺省开启）、评分间隔、包配置（`package_config:<包名>`）、主页折叠状态（`home_expanded` 卡包、`home_expanded_volumes` 卡册）、卡包显示别名（`package_alias:<包名>`）、统计 / 卡片库所选卡包（`stats_package` / `browse_package`，空字符串表示全部）等。
- Fiche 导出的 `.apkg` 在标准 zip 条目之外增加 `fiche_progress.json`，记录精确 FSRS 状态、复习日志、字段映射（含选择结构）、包配置与别名；Anki 会忽略该条目。备份 `.zip` 包含 `fiche.db`、`media/<文件名>` 与 `fiche-backup.json` 清单。
- 从 v4 升级到 v5 时由 `FicheMigration.v4ToV5` 自动迁移：`note_types` 的 `EXTRA` / 旧自定义映射 / 被禁用分类转换为「内置 + 自定义 + 未使用」的一对一映射并回写 `roles`、`custom_fields`、`disabled="{}"`；按 `raw_fields` 重写笔记正文与 `extras` key；同步改写 `package_config` 中的旧 key。已有数据与复习进度保留。
- 从 v3 升级到 v4 时自动 `ALTER TABLE note_types` 增加 `custom_fields`、`disabled` 两列。
- 「统计」页不新增任何表：直接聚合 `revlogs`（按本机时区自然日分组，新学 / 复习 / 评分次数）与 `cards.due / last_review`（已学未暂停卡片的下次到期、待学新卡数）。
- 应用私有目录存储，不申请存储权限；备份导出通过系统文件选择器写到用户指定位置。

## 构建与测试

环境：JDK 17，Android SDK（`local.properties` 指向 SDK 路径），Gradle 8.13（wrapper）。

```bash
./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest   # 单测 87 个
./gradlew :app:assembleDebug                                        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease                                      # 需要 keystore.properties，见下
```

单元测试分布（共 87 个，全部通过）：

| 模块 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `:apkg` | 7 | 现代 / 旧版 / 第三方 `.apkg` 解析、zstd 与 protobuf 媒体清单、`ProtoReader`、Anki 兼容导出往返（调度 / revlog / 媒体） |
| `:srs` | 6 | FSRS-6 与 py-fsrs 黄金序列对齐、四键评分、状态流转 |
| `:render` | 26 | 降级 HTML、字段自动匹配与一对一映射、长按改映射 / 互换 / 未使用 / 恢复、自定义卡面、反向、填空，以及 `ChoiceTest`（5：星标 / 答案文本 / 字母答案 / 位掩码多选、非法回退） |
| `:app` | 48 | 原有 39 项：`UpdaterTest`（12：版本比较、User-Agent、仓库常量、镜像地址拼接、检查更新与下载的回退 / 直连成功 / 404 不回退 / 全部失败）；`HomeGroupingTest`（5：路径拆分、卡册分组、直属卡组与卡册共存、单卡组包、排序）；`FieldMappingStoreTest`（7：映射编解码与悬空目标修复、extras 与旧 `EXTRA` 兼容、v4→v5 映射 / 禁用 / 重复角色迁移、`package_config` 迁移）；`StudyStatsTest`（6：今日新学 / 复习 / 评分次数区分、预测桶与逾期归并、范围截断、连续天数、历史窗口补零、同日多次复习计数）；`StringsTest`（6：五语言注册与完整性、各语言间隔格式、跟随系统匹配与回退、「卡组」文案统一）；`ThemePaletteTest`（3：明暗色调关系、主题色互异、on-color 对比度）；新增 `AnkiTransferTest`（6：Anki 到期 / 学习状态 / revlog 映射、导出调度约定、扩展编解码、选择结构存储编解码）与 `BackupArchiveTest`（3：清单与数据库校验、拒绝损坏 / 更新版本 / 不完整 schema、媒体路径穿越防护） |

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

## CI/CD

- **CI（[.github/workflows/ci.yml](.github/workflows/ci.yml)）**：推送到 `main`、PR 与手动触发时，在 Ubuntu + JDK 17 + Android SDK 上运行 `:apkg:test`、`:srs:test`、`:render:test`、`:app:testDebugUnitTest`，随后执行 `:app:assembleDebug` 并上传 `fiche-debug-apk` 与测试报告。
- **CD（[.github/workflows/release.yml](.github/workflows/release.yml)）**：推送 `v*` 标签（例如 `v1.1.0`）时先跑全部单测，再解码签名密钥、生成 `keystore.properties`、构建签名的 `:app:assembleRelease`，将 `fiche-1.1.0.apk` 作为 Release 附件发布并生成 Release Notes。
- 在 GitHub 仓库 **Settings → Secrets and variables → Actions** 配置以下 4 个 Secret（不要把密钥文件提交到仓库）：

  | Secret | 内容 |
  | --- | --- |
  | `ANDROID_KEYSTORE_BASE64` | 发布 keystore 文件的 base64（`base64 -w0 fiche-release.keystore`） |
  | `KEYSTORE_PASSWORD` | keystore 密码 |
  | `KEY_ALIAS` | 密钥别名（如 `fiche`） |
  | `KEY_PASSWORD` | 密钥密码 |

- 缺失任意签名 Secret 时 Release 任务会明确失败，不上传未签名包。发布前建议在本地先执行 `./gradlew :apkg:test :srs:test :render:test :app:testDebugUnitTest :app:assembleDebug`。

## 版本历史

- **v1.1.0** — 统计 / 卡片库支持多卡包切换（全部 + 单包，选择持久化）；Anki 兼容的带学习进度 `.apkg` 导出（标准调度列、`cards.data` FSRS 状态、revlog、媒体，官方 Anki 后端验证）与 Anki 导入进度还原（到期日 / 学习状态 / 日志 / FSRS 状态）；Fiche 导出附带 `fiche_progress.json` 精确回导（状态、日志、映射、配置、别名）；备份 `.zip` 支持校验、二次确认与失败回滚的恢复；新增原生选择题版式与解析器（星标 / 答案文本 / 字母 / 位掩码，多选支持）；设置内增加 AnkiWeb / AnkiHub 迁移路径与边界说明；README 加入 GPL-3.0、powered by dsh、CI 勋章及英 / 西 / 法文翻译；新增 GitHub Actions CI 与标签 Release CD；schema v6；单元测试 87 个。
- **v1.0.0** — 界面文案统一「卡组」；新增多语言界面（简体中文 / English / Français / Русский / Español，设置里切换或跟随系统，缺省文案回退英文）；新增浅色与深色模式各自独立的主题色（7 种预设，由种子色推导整套 Material 3 配色，跟随系统时按明暗自动切换）；新增 `StringsTest`、`ThemePaletteTest`（单元测试共 72 个）。
- **v0.10.0** — 新增底部导航「统计」页：今日新学 / 今日复习 / 连续天数、未来 7 / 14 / 30 天复习预测柱状图（按已学卡片 FSRS-6 到期时间，逾期归入今天，待学新卡另计）、近 7 / 14 / 30 天每日新学与复习曲线（深色 / 浅色主题自适应），全部由 `StudyStatsCalculator` 从本机 `revlogs` 与卡片到期时间计算；设置页把「关于与更新」移到「危险操作」上方，并新增「给Fiche点Star」按钮（系统浏览器打开 GitHub 仓库），文案「点点Star谢谢喵」。
- **v0.9.0** — 卡片库降级为**只读搜索与浏览**：移除单卡编辑、删除与重置进度（删除 `EditNoteScreen` 及对应数据层方法），点按笔记改为只读「卡片详情」，按当前卡包设置渲染每张卡片的卡面与答案并显示学习状态；主页「导入 .apkg」悬浮按钮随列表滚动自动隐藏（向下滚动收起，向上滚动或回到顶部恢复），空状态只保留「选择 .apkg 文件」；修复「最新到期」把从没学过的卡组也算进去的问题（现在只统计有复习记录的已到期卡片）。
- **v0.8.0** — 字段模型重构：移除内置「附加」类，改为**严格一对一映射**（导入自动匹配内置分类，未匹配字段全部自动建为同名自定义字段）；「字段映射」编辑从导入页与超长对话框移除，改为在包设置「卡面与答案字段」里分内置字段 / 自定义字段展示，**点按切换显示、长按编辑或删除单个字段的映射**，并支持新增自定义字段、从「已删除的字段」恢复；重导入同一卡包时沿用已保存映射；新增**删除单个卡包**（二次确认，清理卡组 / 笔记 / 卡片 / 复习记录 / 映射与设置）；**自定义字体可分别作用于应用界面或卡片内容**；schema v5（v4→v5 自动迁移，保留显示名与进度）；修复字段角色查找未命中时返回 -1 的问题。
- **v0.7.0** — 卡包 → 卡册 → 卡组三级层级（卡册 = 包下第一层子文件夹，可独立折叠并记住状态）；卡包重命名（仅显示别名，不改路径与进度）；学习页返回主页保持滚动位置；冷启动自动展开并定位到最新到期卡所在卡组，卡组标注「最新到期」；检查更新与下载 APK 增加备用镜像兜底（gh-proxy 等）。
- **v0.6.0** — 字段模型重构：内置 14 分类可禁用不可删 + 自定义字段（命名、改名、删除、新建、独立成段、卡面/答案分别开关）；西语「变位形式」等字段自动识别为词形；映射编辑器重做（下拉菜单 + 内置分类开关 + 自定义字段管理）；schema v4；自定义字体（界面 + 卡片，异常回退）；新图标与启动器图标；「下载与更新」页（检查更新、应用内下载 APK、安装引导、GitHub 仓库入口）。
- **v0.5.0** — 卡组左滑「↻ 重置 / ✓ 已学会」；四键统一风格与「分钟」标签；自定义评分间隔；字段映射改为下拉菜单与 14 种字段角色；schema v3。
- **v0.4.0** — 包折叠与底部导航；包设置（学习顺序 / 方向 / 自定义卡面与答案字段 / 映射调整重算正文）；卡片库改为包 → 卡组折叠；移除低信息量标语。
- **v0.3.0 / M3** — 卡片库搜索、笔记编辑 / 重置 / 删除、主题、备份导出、清空数据。
- **v0.2.0 / M2** — `:srs` / `:render` 接入应用，媒体提取，四种版式，重导入保留排程。
- **v0.1.0 / M1** — `.apkg` 解析、FSRS-6、降级渲染、SQLite 数据层、导入向导、学习页。

路线图（之后可选）：单独删除卡组；暂停 / 归档卡片；更多真实 `.apkg` 回归样本；在官方提供稳定公开接口后再考虑 AnkiWeb / AnkiHub 自动同步。

## 许可

[GPL-3.0](LICENSE)。Fiche 是独立项目，与 Anki、AnkiDroid、AnkiWeb、AnkiHub 没有隶属关系；Anki 是 Damien Elmes 的商标。README 提供 [English](README.en.md) / [Español](README.es.md) / [Français](README.fr.md) 版本。