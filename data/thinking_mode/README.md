# 思考手记远程备份区

思考手记 0.3.0 使用 `shensunbo/think_mode` 的 `master` 分支。首次在手机上确认备份后，由应用创建 `data/thinking_mode/backup.enc`。此目录不需要空备份占位文件。

- 只提交本说明和应用写入的加密文件。不要放入明文 JSON、令牌、密码、密钥或设备日志。
- 仓库公开，任何人都能下载密文，查看提交时间和文件大小。请使用密码管理器生成并保管独立长密码。旧版密文会留在 Git 历史中。
- 通过 GitHub Contents API 更新单个文件，写入时校验备份文件原 SHA。应用不会强推，其他文件的提交不要求用户重新下载仓库。
- 备份密码与 GitHub 令牌独立。令牌只在应用端通过 Android Keystore 保护，备份密码不保存。应用不提供找回密码或从丢失密码的密文恢复记录的功能。
- 下载时先验证文件、解密、校验原有版本 1 JSON 结构，预览后才可替换本地记录。本地导出的 JSON 仍为明文，不能直接改名为 backup.enc。

## 格式 TM01

文件前 32 字节依次为 ASCII 版本标记 TM01、16 字节随机盐和 12 字节随机 IV。该文件头同时作为 AES-256-GCM 附加认证数据。其后为备份密文和 16 字节认证标签。使用 PBKDF2-HMAC-SHA256 派生密钥，迭代 600,000 次。每次写入重新生成盐和 IV。明文最多 8 MiB、5,000 篇。

[应用设置说明](../../readme.md) · [GitHub Contents API](https://docs.github.com/en/rest/repos/contents) · [Android Keystore](https://developer.android.com/privacy-and-security/keystore) · [OWASP 口令派生参数参考](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html)
