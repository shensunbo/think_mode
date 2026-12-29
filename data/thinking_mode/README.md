# 思考手记远程备份区

0.3.1 起，应用通过 GitHub Contents API 在 `shensunbo/think_mode` 的 `master` 分支读写 `data/thinking_mode/backup.json`。首次确认上传时自动创建文件，不需要占位文件。

- **仓库公开。** 手记正文、矩阵、关联、提醒时间及自定义选项池都以明文保存，任何人都可查看，Git 历史会保留旧版本。
- 上传需要配置 GitHub 令牌，下载和恢复无需令牌或备份密码。令牌用 Android Keystore 保护，保留在手机端。
- 0.5.0 开始使用版本 2 JSON，包含手记和最多 24 组自定义选项池。恢复旧版 JSON 时保留本机选项池。旧客户端需升级后才能读取版本 2。备份最多 8 MiB、5,000 篇。更新时校验备份文件的原 SHA，遇到冲突请重新预览。
- 共同决策历史、参与人昵称、协商内容和满意度复盘保存在本机独立文件中，未加入公开备份。主动转换成手记并保存的内容按普通手记处理。
- 0.3.0 的 `backup.enc` 保持原样。远端尚无 JSON 时，可点「下载并预览」再选「恢复旧版加密备份」，输入原密码预览。恢复只替换本地数据，公开上传需另行确认。

[应用设置说明](../../readme.md) · [GitHub Contents API](https://docs.github.com/en/rest/repos/contents)
