# 思考手记远程备份区

0.3.1 起，应用通过 GitHub Contents API 在 `shensunbo/think_mode` 的 `master` 分支读写 `data/thinking_mode/backup.json`。首次确认上传时自动创建文件，不需要占位文件。

- **仓库公开。** 所有记录、正文、矩阵、关联和提醒时间都以明文保存，任何人都可查看，Git 历史会保留旧版本。
- 上传需要配置 GitHub 令牌，下载和恢复无需令牌或备份密码。令牌用 Android Keystore 保护，保留在手机端。
- 文件与本地导出的版本 1 JSON 通用，最多 8 MiB、5,000 篇。更新时校验备份文件的原 SHA，遇到冲突请重新预览。
- 0.3.0 的 `backup.enc` 保持原样。远端尚无 JSON 时，可点「下载并预览」再选「恢复旧版加密备份」，输入原密码预览。恢复只替换本地数据，公开上传需另行确认。

[应用设置说明](../../readme.md) · [GitHub Contents API](https://docs.github.com/en/rest/repos/contents)
