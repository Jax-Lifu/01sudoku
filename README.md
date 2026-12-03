# 01数独 · 01sudoku Monorepo

基于 **Rust 核心算法 Workspace**（纯算法库 `sudoku-core` + Android JNI 桥接 `sudoku-jni`）与 **Jetpack Compose (Material 3)** 构建的多尺寸数独 Monorepo。

## 核心特性

1. **标准矩形宫与可选锯齿宫（4×4 ~ 9×9）**
   - 游玩中心默认提供标准矩形宫：`4×4`（2×2 宫）、`6×6`（2×3 宫）、`8×8`（2×4 宫）、`9×9`（3×3 宫）。
   - 新局配置支持按需开启「包含锯齿宫（5×5 / 7×7）」开关，提供连通性验证的 **锯齿宫（Jigsaw Regions）**。
   - Compose 棋盘基于 `regionId` 动态绘制圆角外框与宫界线，并对相邻宫格做图着色交替底色区分。
2. **启蒙 → 大师级 5 档难度与唯一解保障**
   - 启蒙（Enlightenment）、入门（Beginner）、进阶（Intermediate）、高手（Expert）、大师（Master）。
   - Rust 位掩码 + MRV 求解器在挖洞过程中实时校验 `count_solutions == 1`，只接受能用教学技巧完整解出且最高技巧符合所选档位的题目。4×4 提供启蒙，5×5 提供启蒙至进阶，6×6 提供启蒙和入门，7×7 至 9×9 提供五档。随机生成在限定次数内未命中时，使用经过同一评分器验证的备用题（`graded_boards.rs`）。生成器保证随机种子落在正有符号 64 位整数范围内（兼容 Kotlin `Long`）。
3. **四档辅助高亮与双输入模式**
   - 顶部快捷条切换辅助高亮模式：**三色 / 灰色 / 混合 / 关闭**（默认 `THREE_COLOR`，可选 `GRAY_BLOCK`、`MIXED`、`OFF`），以及输入模式：**先选格 / 先锁数**。
   - 灰色/混合辅助模式下，聚焦任意数字时同行、同列与同宫中被排除的空格会自动灰显并禁用点击；教学模式触发时自动抑制辅助底色，避免视觉冲突。
4. **练习 / 挑战模式与实时检查 / 自由编辑模式**
   - **练习模式**：不限失误次数，支持切换 **实时检查模式（Live-Check）** 与 **自由编辑模式（Free-Edit）**。
   - **挑战模式**：限 3 次失误（`CHALLENGE_MAX_MISTAKES = 3`）并强制开启实时检查；每日挑战采用固定日期种子的 9×9 挑战模式。
   - **一键收尾（One-Tap Finish）**：设置中可选开启（默认关闭）。开启后当盘面剩余空格可完全通过 **Full-House Cascade** 纯逻辑推导填满且合法时，提供一键收尾快捷操作（不窥探答案）。
5. **对称数字键盘与完整笔记系统**
   - 数字键盘按尺寸自适应排布，奇数列/双排布局自动居中对齐，按键下方以简洁数字实时显示剩余可填数量。
   - 支持手动笔记、填数自动清除关联笔记、以及「自动笔记」生成全盘合法候选或一键隐藏/恢复显示。
6. **最优解逻辑教学引擎（`crates/sudoku-core/src/human_solver.rs`）**
   - 结合当前盘面与用户笔记按推理难度由浅入深寻找下一步最优逻辑：Full House、Naked Single、Hidden Single、Pointing、Box-Line Reduction、Naked Pair、Hidden Pair、X-Wing、XY-Wing。实时检查模式支持盘面纠错；自由编辑模式的常规提示仅基于当前盘面可推导信息。已支持技巧用尽时，可主动选择「揭示一格」。
7. **沉浸式交互反馈与离线语音**
   - 实时检查模式下误填数字会在 1.0s 抖动提示后自动清除并恢复此前笔记（挑战模式最后一次致命失误除外）；触发全屏错误红晕与短促震动反馈。
   - 通关时展示全屏烟花与彩带庆祝动效，并按难度档位（及零失误/零提示完美通关）从无重复洗牌池播放夸奖台词与音效；完成行/列/宫亦有悦耳连击反馈。
   - 内置 **18 kbps Opus `.webm` 离线语音包**：中文提供 4 套 ThinkBox 角色音色（豆包灿灿 / 阳光小新 / 温暖讲述者 / 探索向导），English / 日本語 / 한국어 各配备 1 套精选离线语音（含胜利、鼓励与通关结尾共 30 条/套），其余场景自动回退系统 `TextToSpeech`。
8. **日常体验、多语言与横竖屏适配**
   - 每日挑战日历、撤销 / 重做历史栈、暂停保留默认盘面与切后台自动暂停存档、本地战绩统计、三套护眼主题（经典白 / 护眼纸 / 深邃夜）。
   - 支持 **简体中文 / 繁體中文（HK/TW）/ English / 日本語 / 한국어**；设置页切换语言后立即全界面就地生效（含已打开的弹窗与反馈文本），并仅在中文环境下展示 4 套中文音色选择。
   - 弹窗采用自适应设计：竖屏展示抽屉式底部弹窗，横屏展示基于系统安全区与挖孔区域居中的悬浮对话框；所有弹窗标题与关闭按钮均固定于顶部，滑动内容不会遮挡关闭入口。

## Monorepo 目录结构

