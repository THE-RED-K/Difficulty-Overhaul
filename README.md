# Difficulty Overhaul (1.21.1 / NeoForge)

一个面向 **Minecraft NeoForge 1.21.1**（Java 21）的难度系统扩展模组，用一套可精细配置的多档模式取代原版只有 4 档（和平 / 简单 / 普通 / 困难）的难度体系，并修复原版难度缩放的若干缺陷。

> 另有同一仓库的 [1.20.1 Forge 分支](https://github.com/THE-RED-K/Difficulty-Overhaul/tree/main)：`Difficulty-Overhaul-1.20.1-Forge`，功能完全对齐，唯一差异见文末。
> mod_id：`difficulty_overhaul` ｜ 许可证：LGPL-3.0-only ｜ 构建：ModDevGradle 2.0.147 + NeoForge 21.1.251 + Parchment 映射（Java 21）

## 功能特性

- **12 种可配置难度模式**：在普通、困难之间补充了休闲、进阶、专家、大师、宗师、神明、天启、末日等档位，每档的伤害 / 血量 / 护甲倍率、怪物索敌视野、特殊事件倍率下限均可在配置文件中单独调整。
- **所有非和平模式一律判定为困难**：游戏内世界难度与 `DifficultyInstance` 都被强制为困难，使其他模组在困难模式下提供的特殊技能、装备掉落、刷怪等内容全部生效。
- **修复原版难度缩放缺陷**：原版 `DamageSource#scalesWithDifficulty()` 只检测直接实体是否为生物，导致怪物发射的弹射物（箭、火球、凋灵头颅、女巫药水等）伤害不随难度缩放。本模组补充判定“伤害造成者（施法者 / 发射者）为非玩家生物”时也放大，并在玩家受伤入口统一应用倍率。
- **伤害判定还原为普通、避免双重计算**：玩家受伤时，世界难度读取被重定为普通，使伤害完全由“原始伤害 × 当前模式倍率”单一来源决定（普通模式即与原版普通难度一致）。
- **特殊事件倍率下限（保底）**：按原版 `DifficultyInstance#getSpecialMultiplier()` 缩放的概率值（生物拾取战利品、僵尸点燃、骷髅陷阱马生成等）最终取值不低于按模式配置的下限——神明档恒满，休闲 / 和平档不做保底（随区块驻留时间自然浮动）。
- **有效难度直算项保底**：对 `getEffectiveDifficulty()` 返回值做统一的线性保底（`max(原值, 2.0 + 2.0×下限)`），使直接读取有效难度的 3 处逻辑——僵尸点燃（概率 / 秒数）、尸壳饥饿时长、骷髅陷阱马触发——与特殊事件倍率保持完全一致的下限语义，无需逐项修改。
- **僵尸概率配置化**：小僵尸概率（`baby_zombie_chance`，替换原版 `getSpawnAsBabyOdds` 固定 5% 掷骰）与僵尸鸡骑士概率（`zombie.chicken_jockey_chance`，替换原版 `finalizeSpawn` 中两处独立的 5% 掷骰）均可配置，可单独关闭。
- **覆盖式难度按钮**：替换原版选项界面与创建世界界面中的难度按钮，提供覆盖全部模式的循环按钮；极限模式（Hardcore）下仅暴露困难及以上的模式。
- **创建世界游戏规则预设**：新建 / 导入旧世界时自动为若干游戏规则设定默认值（保留背包、生物破坏、无差别愤怒等），进世界前即可在“游戏规则”界面查看并修改。
- **模式随进度自动演进**：可选地按击杀 Boss 累积难度点数，攒满 10000 点（默认即 1 个 Boss）升 1 档（和平自动禁用、末日静默失效并释放自动演进锁、难度锁定可选；点数与每档阈值均支持 1 位小数，最低 0.1 点/杀即 10 万杀一档）。
- **独立命令 `/difficultyoverhaul`**：支持全部模式名称（含原版 4 个名称）并带补全；查询对所有玩家开放，切换/`addpoints <点数>`/`trigger` 需权限 2。原版 `/difficulty` 默认**不接管**（可用 `compat.override_vanilla_difficulty_command` 开启，开启后 `/difficulty` 成为等价别名）。
- **客户端记忆**：客户端记住创建世界 / 选项界面选择的模式，作为新建世界的初始模式。
- **对外模式切换事件**：`dev.difficultyoverhaul.api` 提供 `DifficultyModeChangingEvent`（可取消，否决后整体不生效）与 `DifficultyModeChangedEvent`（已生效通知），命令、按钮、自动演进、配置热重载四条路径统一派发。
- **配置热重载联动**：手改 `config/difficulty_overhaul-common.toml` 里的 `mode` 后，世界难度、客户端记忆与事件会立即跟随，无需重进世界（此前会出现倍率已按新档、世界难度仍停在旧档的半生效状态）。
- **跨端模式同步**：登录与每次切换后由服务端下发当前模式与锁定状态（COMMON 配置本身不同步），客户端据此显示——F3 调试界面左侧会多一行 `难度模式：xxx`，非 OP 也能用 `/difficultyoverhaul` 查询。
- **自动演进触发源可扩展**：`dev.difficultyoverhaul.api.ProgressionTriggerEvent` 允许其他模组把自有 Boss 纳入演进触发（内置 `c:bosses` 标签 / 白名单判定为否时才派发；黑名单不派发；普通生物击杀开关开启时先于普通加分执行）。
- **模式按存档独立**：当前模式存入该存档的 `world/data/difficulty_overhaul.dat`，换世界不再继承上一个存档的模式；配置里的 `mode` 退化为“新世界的默认值”，旧存档首次加载时会以该值自动补写。
- **尊重原版难度锁**：锁的语义是“该世界难度不可更改”（原版通过禁用难度按钮实现）。模组**从不**自己加锁；一旦玩家锁定，本模组连自己也不再改写该世界难度——模式仍可切换，倍率 / 索敌 / 特殊倍率照常按模式生效。早期版本遗留的自动锁会在首次加载时一次性解除。
- **可取消的演进事件**：`DifficultyProgressionEvent`（可取消）在自动演进生效前派发，其他模组可阻止某一次升档。

## 难度模式

| 模式 | 键（key） | 默认伤害倍率 | 默认血量倍率 | 默认护甲倍率 | 默认索敌视野 | 默认特殊倍率下限 |
| --- | --- | --- | --- | --- | --- | --- |
| 和平 | `peaceful` | 1.0 | 1.0 | 1.0（不生成敌对生物） | 16 | 0.0 |
| 休闲 | `casual` | 0.5 | 1.0 | 1.0 | 16 | 0.0 |
| 简单 | `easy` | 0.75 | 1.0 | 1.0 | 16 | 0.125 |
| 普通 | `normal` | 1.0 | 1.0 | 1.0 | 16 | 0.25 |
| 进阶 | `advanced` | 1.25 | 1.25 | 1.25 | 20 | 0.375 |
| 困难 | `hard` | 1.5 | 1.5 | 1.5 | 24 | 0.5 |
| 专家 | `expert` | 1.75 | 1.75 | 1.75 | 28 | 0.625 |
| 大师 | `master` | 2.0 | 2.0 | 2.0 | 32 | 0.75 |
| 宗师 | `grandmaster` | 2.25 | 2.25 | 2.25 | 36 | 0.875 |
| 神明 | `god` | 2.5 | 2.5 | 2.5 | 40 | 1.0 |
| 天启 | `apocalypse` | 2.75 | 2.75 | 2.75 | 40 | 1.0 |
| 末日 | `doomsday` | 3.0 | 3.0 | 3.0 | 40 | 1.0 |

各模式的悬停介绍（原版风格）已内置中英文（`zh_cn` / `en_us`）。

- **天启**：怪物在护甲结算后受到的伤害额外 ×0.75（-25%）；穿墙索敌 + 受伤仇恨传播。
- **末日**：怪物受伤 ×0.50（-50%，替换天启的 ×0.75）；继承穿墙索敌 + 仇恨传播；所有僵尸可破门（保持原版 240 tick 破门时间，不破坏相邻方块）；取消僵尸增援的两种 -0.05 衰减；骷髅陷阱最多 5 波，每波固定 50% 概率续发。
- **所有难度**：每只僵尸最多成功召唤 3 次，随增援世代每次 -1（第 0/1/2 代上限 3/2/1 次，第 3 代起 0 次），数据随实体 NBT 保存。

## 缩放原理

- **伤害倍率**：在 `Player#hurt` 入口处、以 `invokespecial LivingEntity.hurt` 为注入点放大伤害。判定按原版 `scalesWithDifficulty()` 为真（非玩家生物造成的近战 / 魔法 / 荆棘反伤，以及爆炸、声波等 `ALWAYS` 类）再加上“造成者为非玩家生物”的弹射物修复。天然排除玩家间伤害、玩家射出的弹射物、以及摔落 / 溺水 / 窒息 / 虚空 / 饥饿等无造成者的环境伤害；TNT 自爆（无造成者）按 `ALWAYS` 保留原版放大。
- **血量与护甲倍率**：在生物 `finalizeSpawn` 完成后，直接乘以当前模式的倍率（血量随后恢复满血）。和平模式跳过，避免影响中立生物。
- **怪物索敌视野**：仅敌对生物（Monster）按当前模式的 `follow_range` 配置上调索敌距离（默认 16 即原版不增强），并刷新其 `NearestAttackableTargetGoal` 目标判定。只升不降，尊重其他模组设置的更高索敌值。
- **特殊事件倍率下限**：原版 `getSpecialMultiplier()` 在有效难度 `eff ∈ [2.0, 4.0]` 时线性映射到 `[0.0, 1.0]`。本模组在注入点对所有返回值取“原版值”与“按模式配置的下限”的较大者——神明档下限 1.0，所有概率项恒满。
- **有效难度直算项保底**：对 `getEffectiveDifficulty()` 返回值做 `max(原值, 2.0 + 2.0×下限)` 的线性映射。因为特殊倍率公式恰好把 `eff ∈ [2, 4]` 映射到 `[0, 1]`，这一保底把全部直接读取有效难度的逻辑（僵尸点燃 `eff*0.3` / `(int)eff*2` 秒、尸壳饥饿 `(int)eff*140` 条、骷髅陷阱马 `eff*0.01`）统一对齐到与特殊倍率一致的下限语义。

## 安装与构建

本仓库已包含完整构建配置，克隆后直接构建即可（需要 JDK 21）：

```bash
# 打包可发布 jar（NeoForge 官方代理 reobf 后位于 build/libs/）
./gradlew build

# 启动开发客户端 / 专用服务器
./gradlew runClient
./gradlew runServer
```

将 `build/libs/difficulty_overhaul-1.0.0-1.21.1.jar` 放入整合包 / 客户端的 `mods/` 目录即可。

> 国内网络：本项目提供一个 `build-1.21.1.cmd` 辅助脚本，它会自动启动本地 MITM 代理（`maven.neoforged.net` 走 127.0.0.1:8899）再执行 Gradle。直接使用 `gradlew build` 前请确保可访问 Maven Central / NeoForge 仓库。

## 配置

配置文件位于 `config/difficulty_overhaul-common.toml`（通用，服务器权威，便于整合包作者直接编辑）与 `config/difficulty_overhaul-client.toml`（客户端记忆 / 创建世界预设）。

- `mode`：**新建世界的默认模式**（字符串键，如 `hard`）。运行中的世界把模式存在自己的存档数据里（`world/data/difficulty_overhaul.dat`），每个存档独立；游戏内切换只改当前存档。作者在游戏运行中改这个值会立即应用到当前世界并写入该存档。
- `mode_multipliers.<模式>.{damage,health,armor}_multiplier`：各模式的默认倍率（范围 0.0–100.0），可覆盖上表默认值。
- `mode_multipliers.<模式>.follow_range`：各模式的怪物索敌视野（格，范围 0–256），默认 16 即原版不增强，改大即生效。
- `mode_multipliers.<模式>.incoming_damage_multiplier`：敌对怪物在护甲结算后受到的伤害倍率（范围 0–100，默认 1.0）；天启默认 0.75、末日默认 0.50。
- `mode_multipliers.<模式>.special_multiplier_floor`：各模式特殊事件倍率下限（0.0–1.0），所有按 `getSpecialMultiplier()` / `getEffectiveDifficulty()` 缩放的概率值最终取值不低于该下限；神明档设为 1.0 即恒满。
- `global.{damage,health,armor}_enabled`：开启后无视当前模式，统一使用下方全局倍率。
- `global.{damage,health,armor}_multiplier`：全局倍率（范围 0.0–100.0），仅在对应开关开启时生效。
- `baby_zombie_chance`：小僵尸生成概率（0.0–1.0，默认 0.05），替换原版 `getSpawnAsBabyOdds` 固定 5% 掷骰；设为 0.0 时小僵尸彻底不再生成。
- `zombie.chicken_jockey_chance`：僵尸鸡骑士生成概率（0.0–1.0，默认 0.05），同时作用于原版 `finalizeSpawn` 中“骑乘已有鸡”与“生成新鸡”两处掷骰；设为 0.0 时鸡骑士彻底不再生成。
- `difficulty_guard.enabled`：世界难度守卫开关（默认开）。其他模组/命令改写世界难度后，每秒校正一次回当前模式对应的值（非和平一律困难）；关闭后只在切换模式与服务器启动时写入一次。玩家已锁定难度的世界不参与校正。
- `auto_progression.enabled`：模式随进度自动演进总开关（默认关）。
- `auto_progression.use_forge_bosses_tag`：击杀拥有 `c:bosses` 标签的生物是否按 Boss 触发源计入演进（默认开；`c:bosses` 内置末影龙、凋灵并可选包含 `#forge:bosses`）。
- `auto_progression.mob_whitelist`：生物白名单（原 `boss_list` 重构而来，默认空）。击杀列表内生物按 Boss 触发源处理，获得 `points_per_boss` 点数，不受标签开关影响。
- `auto_progression.mob_blacklist`：生物黑名单（默认空）。击杀列表内生物一律不触发演进，也不派发 `ProgressionTriggerEvent`；优先级高于 Boss 标签、白名单和普通击杀。
- `auto_progression.kill_regular_mobs`：是否允许通过击杀普通生物（非 Boss/白名单/黑名单的 `Mob`）累积演进点数（默认 **false**）。
- `auto_progression.points_per_regular_mob`：每击杀一只普通生物获得的难度点数（默认 100.0，仅 `kill_regular_mobs` 开启时生效）。
- `auto_progression.lock_difficulty`：演进期间锁定难度，玩家无法手动调整（默认开）。
- `auto_progression.points_per_boss`：每击杀一个 Boss 级触发源生物（Boss 标签 / 白名单 / `ProgressionTriggerEvent`）获得的难度点数（默认 10000.0，支持 1 位小数）。默认值即“杀 1 个 Boss 升 1 档”；设为 0.1 时最多需 10 万次击杀才升 1 档，设为 0.0 则击杀不再累计点数。
- `auto_progression.points_per_level`：每提升一档模式所需的难度点数（默认 10000.0，最小 0.1）。超出部分保留到下一档；点数按存档保存在 `world/data/difficulty_overhaul.dat` 中，手动切换模式不清空，到达末日后自动演进静默失效（不再累计点数、不广播，并释放自动演进锁）。
- `auto_progression.dimension.enabled`：首次进入新维度时加分并触发演进（默认关）；`points` 默认 10000.0；`whitelist` 为空默认放行全部维度、非空仅放行白名单；`blacklist` 优先且命中一律不触发。每个维度每位玩家只计一次，记录在玩家持久化 NBT。
- `auto_progression.advancement.enabled`：完成进度时加分并触发演进（默认关）；`points` 默认 500.0；`whitelist` 为空默认放行除 `recipes/*` 配方进度外的全部进度、非空仅放行白名单；`blacklist` 优先。每个进度每位玩家只计一次。白名单为空时默认忽略 `recipes/*`，需要时可在白名单显式加入。
- “获得新物品”触发**有意不实现**：FTB Quests（FTBQ）已有成熟的新物品检测与任务系统，重复造轮子维护成本高且难以覆盖所有获取路径；需要时请在 FTBQ 用物品任务检测，并由任务奖励命令调用 `/difficultyoverhaul addpoints <点数>` 或 `/difficultyoverhaul trigger`。
- 指令：`/difficultyoverhaul addpoints <点数>` 直接增加演进点数并按阈值结算升档（参数范围 0.1–1000000000）；`/difficultyoverhaul trigger` 不消耗点数直接触发一次演进（仍会派发 `DifficultyProgressionEvent`，可被取消，末日封顶）。两条指令均需权限 2，且仅在自动演进生效时可用（总开关开启、非和平、非末日）。
- `compat.override_vanilla_difficulty_command`：是否接管原版 `/difficulty`（默认 **false**）。关闭时原版命令保持原样、本模组只用 `/difficultyoverhaul`；开启后取消原版注册，`/difficulty` 成为等价别名。改动需重进世界。

客户端配置文件 `config/difficulty_overhaul-client.toml`：

- `mode`：客户端记住的模式（创建世界 / 选项界面的初始值，单机新建世界时作为初始模式）。
- `world_creation_defaults.enabled`：创建世界游戏规则预设总开关（默认开）。
- `world_creation_defaults.{keep_inventory,mob_griefing,universal_anger,forgive_dead_players,keep_wallet}`：新建世界时对应游戏规则的默认值（默认保留背包开、生物破坏关等；`keep_wallet` 仅在可选前置 Lightman's Currency 装载时生效）。

## 命令

```
/difficultyoverhaul              # 查询当前模式与自动演进点数进度（所有玩家可用，无权限要求）
/difficultyoverhaul <模式键>     # 切换到指定模式（需权限 2，如 /difficultyoverhaul god）
```

支持补全，可用键即上表的 12 个 `key`。查询不需要权限（所有玩家可用）；切换需要权限等级 2（默认仅管理员 / 局域网 OP）。

> 命令名用 `difficultyoverhaul` 而非原版 `difficulty`，是为了避免与其他模组/脚本争抢同一个命令名。原版 `/difficulty` 默认**不被接管**：它仍然存在，但它设置的难度会在 1 秒内被 `difficulty_guard` 校正回当前模式对应的值（即原版命令实际不生效），本模组的模式不受影响。若需要让旧脚本/习惯继续可用，把 `compat.override_vanilla_difficulty_command` 设为 `true`，此时原版注册被取消，`/difficulty` 成为 `/difficultyoverhaul` 的等价别名。

## 切换方式

- **单机 / 局域网**：选项界面（Esc → 选项）与创建世界界面（“游戏”标签页）中的难度按钮可循环切换全部模式；创建世界时选择的模式会作为新世界的初始模式。
- **多人联机**：玩家通过 `/difficultyoverhaul` 命令（需权限 2）由服务器统一切换。

## 技术实现

包结构（源码 `src/main/java/dev/difficultyoverhaul/`）：

- `DifficultyOverhaul`：主类，注册通用 / 客户端配置与服务器事件。
- `DifficultyLevel`：10 种模式的枚举，含键、默认倍率（伤害 / 血量 / 护甲 / 索敌 / 特殊倍率下限）、显示名与介绍。
- `config/DifficultyOverhaulConfig`：NeoForge 通用 / 客户端配置，含各模式倍率、索敌视野、特殊倍率下限、全局开关、僵尸概率与自动演进。
- `server/DifficultyOverhaulServer`：模式切换、世界难度强制（`setDifficulty(..., true)` 绕过锁定）、`/difficultyoverhaul` 命令注册（`/difficulty` 为可选兼容别名）、世界难度守卫、登录同步、新建世界初始模式处理与模式随进度自动演进。
- `server/ModeSavedData`：存档级当前模式（`world/data/difficulty_overhaul.dat`），每个存档独立。
- `api/`：对外事件（`DifficultyModeChangingEvent` / `DifficultyModeChangedEvent` / `ProgressionTriggerEvent` / `DifficultyProgressionEvent`）与 `MixinPriorities`。
- `client/DifficultyOverhaulClient`：构建覆盖全部模式的循环按钮。
- `FollowRangeHelper`：刷新生物 `NearestAttackableTargetGoal` 的索敌判定（非 Mixin，供 `MobMixin` 调用）。
- `mixin/`：
  - `DifficultyInstanceMixin`：将难度实例基础难度强制为困难（和平除外）；重写 `calculateDifficulty` 移除原版两处拍脑袋分支；`getSpecialMultiplier()` 特殊倍率下限注入；`getEffectiveDifficulty()` 有效难度线性保底注入（覆盖僵尸点燃 / 尸壳饥饿 / 骷髅陷阱马全部直算项）。1.21.1 构造函数签名为 `(Difficulty, long, long, float)`，注入点兼容。
  - `PlayerHurtMixin`：玩家受伤入口——难度重定为普通 + 怪物伤害倍率（含弹射物修复）。
  - `MobMixin`：生物生成后应用血量 / 护甲倍率与怪物索敌视野。
  - `NearestAttackableTargetGoalMixin`：索敌判定访问器（配合 `MobMixin` 刷新）。
  - `ZombieMixin`：小僵尸生成概率（`@Inject getSpawnAsBabyOdds` 替换返回）与僵尸鸡骑士生成概率（`@ModifyConstant` 替换 `finalizeSpawn` 中两处 `0.05D`）。
  - `DifficultyCommandMixin`：可选地取消原版 `/difficulty` 注册（受 `compat.override_vanilla_difficulty_command` 控制，默认不取消）。
  - `OptionsScreenMixin` / `CreateWorldScreenMixin` / `CreateWorldScreenGameTabMixin`：替换原版难度按钮；后者通过 `GridLayout*` 访问器在创建世界网格布局中精确定位并替换难度按钮。
  - `GridLayout*Accessor`：访问 `GridLayout` 私有字段的 Mixin 访问器。
  - `WorldCreationDefaultsMixin`：创建 / 导入世界时应用 `world_creation_defaults` 游戏规则预设（`keep_wallet` 通过反射按需访问可选前置，避免织入期 NPE）。

所有 Mixin 声明于 `src/main/resources/difficulty_overhaul.mixins.json`（公共 6 个、客户端 7 个，`defaultRequire=1`）。可选前置 Lightman's Currency 通过 `compileOnly` 声明（`./libs` 本地 flatDir），经 JarJar 内置的 MixinExtras 0.5.5 提供兼容性注入器。

## 与 1.20.1 分支的差异

1.20.1 分支（Forge）与 1.21.1 功能完全对齐，仅以下差异：

- 加载器 / 语言版本：1.20.1 为 Forge 47.x / Java 17（ForgeGradle 6 + MixinGradle 0.7.38），本分支为 NeoForge 21.1.251 / Java 21（ModDevGradle 2.0.147）。
- 小僵尸概率：1.20.1 沿用 Forge 内置 `zombieBabyChance` 配置；本分支无内置配置，改由 `ZombieMixin` 注入 `getSpawnAsBabyOdds`，读取本模组新增的 `baby_zombie_chance` 配置项（默认 0.05）。
- `DifficultyInstance` 构造函数：1.20.1 为 `(Difficulty, Difficulty, long, long, float)`，本分支简化为 `(Difficulty, long, long, float)`，注入点不变。

## 许可与致谢

本模组以 **LGPL-3.0-only** 发布（早期版本为 MIT）。`MobMixin` 的索敌视野部分、`NearestAttackableTargetGoalMixin` 与 `FollowRangeHelper` 改编自 [Farsighted Mobs](https://github.com/Sindarin27/farsighted-mobs)（作者 Sindarin27，Copyright (c) 2020，LGPL-3.0-only）；按其协议要求，包含该部分代码的整体因此以 LGPL-3.0 发布。具体改编内容见 [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md)。

- `LICENSE` 为 LGPLv3 全文，`LICENSE-GPL-3.0.txt` 为 LGPLv3 所援引的 GPLv3 全文，二者与 `THIRD-PARTY-NOTICES.md` 均会随 jar 自动打入根目录。
- 完整对应源码：<https://github.com/THE-RED-K/Difficulty-Overhaul>。
- 整合包可直接收录本模组；若二次分发 jar，请保留 jar 内的许可与声明文件。