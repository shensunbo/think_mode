# 思考手记

一个用于个人决策、梳理问题与行动复盘的 Android 草稿应用。使用结构化模板自行填写，无 AI、无账号，离线使用。

## 文档

- [原始草稿](draft.md)
- [已确认需求与草稿版 Spec](docs/superpowers/specs/2026-11-04-thinking-mode-design.md)
- [实施与验证计划](docs/superpowers/plans/2026-11-04-thinking-mode.md)
- [本轮验证结果与限制](docs/verification-2026-11-04.md)

## 体验范围

内置利弊分析、加权决策矩阵、非暴力沟通、第一性原理、期望与结果复盘五个模板。
记录可保存后继续编辑；复盘可以独立创建或关联原始思考记录。
提供本地备份恢复和可选复盘提醒。最终功能与验收结果见交付时的验证记录。

这是先体验、再迭代的草稿，不包含在线同步、AI 分析或自定义模板编辑器。

## 构建与运行

系统要求：Android 15（API 35）及以上。开发环境：Java 17、Android SDK 36。
工程配置参考相邻目录的 `planApp`；此应用使用独立包名 `com.example.thinkingmode`。

配置 `local.properties` 中的 `sdk.dir` 后构建：

```bash
./gradlew :app:assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`。

```bash
adb -s <设备序列号> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <设备序列号> shell am start -n com.example.thinkingmode/.MainActivity
```

## 数据与提醒

记录保存在应用本地；卸载前请主动导出备份。备份文件为可读 JSON，请妥善保存。
复盘提醒需要允许通知，采用非精确系统提醒，可能受到省电策略影响。

## 反馈建议

先尝试记录一个真实决策和一次行动复盘，再反馈：哪些问题不好理解、哪些字段多余或缺失、哪些操作不顺手。
后续根据体验调整交互与结构，再确定重构范围。