```text
01sudoku/
├── Cargo.toml                                # 根 Rust Workspace (sudoku-core + sudoku-jni)
├── Makefile                                  # 统一测试 / 交叉编译 / 打包 / 安装入口
├── GLOSSARY.md                               # 统一领域术语表
├── .gitignore                                # 忽略构建产物、keystore 与 docs 调试过程文件
├── AGENTS.md                                 # Monorepo 仓库级跨端规范
├── .github/workflows/
│   ├── ci.yml                                # Rust 与 Android Debug CI
│   └── release.yml                           # Tag / 手动触发的签名 Release 构建与发布
├── .agents/skills/                           # Antigravity 项目专属技能
│   ├── sudoku-jni-sync/SKILL.md              # Rust ↔ Android JNI 模型与 .so 同步流程
│   ├── sudoku-android-verify/SKILL.md        # ADB 编译安装、截图与日志排查流程
│   └── sudoku-solver-tuning/SKILL.md         # 求解器、教学梯队与拓扑调优流程
├── docs/
│   ├── architecture.md                       # Monorepo 依赖图与跨端协议说明
│   └── adr/                                  # 精简架构决策记录（ADR）
├── crates/
│   ├── sudoku-core/                          # 纯 Rust 算法核心 (rlib，零平台依赖)
│   │   ├── AGENTS.md
│   │   ├── Cargo.toml
│   │   ├── src/                              # model, regions, solver, human_solver, generator, graded_boards, engine
│   │   └── tests/                            # 集成测试 (graded_generation.rs)
│   └── sudoku-jni/                           # Android JNI FFI 桥接层 (cdylib -> libsudoku_core.so)
│       ├── Cargo.toml
│       └── src/lib.rs                        # panic 捕获与 JNI JSON 入口
├── apps/
│   └── android/                              # Android Jetpack Compose 客户端
│       ├── AGENTS.md
│       ├── app/build.gradle.kts              # Release 签名、ABI Split 与 resourceConfigurations
│       └── app/src/
│           ├── main/assets/audio/voice/      # 离线 18kbps Opus .webm 语音 (zh 4 套 + en/ja/ko)
│           ├── main/res/values*/             # 6 套多语言资源 (默认英/简中/繁中HK/TW/日/韩)
│           ├── main/java/com/flytech/sudoku/ # UI、本地化覆盖、音频反馈、ViewModel、模型、NativeBridge
│           ├── test/                         # JVM 单元测试 (SudokuRulesTest.kt, VoiceFeedbackCatalogTest.kt)
│           └── androidTest/                  # Android 仪器测试 (GameLifecycleTest.kt, VoicePersonaTest.kt)
└── tools/
    └── scripts/
        ├── build_rust_android.sh             # cargo-ndk 编译三架构 .so 脚本
        ├── build_and_install.sh              # 一键测试、编包并安装启动到 ADB 设备
        ├── generate_voice_assets.py          # Edge TTS + FFmpeg 生成 Opus .webm 离线语音包
        └── verify_apk_abis.py                # 校验 Release APK 拆分包与全量包 ABI 完整性
```

## 常用命令（Makefile）

```bash
make test                                  # 运行 Rust Workspace 全部测试
make check                                 # 检查 Rust Workspace（0 警告）
make build-jni                             # 编译三架构 .so（默认 release，支持 MODE=debug）
make build-jni-debug                       # 显式编译 Debug JNI .so
make build-jni-release                     # 显式编译 Release JNI .so
make build-android                         # 编译 Android APK（默认 debug，支持 MODE=release）
make build-debug                           # 显式编译 Android Debug APK
make build-release                         # 显式编译签名 Android Release APK（含 ABI 拆分包）
make build                                 # 完整编译 JNI .so + Android APK（支持 MODE=debug|release）
make install                               # 单设备一键测试、编译并安装启动（支持 MODE=release, SKIP_RUST=1）
make install SERIAL=<adb-serial>           # 多设备时指定 ADB 序列号安装（可用 install-debug / install-release）
make clean                                 # 清理 Rust target 与 Gradle build
```

也可以直接运行底层脚本或命令：

```bash
cargo test --workspace && cargo check --workspace
./tools/scripts/build_rust_android.sh
cd apps/android && ./gradlew :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin
cd apps/android && ./gradlew :app:assembleDebug :app:assembleRelease
python3 tools/scripts/verify_apk_abis.py apps/android/app/build/outputs/apk/release
./tools/scripts/build_and_install.sh -s <serial> --skip-rust
```

## Release 签名与 GitHub Actions

- **本地签名与产物**：`apps/android/app/build.gradle.kts` 优先读取环境变量 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`；未设置时自动回退读取本地 `apps/android/keystore.properties`（指向 `apps/android/sudoku.jks`，两者均已加入 `.gitignore`）。Release 构建输出按版本命名的 `arm64-v8a`、`armeabi-v7a` 与 `universal` APK，并可通过 `tools/scripts/verify_apk_abis.py` 校验包内原生库完整性。
- **CI / Release**：
  - 推送或 PR 到 `main` 分支自动运行 [.github/workflows/ci.yml](.github/workflows/ci.yml)。
  - 推送版本标签（如 `v0.0.1`）会构建签名 APK 并上传到对应的 GitHub Release。在 Actions 页面从 `main` 手动运行时，签名 APK 会保存在该次运行的构建产物中。[发布工作流](.github/workflows/release.yml) 使用以下仓库 Secrets：
    - `RELEASE_KEYSTORE_BASE64`
    - `RELEASE_STORE_PASSWORD`
    - `RELEASE_KEY_ALIAS`
    - `RELEASE_KEY_PASSWORD`
