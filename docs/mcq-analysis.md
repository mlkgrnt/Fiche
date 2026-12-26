# 选择题卡组样本调研与通用结构

调研时间：2026-12-27。目标是为 Fiche 原生的选择题版式寻找可复用的通用结构，而不是在
Android 上运行 Anki 模板里的 JavaScript。

## 样本

| 样本 / 来源 | 许可 | 字段结构 | 正确答案约定 | 结论 |
| --- | --- | --- | --- | --- |
| [互动 · 选择题 Choice](https://github.com/RanchoNICEGUY/anki-card-templates)（本地样本见 `samples/community/mcq/interactive_choice.apkg`） | CC-BY-4.0（LC Learning / Anki 小工坊） | `Front, Options, Back, Dict` | `Options` 每行一个选项，正确项行首加 `*`；`Back` 为解析，`Dict` 为补充 | 单选项字段 + 星标的代表；不需要执行模板 JS 就能还原题面、选项和解析 |
| [Multiple Choice Note Type](https://ankiweb.net/shared/info/1859136708) / [jasonlws/anki-addon-mcnt](https://github.com/jasonlws/anki-addon-mcnt) | 开源插件/AnkiWeb 共享卡组 | `number, question, a, b, c, d, e, f, g, h, i, j, answers` | `answers` 填正确字母，逗号分隔；多个正确答案时显示为多选 | 独立选项字段（A–J）+ 字母答案 |
| [True-Anki-MCQ-Note-Template](https://github.com/anki-boi/True-Anki-MCQ-Note-Template) | MIT | `Question, Multiple Choice, Correct Answer, Extra` | `Multiple Choice` 用 `<br>` 分隔选项；`Correct Answer` 用 `<br>` 分隔正确选项的**完整文本** | 选项文本 + 多选，答案与选项文本精确匹配 |
| [anki-material-notes](https://github.com/cdmoro/anki-material-notes) | 开源 | 2–10 个选项字段；可选 `Header` / `Explanation` / `Source` | 插件设置单个/多个正确项；通过选项字段名或模板约定表示正确性 | 选项数可变、可多选；字段名约定不唯一，需要保守识别 |
| [giselaortt/anki-multiple-choice-with-12-options](https://github.com/giselaortt/anki-multiple-choice-with-12-options) | 开源 | 最多 12 个选项字段 + `Answers` | `Answers` 用 1/0 位掩码表示每个选项是否正确 | 0/1 掩码答案 |

## 抽象出的通用结构

所有样本都可以无损或近似还原为同一组语义信息：

- **题干**：问题 / 提示文本（`WORD` 角色）。
- **选项列表**：有序的 `(label, text)`；标签可以是 `A/B/C` 或来源字段的前缀，文本是该选项的纯文本。
- **正确集合**：选项下标集合；大小为 1 是单选，大于 1 是多选。判分采用全对才算对（不实现部分得分）。
- **解析 / 额外信息**：`Back`、`Extra`、`Dict`、`Explanation` 等字段在提交后显示；不参与判分。
- **来源约定**：正确性标记可能位于选项行首（`*` / `✓` / `✔` / `√` / `[x]`），也可能位于单独的答案字段中（字母、完整选项文本、逗号分隔 token、`0/1` 位掩码）。

## Fiche 的实现

- `render/Choice.kt`：纯 JVM 的 `ChoiceParser`，负责从字段名 + 一条样本值识别 `ChoiceSpec`，并把原始字段值解析为 `ChoiceContent`。无法得到至少两个选项或至少一个正确答案时返回 `null`，导入器自动回退普通版式，不会显示坏掉的答题界面。
- `FieldMapping.guess(..., sampleFields)`：在字段名别名匹配后尝试识别 `CardLayout.CHOICE`；把题干字段设为 `WORD`，把选项 / 答案字段保存为自定义字段元数据并在正文渲染中消费，不重复显示。
- `note_types.choice_spec`（schema v6）：持久化选项字段、答案字段与标签约定；`notes.choice` 保存派生出的选项与正确集合。重新应用字段映射会重建 `notes.choice`。
- 学习页：点选选项（单选切换、多选累积）→「提交答案」→ 逐项显示正确/错误 → 展示解析 → 再用 FSRS-6 四键评分。卡片库的只读详情通过 `Block.Choice` 显示正确答案。
- 导出 Anki 包时，把选择数据还原回字段，并生成简单的 Anki 模板；不导出原模板里的交互 JS，Anki 侧看到的会是普通 Q/A 或带选项字段的卡片。

## 明确的边界

- 不执行原 Anki 模板 HTML/JS/CSS；随机选项顺序（如 True-Anki-MCQ 的 JS 洗牌）、只用模板 JS 编码约定而不体现在字段中的特殊格式无法通用识别。
- 选项文本按纯文本呈现；选项内嵌图片、音视频和复杂富文本目前降级为纯文本。
- 不处理“选择所有适用项但按部分得分”的评分规则；多选必须与正确集合完全一致。
- 自动识别只覆盖上述常见字段约定；对私有约定可在后续版本扩展 `ChoiceParser`，或在包设置中选择版式（未识别的字段仍可通过手动映射变成普通字段）。

