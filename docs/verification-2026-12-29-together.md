# 一起决定 · 0.4.0 验收

2026-12-29 在 vivo X100s Pro 上从 0.3.1 原包覆盖升级，保留同一应用 ID 和签名。真机宽高 1260 × 2800，显示密度 616 dpi，字体缩放 1.12。全程未卸载、清空应用数据或调用远程备份。

## 验收结果

| 项目 | 实测结果 |
| --- | --- |
| [首页](screenshots/together/together-final-home.png) 与 [设置](screenshots/together/together-final-setup.png) | 随手记下方可进入。人数可调，已修改昵称并在交接页看到新昵称。 |
| [轮流淘汰](screenshots/together/together-elimination.png) | 6 项临时排除 3 项，轮到不同参与人确认。验证最终结果、撤销上轮、重新选择。 |
| [单手机交接](screenshots/together/together-pass2.png) | 3 人分别完成评分，第二位接手时看不到第一位评分。所有人提交后才共同揭晓。 |
| [评分](screenshots/together/together-tie.png) | 火锅 10、4、10 分，烧烤 7、7、7 分，日料一人不接受。总分推荐火锅，最低分和最大遗憾推荐烧烤。调整后另测两项总分均为 24 分，保留并列，能从中抽一项。 |
| [随机选择](screenshots/together/together-final-draw.png) | 在入选项中抽选，重抽显示次数。验证打开手记草稿，未保存测试手记。 |
| [常用选项池](screenshots/together/together-pool-restart.png) | 保存 3 项自定义池，停止应用、冷启动后重新选用，确认仅包含入选项。已通过应用界面删除本次测试池。 |

初次验收后缩短了评分规则标签，将人数调节移到选择方式旁，并增加了重抽次数。最终包再次覆盖安装，复测首页、改昵称、三人评分、并列抽选及随机重抽。测试前后本机 thought_records.json 文件 SHA-256 相同。设备安装包与本地 APK 的 SHA-256 一致，为 `28c850bd1cc6c4a45a071c2344f78558bd6dbf1415396bf7b379fb76375f5c14`。

## 构建与自动验证

- assembleDebug、testDebugUnitTest 和 lintDebug 已通过。共 30 项测试，包含 8 项共同决策测试。Lint 为 0 错误、8 警告、1 提示。
- 测试涵盖 8 人 × 20 项评分、500 次随机抽选、轮换与撤销、空选项和重复项、全员否决、并列、不同计分规则及状态序列化。
- 构建限制为 2 个 worker、1,800 MiB JVM 堆、240 秒。最终构建用时 45 秒，time 记录最大 RSS 1,543,328 KiB，非并发进程合计值。真机脚本仅串行操作指定设备，单帧输入限制 16 MiB，无常驻采集器。未进行长时压力、极端字号、慢存储及进程异常终止时未保存进度的测试。
- 自定义池保存在本机独立偏好文件，未加入手记 JSON。只有主动保存的结果草稿作为普通手记进入备份。已提交评分在揭晓后可见，交接隐藏仅用于避免提前看到他人选择。
