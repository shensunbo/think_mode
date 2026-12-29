# 0.5.0 共同决策与备份验证

2026-12-29 在原 vivo X100s Pro 上覆盖升级 0.4.0，未卸载或重置应用。安装后冷启动 579 毫秒。3 篇原有手记所在文件在升级前、升级后和真机测试结束时的 SHA-256 相同。

## 真机验收

- [决定方式](screenshots/together-p1/together-p1-modes.png)增加轮流决策、需求协商，顶部可查看历史。
- [常用参与人](screenshots/together-p1/together-p1-star.png)完成星标、重启后回读、填入选定位置、取消星标。
- [轮流决策](screenshots/together-p1/together-p1-next.png)第一次由玩家 1 让给玩家 2。确认结果后冷启动，复用同组设置时显示上次玩家 2、本次玩家 1，次数分别为 1 次和 0 次。
- [决策历史](screenshots/together-p1/together-p1-history.png)记录问题、方式、参与人和复盘状态，重启后可打开详情并复用。本次测试记录已通过页面删除。
- [预期](screenshots/together-p1/together-p1-forecast.png)与[实际满意度](screenshots/together-p1/together-p1-saved.png)分别为 8 到 9 和 7 到 6，差值为 +1 和 −1，已验证是否愿意再参加。
- [需求协商](screenshots/together-p1/together-p1-needs.png)两人轮流填写，交接后下一人表单为空，提交后共同查看并录入候选项之外的新方案，未保存为手记。
- 设置页显示自定义选项池数量和公开上传提示。未使用私人数据实际发布备份或覆盖恢复。

## 构建与边界

- assembleDebug、testDebugUnitTest、lintDebug 通过。37 个单元测试全部通过。Lint 为 0 错误、7 警告、1 提示。
- 使用模拟 HTTP 验证只改选项池也会生成上传计划、更新 SHA、回读后内容一致跳过上传、空手记防覆盖。校验旧版 JSON 保留本地池，版本 2 恢复明确的池列表，拒绝重复或超限内容。未在真机覆盖现有数据来测试恢复，也未用真实非空 0.4.0 选项池进行迁移压测。
- 共同决策数据单独保存在应用私有文件中，上限 1,000 条历史、8 MiB、32 名常用参与人。它们不包含在手记备份中。上传前确认的手记和自定义选项池是明文公开的。
- 最终构建限制 2 个 worker、JVM 堆 1,800 MiB、240 秒，耗时 48 秒，time 报告最大 RSS 2,091,644 KiB，非并发进程总和。单设备串行验证，单帧输入上限 16 MiB，未进行长时压力、低存储、慢网或异常断电测试。
- 本地包与设备安装包 SHA-256 均为 `7773d74fa4a1c30b3ab8ca27f6e6b064c1be0bf4aadb4db9413f14cdf9f99943`。
