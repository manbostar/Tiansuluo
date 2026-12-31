# 天素罗 · 河上来了欧耶一向众

[![主分支构建状态](https://github.com/manbostar/Tiansuluo/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/manbostar/Tiansuluo/actions/workflows/build.yml)

**Minecraft Java 1.20.1　·　Forge　·　v0.43.6 群内测试**

[**下载模组 JAR**](https://github.com/manbostar/Tiansuluo/releases/download/v0.43.6/tiansuluo-1.20.1-0.43.6.jar)　｜　[观看 89 秒更新介绍](https://github.com/manbostar/Tiansuluo/releases/download/v0.43.6/Tiansuluo-tour.mp4)　｜　[全部版本](https://github.com/manbostar/Tiansuluo/releases)

![多足、巨大、侏儒、长绒和多油天素罗在林间排成一排](docs/gallery/variants.png)

> “过水门，留一碗虾米糊糊！”

这群圆滚滚的家伙能当伙伴、会挖隧道，还在河上设了关卡。要是听见它们喊着要收过路费，先看看草帽底下藏着什么。

| 河岸哨棚 | 火绳铳手 |
| --- | --- |
| ![河岸据点](docs/gallery/lookout.png) | ![持枪的水军](docs/gallery/musket.png) |
| 沿河找黄旗，顺着岸边摸到哨棚。 | 过桥前先找掩体，留心远处的枪口。 |
| **水军组头** | **地下工队** |
| ![戴着长刃兜的组头](docs/gallery/captain.png) | ![十六人工队](docs/gallery/crew.png) |
| 组头倒下后，记得听听守军怎么解释那碗糊糊。 | 分派掘进、运输和照明任务，铺出一条蓝冰船道。 |

## 第一次玩

1. 准备 Java 17 和 Minecraft 1.20.1，使用 Forge 47.4.20 或更高的 47.x 版本。
2. 把上方下载的 JAR 和对应的 GeckoLib 4.8.6 或更高的 4.x Forge 版放进同一实例的 `mods` 文件夹。可选装 Patchouli 阅读手册。
3. 升级前备份存档，移出旧版天素罗 JAR。进游戏按 **L** 看进度，按 **K** 切换简化表现。

## 从 0.38 回来，先去哪儿？

- **喜欢养成**　查谱系时看看变异和缺陷。同一只天素罗最多能带三种变异。
- **喜欢建造**　试着让工队开一条 9×5 的隧道，最长能规划 256 格。
- **喜欢探索**　去旧存档没探索过的河岸找据点。进了庄园，先找两份同庄账册，再等正午敲钟。

<details>
<summary>参与开发</summary>

## 自动构建

向 main 或 dev 推送代码、向这两个分支提交合并请求时，GitHub 会自动编译模组并检查 JAR。点击顶部徽章，选择成功的运行记录，在 Artifacts 下载测试包，解压后使用里面的 JAR。测试包保留 14 天。通过检查代表编译和文件校验成功，游戏内表现仍需实测。

## 本地开发

使用 JDK 17。在项目根目录运行 `./gradlew runClient` 启动开发客户端，运行 `./gradlew build` 打包。Windows 用户将 `./gradlew` 换成 `gradlew.bat`。成品在 `build/libs/`。如需帕秋莉手册，启动时追加 `-PwithGuide`。

## 协作

从 dev 创建功能分支，提交合并请求到 dev，验证后再合入 main。请勿上传存档、账号配置、原始录音或私人路径。
</details>
