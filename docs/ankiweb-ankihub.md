# AnkiWeb / AnkiHub 与 Fiche 的备份还原边界

调研时间：2026-12-27。

## 结论

Fiche v1.1.0 **不直接登录或同步 AnkiWeb / AnkiHub 账号**，也不把用户的 Anki 密码存进应用。
原因不是界面做不出来，而是这两个服务都没有面向第三方备份工具的公开、稳定的通用文件接口：

- **AnkiWeb**：官方同步协议（`sync.proto` 中的 `SyncLogin / SyncStatus / SyncCollection / FullUploadOrDownload` 等）
  是集合增量同步协议，客户端要维护集合的 schema、USN、tombstone、chunk 应用与全量上传/下载方向判断；
  官方论坛明确说明 AnkiWeb 的 API 不公开。AnkiWeb 网页端使用 /svc/* 接口；社区逆向发现公开共享卡组下载需要先
  调 item-info 取得一次性 download_key 再请求 download-deck，这属于未公开且可能变化的接口，不适合放进生产备份链路。
  AnkiWeb 网页导入页也不提供可由第三方可靠调用的“上传整个集合备份”接口。
- **AnkiHub**：它是社区卡组订阅/协作平台，官方入口是 Anki 桌面插件（通过 add-on 登录并订阅 deck，
  再同步到本地 Anki 集合）；其 API 针对 deck 订阅、上传、建议与媒体，不提供通用“整个 Fiche 集合备份”接口，
  也没有 AnkiDroid / 非桌面客户端可直接使用的账号同步通道。

因此，Fiche 采用**可验证的桥接流程**，而不是伪造“已同步”：

1. 在 Fiche「设置 → 备份」点击「导出 Anki 兼容包 .apkg」（或在卡包设置导出单个卡包）。导出包包含 Anki 可识别的
   调度列、`cards.data` 中的 FSRS 记忆状态（`s`/`d`）与复习日志；额外附带 `fiche_progress.json` 供 Fiche 精确回导。
2. 把该 `.apkg` 在 Anki 桌面端或 AnkiDroid 导入，**勾选「包含调度信息 / Include scheduling information」**，
   再登录 AnkiWeb 同步即可把卡片与学习进度备份到 AnkiWeb；AnkiHub 不支持个人备份，需在桌面 Anki 中安装
   AnkiHub 插件并订阅目标卡组后由插件维护，之后从 Anki 导出 `.apkg`。
3. 反向迁移时，在 Anki 桌面 / AnkiDroid 导出带进度的 `.apkg`（AnkiWeb 恢复后可在桌面端同步整套集合再导出），
   在 Fiche「设置 → AnkiWeb / AnkiHub → 导入 Anki 兼容包」导入即可还原到期时间、已学状态与复习历史。
4. 应用内也提供「打开 AnkiWeb」「打开 AnkiHub」入口，仅交给系统浏览器打开官网，不在应用内收集凭据。

## 已验证与未验证

- 已验证：Fiche 导出的旧版容器（meta=2、schema 11）能被官方 `anki` Python 后端导入；传入
  `ImportAnkiPackageOptions(with_scheduling=True, with_deck_configs=True)` 时，复习卡的 type/queue/due/ivl/factor/reps/lapses
  与 revlog 都能保留。验证脚本见 `tools/validate_export_with_anki.py`。
- 未实现：自动 AnkiWeb 增量同步、自动 AnkiHub 登录/订阅、冲突合并。需要等待官方提供稳定的公开备份/同步 API，
  或未来单独实现完整的同步客户端并明确提示冲突策略。

## 给用户的恢复路径

| 场景 | 操作 |
| --- | --- |
| Fiche → Fiche（备份/换机） | 设置 → 备份 → 导出 .zip；另一台设备 → 从备份恢复 .zip（数据库 + 媒体整体替换，有失败回滚） |
| Fiche → AnkiWeb / Anki 桌面 | 导出 Anki 兼容 .apkg → Anki / AnkiDroid 导入并勾选调度信息 → 登录 AnkiWeb 同步 |
| AnkiWeb / Anki 桌面 → Fiche | Anki 桌面导出带进度的 .apkg → Fiche 导入 Anki 兼容包 |
| AnkiHub 订阅卡组 → Fiche | 在 Anki 桌面通过 AnkiHub 插件同步卡组 → 导出 .apkg → Fiche 导入（能保留导出包里的调度与复习记录） |

