package dev.difficultyoverhaul.config;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.DifficultyOverhaul;
import net.minecraftforge.common.ForgeConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 模组通用（COMMON，服务器权威）配置，固定生成在 {@code .minecraft/config} 的
 * {@code difficulty_overhaul-common.toml}，便于整合包作者直接编辑。
 * <p>
 * 包含：当前模式、每个模式的伤害/血量/护甲倍率与怪物索敌视野、三个全局统一倍率
 * 开关与对应的全局倍率，以及模式随进度自动演进的整套开关与生物列表。
 * <p>
 * 说明：采用 COMMON 而非 SERVER——SERVER 会按世界写入存档 serverconfig、且在 config
 * 目录不残留模板；COMMON 让配置固定落在 config 目录。代价是 COMMON 不会自动同步到
 * 联机客户端（各自读本地文件）。
 */
public final class DifficultyOverhaulConfig {
    public static final ForgeConfigSpec SPEC;

    /** 配置中的模式（字符串键）：新世界的默认值；当前世界的模式存于该存档的 SavedData */
    public static final ForgeConfigSpec.ConfigValue<String> MODE;

    /** 运行时生效模式的覆盖值；null 表示尚未进入世界，回退到配置值。 */
    private static volatile DifficultyLevel runtimeMode;

    /** 上一次告警过的非法 mode 原始值（用于去重，避免每次读取都打日志）。 */
    private static volatile String lastWarnedModeKey = "";

    private static final Logger LOGGER = LoggerFactory.getLogger(DifficultyOverhaul.MOD_ID);

    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> DAMAGE_MULTS = new EnumMap<>(DifficultyLevel.class);
    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> HEALTH_MULTS = new EnumMap<>(DifficultyLevel.class);
    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> ARMOR_MULTS = new EnumMap<>(DifficultyLevel.class);
    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> FOLLOW_RANGES = new EnumMap<>(DifficultyLevel.class);
    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> RD_CAPS = new EnumMap<>(DifficultyLevel.class);
    private static final Map<DifficultyLevel, ForgeConfigSpec.ConfigValue<Double>> INCOMING_DAMAGE_MULTS = new EnumMap<>(DifficultyLevel.class);

    /** 三个大开关：开启后所有模式统一使用下方全局倍率 */
    public static final ForgeConfigSpec.BooleanValue GLOBAL_DAMAGE_ENABLED;
    public static final ForgeConfigSpec.BooleanValue GLOBAL_HEALTH_ENABLED;
    public static final ForgeConfigSpec.BooleanValue GLOBAL_ARMOR_ENABLED;

    public static final ForgeConfigSpec.DoubleValue GLOBAL_DAMAGE_MULT;
    public static final ForgeConfigSpec.DoubleValue GLOBAL_HEALTH_MULT;
    public static final ForgeConfigSpec.DoubleValue GLOBAL_ARMOR_MULT;

    /** 区域难度：两条时钟（世界年龄 / 区块驻留）的统一封顶，单位游戏日。 */
    public static final ForgeConfigSpec.DoubleValue RD_TIME_SCALE_DAYS;
    /** 区域难度权重：[世界年龄, 区块驻留, 月相]，按总和归一化。 */
    public static final ForgeConfigSpec.ConfigValue<List<? extends Double>> RD_WEIGHTS;
    /** 局部门指数：区块驻留度 C 的 e 次方乘入 RD；0=关闭，1=原版式局部性。 */
    public static final ForgeConfigSpec.DoubleValue RD_LOCAL_FAMILIARITY_EXPONENT;
    /** 拾取装备概率系数（乘以 CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_PICKUP_COEFFICIENT;
    /** 生成装备附魔等级的随机上限 N（等级 = (int)(f × rand(N))，f = CRD/2 ∈ [0,1]，最大 N-1）。 */
    public static final ForgeConfigSpec.IntValue RD_ENCHANT_LEVEL_ROLL;
    /** 尸壳饥饿：每个整数 RD 对应的秒数。 */
    public static final ForgeConfigSpec.DoubleValue RD_HUSK_HUNGER_SECONDS;
    /** 生成时穿装备的概率系数（×CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_EQUIPMENT_CHANCE;
    /** 生成时武器被附魔的概率系数（×CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_WEAPON_ENCHANT_CHANCE;
    /** 生成时护甲被附魔的概率系数（×CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_ARMOR_ENCHANT_CHANCE;
    /** 史莱姆额外变大一级的概率系数（×CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_SLIME_SIZE_CHANCE;
    /** 蜘蛛生成时带特殊效果（蜘蛛骑士）的概率系数（×CRD）。 */
    public static final ForgeConfigSpec.DoubleValue RD_SPIDER_JOCKEY_CHANCE;
    /** 僵尸生成强化（领导者概率与随机索敌加成）的整体倍率。 */
    public static final ForgeConfigSpec.DoubleValue RD_ZOMBIE_SPAWN_BONUS_SCALE;

    /**
     * 僵尸鸡骑士（小僵尸骑乘鸡）的生成概率（0.0~1.0，默认 0.05 即原版 5%）。
     * 该值同时作用于原版 {@code Zombie#finalizeSpawn} 中
     * “骑乘附近已有鸡”与“生成新鸡”两处独立掷骰（见实证反编译）。
     */
    public static final ForgeConfigSpec.DoubleValue ZOMBIE_CHICKEN_JOCKEY_CHANCE;

    /**
     * 小僵尸生成概率（0.0~1.0，默认 0.05 即原版 5%），替代 Forge 的 {@code zombieBabyChance}。
     * <p>
     * 为什么不用 Forge 的服务端配置：{@code config/forge-server.toml} 不会在整合包首次启动前
     * 生成，文件缺失时回落 0.05（等于没改）；且纯客户端连远程服务器时该配置完全不生效。
     * 这里直接接管 {@code Zombie#getSpawnAsBabyOdds}，把语义放进本模组自己的 COMMON 配置，
     * 两个分支行为一致。
     */
    public static final ForgeConfigSpec.DoubleValue ZOMBIE_BABY_CHANCE;

    /**
     * 模式随进度自动演进总开关（默认关闭）。关闭后本小节以下所有配置项全部失效，
     * 即不会监听任何击杀/事件、不考虑生物白名单或黑名单，也不锁定难度。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_ENABLED;
    /**
     * 击杀拥有 forge:bosses 标签的生物是否触发难度演进（默认开启）。
     * 该标签由 Forge 预置并在数据包中的 data/forge/tags/entity_types/bosses.json 定义，
     * 通常包含原版的凋灵/末影龙；整合包可追加监守者与远古守卫者等。
     * 关闭本开关后，仍可通过下方白名单指定触发演进的生物。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_USE_FORGE_BOSSES_TAG;
    /**
     * 自动演进生物白名单：击杀列表中任一生物按“Boss 触发源”处理（获得 points_per_boss 点数），
     * 不受 use_forge_bosses_tag 开关影响。填写完整的注册 ID，如 minecraft:wither / modid:boss。
     * 原 boss_list 配置项已重构为本白名单。
     */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_MOB_WHITELIST;
    /**
     * 自动演进生物黑名单：击杀列表中任一生物一律不触发演进（黑名单优先于 Boss 标签/白名单/普通击杀），
     * 也不会派发 ProgressionTriggerEvent。填写完整注册 ID，默认空。
     */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_MOB_BLACKLIST;
    /**
     * 是否允许击杀普通生物（非 Boss/白名单/黑名单的 Mob）累积演进点数，默认关闭。
     * 开启后每次玩家击杀普通生物获得 points_per_regular_mob 点（默认 100），
     * 仍受总开关、和平/末日静默失效与自动演进锁规则约束。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_KILL_REGULAR_MOBS;
    /**
     * 击杀一只普通生物获得的难度点数（默认 100.0，仅 kill_regular_mobs 开启时生效）。
     * 支持 1 位小数（四舍五入到 0.1），设为 0.0 时不加分。
     */
    public static final ForgeConfigSpec.DoubleValue AUTO_PROGRESSION_POINTS_PER_REGULAR_MOB;
    /**
     * 自动演进期间锁定难度（默认开启）：生效时玩家无法手动调整模式
     * （相当于原版的难度锁按钮开启，命令与按钮都会被拦截），只能由触发源自动演进。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_LOCK_DIFFICULTY;
    /**
     * 击杀一个 Boss 触发源生物（Boss 标签 / 白名单 / ProgressionTriggerEvent）获得的难度点数
     * （默认 10000.0，即默认击杀 1 个 Boss 直接升 1 档）。
     * 支持 1 位小数：设为 0.1 时最多需要 10 万次击杀才能攒满一档，设为 0.0 则不再累计点数。
     * 点数按存档保存，手动切换模式不会清空。
     */
    public static final ForgeConfigSpec.DoubleValue AUTO_PROGRESSION_POINTS_PER_BOSS;
    /**
     * 每提升一档模式所需的难度点数（默认 10000.0，支持 1 位小数，最小 0.1）。
     */
    public static final ForgeConfigSpec.DoubleValue AUTO_PROGRESSION_POINTS_PER_LEVEL;

    /**
     * 进入新维度自动演进开关（默认关闭）。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_DIMENSION_ENABLED;
    /**
     * 首次进入一个计分维度获得的难度点数（默认 10000.0，即默认直接升一档）。
     */
    public static final ForgeConfigSpec.DoubleValue AUTO_PROGRESSION_DIMENSION_POINTS;
    /**
     * 维度白名单（完整维度 ID，如 minecraft:the_nether / modid:dim）。
     * 为空时默认放行全部维度；非空时仅白名单内维度可触发。黑名单优先。
     */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_DIMENSION_WHITELIST;
    /** 维度黑名单：命中后一律不触发，优先级最高。 */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_DIMENSION_BLACKLIST;
    /**
     * 获得新进度自动演进开关（默认关闭）。
     */
    public static final ForgeConfigSpec.BooleanValue AUTO_PROGRESSION_ADVANCEMENT_ENABLED;
    /**
     * 完成一个计分进度获得的难度点数（默认 500.0）。
     */
    public static final ForgeConfigSpec.DoubleValue AUTO_PROGRESSION_ADVANCEMENT_POINTS;
    /**
     * 进度白名单（完整进度 ID，如 minecraft:story/mine_diamond / modid:path）。
     * 为空时默认放行除 recipes/* 配方解锁进度外的全部进度；非空时仅白名单内进度触发（白名单内可显式包含配方进度）。黑名单优先。
     */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_ADVANCEMENT_WHITELIST;
    /** 进度黑名单：命中后一律不触发，优先级最高。 */
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AUTO_PROGRESSION_ADVANCEMENT_BLACKLIST;

    /**
     * 世界难度守卫开关（默认开启）：其他模组/命令绕过本模组改写世界难度后，
     * 在 1 秒内把它校正回当前模式对应的值（非和平模式一律困难）。
     */
    public static final ForgeConfigSpec.BooleanValue DIFFICULTY_GUARD_ENABLED;

    /**
     * 是否接管原版 {@code /difficulty} 命令（默认关闭）。
     * <p>
     * 关闭时原版命令保持原样，本模组只提供 {@code /difficultyoverhaul}；
     * 打开后取消原版注册，{@code /difficulty} 作为 {@code /difficultyoverhaul} 的兼容别名。
     */
    public static final ForgeConfigSpec.BooleanValue COMPAT_OVERRIDE_VANILLA_DIFFICULTY;

    /** 客户端配置（创建世界界面预置、客户端记住的模式）。 */
    public static final ForgeConfigSpec CLIENT_SPEC;

    private static final ForgeConfigSpec.ConfigValue<String> CLIENT_MODE;
    /** 创建世界界面游戏规则默认值功能总开关（默认开启） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_DEFAULTS_ENABLED;
    /** 保留背包 keepInventory 默认值（默认 true） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_KEEP_INVENTORY;
    /** 生物破坏 mobGriefing 默认值（默认 false） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_MOB_GRIEFING;
    /** 无差别愤怒 universalAnger 默认值（默认 false，即维持原版） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_UNIVERSAL_ANGER;
    /** 宽恕死亡玩家 forgiveDeadPlayers 默认值（默认 true，即维持原版） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_FORGIVE_DEAD_PLAYERS;
    /** 钱包模组 keepWallet 默认值（默认 true；需可选前置 lightmanscurrency） */
    public static final ForgeConfigSpec.BooleanValue WORLD_CREATION_KEEP_WALLET;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        MODE = builder
                .comment("Default mode for newly created worlds (world difficulty preset).",
                        "A running world stores its own mode in that world's save data, so every world",
                        "keeps the mode it was created with. Editing this value while a world is loaded",
                        "also applies it to the current world and to that world's save data.",
                        "Available values: " + modeNames())
                .define("mode", DifficultyLevel.NORMAL.getKey());

        builder.comment("Per-mode multipliers, relative to the normal mode.",
                        "Damage multiplier is applied at the player hurt entry point to every monster-caused",
                        "damage that scalesWithDifficulty() (melee/ranged/explosion from non-player mobs,",
                        "plus ALWAYS-type sources such as fire, lava and cactus). Player-vs-player damage",
                        "and NEVER-type environmental damage (fall, drowning, ...) are not scaled, so the",
                        "normal mode matches vanilla normal difficulty exactly.",
                        "Health and armor multipliers multiply the base attribute value at spawn time.",
                        "follow_range is the base target-acquisition range (in blocks) of hostile mobs",
                        "(Monster). 16 keeps vanilla behaviour (no boost); raise it to extend the range,",
                        "e.g. setting normal to 40 makes normal-difficulty mobs acquire targets at 40 blocks.")
                .push("mode_multipliers");
        for (DifficultyLevel level : DifficultyLevel.values()) {
            builder.push(level.getKey());
            // 全部倍率都用 defineInRange 约束：无范围时填负数会让生物获得负血量/负护甲
            DAMAGE_MULTS.put(level, builder.defineInRange("damage_multiplier", level.getDefaultDamageMult(), 0.0D, 100.0D));
            HEALTH_MULTS.put(level, builder.defineInRange("health_multiplier", level.getDefaultHealthMult(), 0.0D, 100.0D));
            ARMOR_MULTS.put(level, builder.defineInRange("armor_multiplier", level.getDefaultArmorMult(), 0.0D, 100.0D));
            FOLLOW_RANGES.put(level, builder.defineInRange("follow_range", level.getDefaultFollowRange(), 0.0D, 256.0D));
            INCOMING_DAMAGE_MULTS.put(level, builder.comment("Damage taken multiplier for hostile mobs (Monster), applied AFTER armor and",
                            "magic reduction. 1.0 keeps vanilla damage; 0.75 means -25% and 0.50 means -50%.")
                    .defineInRange("incoming_damage_multiplier", level.getDefaultIncomingDamageMult(), 0.0D, 100.0D));
            RD_CAPS.put(level, builder.comment("Regional difficulty cap for this mode (0.0 ~ 8.0).",
                            "RD starts at 0 and rises towards this cap as the world ages and the chunk is",
                            "inhabited; CRD = RD / 4, so the cap is also the special-event ceiling",
                            "(8.0 => CRD 2.0). Peaceful and casual default to 0 (no special events).")
                    .defineInRange("rd_cap", defaultRdCap(level), 0.0D, 8.0D));
            builder.pop();
        }
        builder.pop();

        builder.comment("Regional difficulty (RD) and clamped regional difficulty (CRD).",
                        "RD = 8 * (wTime*T + wChunk*C + wMoon*M) / (wTime+wChunk+wMoon) * (rd_cap/8),",
                        "where T and C are the world-age and chunk-residence clocks (both capped at",
                        "time_scale_days game days) and M = min(moon phase, T). CRD = RD / 4 is NOT",
                        "clamped, so special-event probabilities can reach 100% at high RD.")
                .push("rd");
        RD_TIME_SCALE_DAYS = builder.comment("Game days needed for BOTH clocks (world age and chunk residence)",
                        "to reach full. 150 game days = 50 hours of play. Default: 150.0.")
                .defineInRange("time_scale_days", 150.0D, 1.0D, 100000.0D);
        RD_WEIGHTS = builder.comment("Weights of [world age, chunk residence, moon phase]. Default: [0.5, 1.0, 0.5].",
                        "Weights are normalised, so the maximum RD stays 8 regardless of their sum.")
                .defineList("weights", List.of(0.5D, 1.0D, 0.5D),
                        element -> element instanceof Double d && d >= 0.0D && d <= 10.0D);
        RD_LOCAL_FAMILIARITY_EXPONENT = builder.comment("Exponent applied to chunk familiarity (chunk inhabited time /",
                        "time_scale_days). RD is multiplied by familiarity^exponent: at 0 special events never",
                        "fade out; at 1 (default) untouched chunks have zero special events, as in vanilla.")
                .defineInRange("local_familiarity_exponent", 1.0D, 0.0D, 4.0D);
        RD_PICKUP_COEFFICIENT = builder.comment("Chance for mobs to spawn able to pick up equipment, as a multiple",
                        "of CRD. Default: 0.5 (100% at CRD 2).")
                .defineInRange("pickup_chance_coefficient", 0.5D, 0.0D, 4.0D);
        RD_ENCHANT_LEVEL_ROLL = builder.comment("Mob spawn equipment enchant level is (int)(f * rand(N)),",
                        "where f is the exposed special multiplier (0..1), so the maximum is N-1.",
                        "Vanilla used (int)(5 + f * rand(18)): max 22. Default 51 gives max 50",
                        "(about twice vanilla, without the flat +5 floor).")
                .defineInRange("enchant_level_roll", 51, 1, 255);
        RD_HUSK_HUNGER_SECONDS = builder.comment("Husk hunger duration per whole RD point, in seconds.",
                        "Default: 8.0 (vanilla used 7).")
                .defineInRange("husk_hunger_seconds_per_rd", 8.0D, 0.0D, 120.0D);
        RD_EQUIPMENT_CHANCE = builder.comment("Chance for spawned mobs to wear equipment, as a multiple of CRD.",
                        "Default: 0.15 (vanilla).")
                .defineInRange("equipment_chance_coefficient", 0.15D, 0.0D, 4.0D);
        RD_WEAPON_ENCHANT_CHANCE = builder.comment("Chance for a spawned weapon to be enchanted, as a multiple of CRD.",
                        "Default: 0.25 (vanilla).")
                .defineInRange("weapon_enchant_chance_coefficient", 0.25D, 0.0D, 4.0D);
        RD_ARMOR_ENCHANT_CHANCE = builder.comment("Chance for spawned armor to be enchanted, as a multiple of CRD.",
                        "Default: 0.5 (vanilla).")
                .defineInRange("armor_enchant_chance_coefficient", 0.5D, 0.0D, 4.0D);
        RD_SLIME_SIZE_CHANCE = builder.comment("Chance for a slime to spawn one size larger, as a multiple of CRD.",
                        "Default: 0.5 (vanilla).")
                .defineInRange("slime_size_chance_coefficient", 0.5D, 0.0D, 4.0D);
        RD_SPIDER_JOCKEY_CHANCE = builder.comment("Chance for a spider to spawn with a random effect, as a multiple of CRD.",
                        "Default: 0.1 (vanilla).")
                .defineInRange("spider_jockey_chance_coefficient", 0.1D, 0.0D, 4.0D);
        RD_ZOMBIE_SPAWN_BONUS_SCALE = builder.comment("Overall scale for zombie spawn bonuses that scale with CRD:",
                        "the leader chance (vanilla 0.05 x CRD) and the random follow-range bonus",
                        "(vanilla random x 1.5 x CRD). Default: 1.0 (vanilla).")
                .defineInRange("zombie_spawn_bonus_scale", 1.0D, 0.0D, 4.0D);
        builder.pop();

        builder.comment("Global multiplier overrides: when enabled, the global value below is used for",
                        "every mode instead of the per-mode value.")
                .push("global");
        GLOBAL_DAMAGE_ENABLED = builder.comment("Use the global damage multiplier for every mode.").define("damage_enabled", false);
        GLOBAL_HEALTH_ENABLED = builder.comment("Use the global health multiplier for every mode.").define("health_enabled", false);
        GLOBAL_ARMOR_ENABLED = builder.comment("Use the global armor multiplier for every mode.").define("armor_enabled", false);
        GLOBAL_DAMAGE_MULT = builder.comment("Global damage multiplier.").defineInRange("damage_multiplier", 1.0D, 0.0D, 100.0D);
        GLOBAL_HEALTH_MULT = builder.comment("Global health multiplier.").defineInRange("health_multiplier", 1.0D, 0.0D, 100.0D);
        GLOBAL_ARMOR_MULT = builder.comment("Global armor multiplier.").defineInRange("armor_multiplier", 1.0D, 0.0D, 100.0D);
        builder.pop();

        // 与 1.21.1 分支保持同一个 toml 键路径（根级 baby_zombie_chance），
        // 便于整合包在两个版本间复用同一份配置片段。
        ZOMBIE_BABY_CHANCE = builder
                .comment("Baby zombie spawn chance (0.0 ~ 1.0, vanilla default 0.05 = 5%).",
                        "Each zombie rolls independently at spawn to decide whether it is a baby;",
                        "set 0.0 to disable baby zombies entirely.",
                        "This replaces Forge's server-side zombieBabyChance: config/forge-server.toml",
                        "is not generated before a modpack's first launch (a missing file falls back",
                        "to 0.05, i.e. no change), and a client-only setup never receives it at all.")
                .defineInRange("baby_zombie_chance", 0.05D, 0.0D, 1.0D);

        builder.comment("Zombie chicken jockey spawn chance (all modes).",
                        "Vanilla Zombie#finalizeSpawn rolls 5% twice, independently: once for riding a",
                        "nearby chicken and once for spawning a new chicken (two nextFloat() < 0.05D",
                        "checks). Both rolls are replaced by this value. Set 0.0 to disable chicken",
                        "jockeys entirely.",
                        "Has no effect when baby_zombie_chance is 0.0 (jockeys require baby zombies).")
                .push("zombie");
        ZOMBIE_CHICKEN_JOCKEY_CHANCE = builder
                .comment("Chicken jockey chance (0.0 ~ 1.0), used for both the 'ride an existing",
                        "chicken' and the 'spawn a new chicken' roll.")
                .defineInRange("chicken_jockey_chance", 0.05D, 0.0D, 1.0D);
        builder.pop();

        builder.comment("World difficulty guard: once per second, re-applies the world difficulty",
                        "expected by the current mode if something else changed it (hard for every",
                        "non-peaceful mode, peaceful for the peaceful mode).",
                        "When disabled, the difficulty is only written on mode changes and server start.",
                        "Worlds whose difficulty the player locked are never touched: the lock means",
                        "'do not change this world's difficulty', and the mod honours it as well.")
                .push("difficulty_guard");
        DIFFICULTY_GUARD_ENABLED = builder
                .comment("Enable the world difficulty guard. Default: true.")
                .define("enabled", true);
        builder.pop();

        builder.comment("Compatibility switches for other mods.")
                .push("compat");
        COMPAT_OVERRIDE_VANILLA_DIFFICULTY = builder
                .comment("Take over the vanilla /difficulty command. Default: false.",
                        "false: vanilla /difficulty is registered as usual (any difficulty it sets is",
                        "corrected back by difficulty_guard, so it effectively does nothing); the mod's",
                        "own command is /difficultyoverhaul.",
                        "true: vanilla registration is cancelled and /difficulty becomes an alias of",
                        "/difficultyoverhaul (keeps old scripts and habits working).",
                        "Note: requires reloading the world (the command tree is built on server start).")
                .define("override_vanilla_difficulty_command", false);
        builder.pop();

        builder.comment("Auto progression: raise the mode after defeating a boss, a whitelisted entity,",
                        "or (when enabled) ordinary mobs. When the master switch is off, everything in this",
                        "section is ignored.",
                        "Progression is disabled while the current mode is peaceful (kills do not raise the mode,",
                        "and the difficulty lock is released so players can switch back).",
                        "At DOOMSDAY auto progression also silently stops: kills are not counted, no message is",
                        "broadcast, and the manual-change lock is released.",
                        "Blacklist has the highest priority: a blacklisted entity never grants points and does not",
                        "post ProgressionTriggerEvent; whitelist then grants boss points regardless of the tag switch.")
                .push("auto_progression");
        AUTO_PROGRESSION_ENABLED = builder
                .comment("Master switch for auto progression. Default: false; when off, the rest of this section is ignored.")
                .define("enabled", false);
        AUTO_PROGRESSION_USE_FORGE_BOSSES_TAG = builder
                .comment("Whether defeating an entity in the forge:bosses tag triggers progression. Default: true.",
                        "Forge ships that tag (ender_dragon, wither); modpacks can add their own bosses (warden, elder guardian, ...)",
                        "in data/forge/tags/entity_types/bosses.json. When disabled, only whitelisted / blacklist-free",
                        "entities can trigger boss progression.")
                .define("use_forge_bosses_tag", true);
        AUTO_PROGRESSION_MOB_WHITELIST = builder
                .comment("Entity ids always treated as boss-level triggers, awarding points_per_boss (default: empty).",
                        "Use full registry ids such as minecraft:wither or modid:boss; works regardless of",
                        "use_forge_bosses_tag. Replaces the old boss_list option.")
                .defineList("mob_whitelist", new ArrayList<>(), element -> element instanceof String);
        AUTO_PROGRESSION_MOB_BLACKLIST = builder
                .comment("Entity ids that never trigger progression (default: empty).",
                        "Blacklist overrides the bosses tag, whitelist and regular-mob kills; blacklisted kills",
                        "also skip ProgressionTriggerEvent. Use full registry ids such as minecraft:zombie.")
                .defineList("mob_blacklist", new ArrayList<>(), element -> element instanceof String);
        AUTO_PROGRESSION_KILL_REGULAR_MOBS = builder
                .comment("Whether killing an ordinary Mob (not a boss/whitelisted/blacklisted entity) grants",
                        "progression points. Default: false. Player kills only; excludes bosses and players.")
                .define("kill_regular_mobs", false);
        AUTO_PROGRESSION_POINTS_PER_REGULAR_MOB = builder
                .comment("Points granted by one ordinary mob kill when kill_regular_mobs is enabled.",
                        "Default: 100.0 (one decimal place supported; 0.0 grants no points).")
                .defineInRange("points_per_regular_mob", 100.0D, 0.0D, 1000000000.0D);
        AUTO_PROGRESSION_LOCK_DIFFICULTY = builder
                .comment("Lock manual mode changes during auto progression (like the vanilla difficulty",
                        "lock button): commands and the button are rejected, only trigger sources can raise",
                        "the mode. Default: true.")
                .define("lock_difficulty", true);
        AUTO_PROGRESSION_POINTS_PER_BOSS = builder
                .comment("Difficulty points granted by one boss-level trigger kill (boss tag / whitelist /",
                        "ProgressionTriggerEvent). Default: 10000.0, so one kill raises exactly one mode step.",
                        "One decimal place is supported (rounded to 0.1); 0.0 stops boss kills from adding points.",
                        "Points are stored per world and are kept when the mode is changed manually.")
                .defineInRange("points_per_boss", 10000.0D, 0.0D, 1000000000.0D);
        AUTO_PROGRESSION_POINTS_PER_LEVEL = builder
                .comment("Difficulty points required for one mode step. Default: 10000.0.",
                        "One decimal place is supported (rounded to 0.1, minimum 0.1).")
                .defineInRange("points_per_level", 10000.0D, 0.1D, 1000000000.0D);

        builder.push("dimension");
        AUTO_PROGRESSION_DIMENSION_ENABLED = builder
                .comment("Master switch for awarding progression points on first entering a new dimension. Default: false.")
                .define("enabled", false);
        AUTO_PROGRESSION_DIMENSION_POINTS = builder
                .comment("Points granted on the first visit to a counted dimension. Default: 10000.0 (one mode step).",
                        "Counted once per player per dimension id and persisted in player data.")
                .defineInRange("points", 10000.0D, 0.0D, 1000000000.0D);
        AUTO_PROGRESSION_DIMENSION_WHITELIST = builder
                .comment("Dimension ids allowed to trigger progression (full ids, e.g. minecraft:the_nether).",
                        "Empty = all dimensions allowed; non-empty = whitelist-only. Blacklist always wins.")
                .defineList("whitelist", new ArrayList<>(), element -> element instanceof String);
        AUTO_PROGRESSION_DIMENSION_BLACKLIST = builder
                .comment("Dimension ids that never trigger progression. Blacklist has the highest priority.")
                .defineList("blacklist", new ArrayList<>(), element -> element instanceof String);
        builder.pop();
        builder.push("advancement");
        AUTO_PROGRESSION_ADVANCEMENT_ENABLED = builder
                .comment("Master switch for awarding progression points when earning an advancement. Default: false.",
                        "Each advancement is counted once per player. Recipe-unlock advancements (path recipes/*)",
                        "are ignored by default unless explicitly listed in the whitelist.")
                .define("enabled", false);
        AUTO_PROGRESSION_ADVANCEMENT_POINTS = builder
                .comment("Points granted for one counted advancement. Default: 500.0.")
                .defineInRange("points", 500.0D, 0.0D, 1000000000.0D);
        AUTO_PROGRESSION_ADVANCEMENT_WHITELIST = builder
                .comment("Advancement ids allowed to trigger progression (full ids, e.g. minecraft:story/mine_diamond).",
                        "Empty = all non-recipe advancements allowed; non-empty = whitelist-only. Blacklist always wins.")
                .defineList("whitelist", new ArrayList<>(), element -> element instanceof String);
        AUTO_PROGRESSION_ADVANCEMENT_BLACKLIST = builder
                .comment("Advancement ids that never trigger progression. Blacklist has the highest priority.")
                .defineList("blacklist", new ArrayList<>(), element -> element instanceof String);
        builder.pop();
        builder.pop();

        SPEC = builder.build();

        ForgeConfigSpec.Builder clientBuilder = new ForgeConfigSpec.Builder();
        CLIENT_MODE = clientBuilder
                .comment("Mode remembered on the client (initial value of the create-world and options",
                        "screens; used as the initial mode when an integrated server creates a new world",
                        "and then written into the server config).")
                .define("mode", DifficultyLevel.NORMAL.getKey());

        clientBuilder.comment("Default game rule presets applied when creating or importing a world;",
                        "they stay visible and editable in the 'Options / Game Rules' screen before",
                        "entering the world, so the player keeps the final say.")
                .push("world_creation_defaults");
        WORLD_CREATION_DEFAULTS_ENABLED = clientBuilder
                .comment("Master switch for the game rule presets. When off, vanilla new-world defaults are used.")
                .define("enabled", true);
        WORLD_CREATION_KEEP_INVENTORY = clientBuilder
                .comment("Default keepInventory. Default: true.")
                .define("keep_inventory", true);
        WORLD_CREATION_MOB_GRIEFING = clientBuilder
                .comment("Default mobGriefing. Default: false.")
                .define("mob_griefing", false);
        WORLD_CREATION_UNIVERSAL_ANGER = clientBuilder
                .comment("Default universalAnger; when true, hostile mobs ignore the anger source and",
                        "attack any player in range. Default: false (vanilla behaviour).")
                .define("universal_anger", false);
        WORLD_CREATION_FORGIVE_DEAD_PLAYERS = clientBuilder
                .comment("Default forgiveDeadPlayers; when true, mobs stop being angry after their target",
                        "dies. Default: true (vanilla behaviour).")
                .define("forgive_dead_players", true);
        WORLD_CREATION_KEEP_WALLET = clientBuilder
                .comment("Default keepWallet for Lightman's Currency; only effective when",
                        "lightmanscurrency is installed as an optional dependency. Default: true.")
                .define("keep_wallet", true);
        clientBuilder.pop();
        CLIENT_SPEC = clientBuilder.build();
    }

    private DifficultyOverhaulConfig() {
    }

    private static String modeNames() {
        StringBuilder sb = new StringBuilder();
        for (DifficultyLevel level : DifficultyLevel.values()) {
            sb.append(level.getKey()).append(' ');
        }
        return sb.toString().trim();
    }

    /**
     * 运行时生效的模式。
     * <p>
     * 服务器会把当前世界的模式读进 {@link #runtimeMode}（每个存档独立，存于
     * {@code SavedData}），因此本方法返回的是“当前世界真正生效的模式”；
     * 尚未进入世界（主菜单、客户端尚未同步）时回退到配置文件里的默认值。
     */
    public static DifficultyLevel getMode() {
        DifficultyLevel runtime = runtimeMode;
        if (runtime != null) {
            return runtime;
        }
        return getConfiguredMode();
    }

    /**
     * 配置文件里记录的模式（新世界的默认值）。
     * <p>
     * 与 {@link #getMode()} 的区别：本方法永远返回 toml 里的值，不受运行时覆盖影响；
     * 用于“新建世界用哪个模式”以及“作者手改默认值后是否需要同步到当前世界”的判定。
     */
    public static DifficultyLevel getConfiguredMode() {
        String raw = MODE.get();
        DifficultyLevel level = DifficultyLevel.byKey(raw);
        if (level == null) {
            // 只在值发生变化时告警一次：本方法会被每次受伤/生物生成调用，不能刷屏
            if (!raw.equals(lastWarnedModeKey)) {
                lastWarnedModeKey = raw;
                LOGGER.warn("Unknown mode '{}' in config, falling back to '{}'. Valid values: {}",
                        raw, DifficultyLevel.NORMAL.getKey(), modeNames());
            }
            return DifficultyLevel.NORMAL;
        }
        return level;
    }

    /** 设置运行时生效的模式（服务器读取存档数据/切换模式时调用）。 */
    public static void setRuntimeMode(DifficultyLevel level) {
        runtimeMode = level;
    }

    /** 清除运行时覆盖（服务器停止时调用），使 {@link #getMode()} 回退到配置值。 */
    public static void clearRuntimeMode() {
        runtimeMode = null;
    }

    /**
     * 某一档模式下最终生效的全部数值（全局开关已合并）。
     *
     * @param damage       伤害倍率
     * @param health       血量倍率
     * @param armor        护甲倍率
     * @param followRange  怪物基础索敌距离（格）
     * @param rdCap        该模式的区域难度上限（0~8）
     * @param incomingDamage 怪物在护甲结算后受到的伤害倍率
     */
    public record ModeTuning(double damage, double health, double armor,
                             double followRange, double rdCap, double incomingDamage) {
    }

    /** 已解析的每档数值；null 表示需要重建（配置加载后、热重载后）。 */
    private static volatile Map<DifficultyLevel, ModeTuning> tunings;

    /**
     * 使 {@link #tunings} 失效，下次读取时重新解析。
     * <p>
     * 由 {@code ConfigReloadHandler} 在配置热重载后调用：`ConfigValue#get()` 需要按 path
     * 遍历配置树并做类型转换，而受伤/生成/难度实例构造都是热路径，故缓存成单次解析。
     */
    public static void invalidateTunings() {
        tunings = null;
    }

    private static ModeTuning tuning(DifficultyLevel level) {
        Map<DifficultyLevel, ModeTuning> map = tunings;
        if (map == null) {
            map = resolveTunings();
            tunings = map;
        }
        return map.get(level);
    }

    private static Map<DifficultyLevel, ModeTuning> resolveTunings() {
        // 全局开关只读一次：所有档位共用同一份结果
        boolean useGlobalDamage = GLOBAL_DAMAGE_ENABLED.get();
        boolean useGlobalHealth = GLOBAL_HEALTH_ENABLED.get();
        boolean useGlobalArmor = GLOBAL_ARMOR_ENABLED.get();
        double globalDamage = GLOBAL_DAMAGE_MULT.get();
        double globalHealth = GLOBAL_HEALTH_MULT.get();
        double globalArmor = GLOBAL_ARMOR_MULT.get();

        Map<DifficultyLevel, ModeTuning> map = new EnumMap<>(DifficultyLevel.class);
        for (DifficultyLevel level : DifficultyLevel.values()) {
            map.put(level, new ModeTuning(
                    useGlobalDamage ? globalDamage : DAMAGE_MULTS.get(level).get(),
                    useGlobalHealth ? globalHealth : HEALTH_MULTS.get(level).get(),
                    useGlobalArmor ? globalArmor : ARMOR_MULTS.get(level).get(),
                    FOLLOW_RANGES.get(level).get(),
                    RD_CAPS.get(level).get(),
                    INCOMING_DAMAGE_MULTS.get(level).get()));
        }
        return map;
    }

    /** 某模式最终生效的伤害倍率（全局开关优先）。 */
    public static double damageMult(DifficultyLevel level) {
        return tuning(level).damage();
    }

    /** 某模式最终生效的血量倍率（全局开关优先）。 */
    public static double healthMult(DifficultyLevel level) {
        return tuning(level).health();
    }

    /** 某模式最终生效的护甲倍率（全局开关优先）。 */
    public static double armorMult(DifficultyLevel level) {
        return tuning(level).armor();
    }

    /**
     * 某模式生效的怪物索敌视野（格）。
     * <p>
     * 判定以配置值为准：默认 16 即与原版一致（不增强），玩家改大即增强——
     * 例如把普通模式的 follow_range 从 16 改为 40，普通难度的敌对生物也会
     * 按 40 格索敌。不提供全局开关，避免破坏逐模式语义。
     */
    public static double followRange(DifficultyLevel level) {
        return tuning(level).followRange();
    }

    /** 某模式生效的怪物护甲后受伤倍率（1.0 为原版，无全局开关）。 */
    public static double incomingDamageMult(DifficultyLevel level) {
        return tuning(level).incomingDamage();
    }

    /** 某模式生效的区域难度上限（0~8）。 */
    public static double rdCap(DifficultyLevel level) {
        return tuning(level).rdCap();
    }

    /** 当前模式的区域难度上限系数（0~1）：RD 计算时乘以它。 */
    public static float rdCapFactor() {
        double cap = Math.max(0.0D, Math.min(8.0D, rdCap(getMode())));
        return (float) (cap / 8.0D);
    }

    /** 两条时钟的统一封顶（tick）：time_scale_days × 24000。 */
    public static float rdTimeScaleTicks() {
        return (float) (RD_TIME_SCALE_DAYS.get() * 24000.0D);
    }

    /**
     * 区域难度权重：[世界年龄, 区块驻留, 月相]。
     * 缺失或非正数时回退默认值，并保证总和为正（调用方按总和归一化）。
     */
    public static double[] rdWeights() {
        double[] fallback = {0.5D, 1.0D, 0.5D};
        List<? extends Double> raw = RD_WEIGHTS.get();
        double[] weights = fallback.clone();
        for (int i = 0; i < 3 && i < raw.size(); i++) {
            Double value = raw.get(i);
            if (value != null && value > 0.0D) {
                weights[i] = value;
            }
        }
        return weights[0] + weights[1] + weights[2] > 0.0D ? weights : fallback;
    }

    /*
     * 注意：对外 getSpecialMultiplier() 返回的是 CRD 的一半（RD/8，范围 0~1），
     * 而配置项统一以 CRD（RD/4，范围 0~2）为单位。因此所有“×CRD”的系数在注入回
     * 原版代码时都要乘 2，才能保持“概率 = 系数 × CRD”的语义。
     */

    /** 局部门指数（Math.pow(0,0) = 1，因此 0 会完整关闭局部性）。 */
    public static float rdLocalFamiliarityExponent() {
        return RD_LOCAL_FAMILIARITY_EXPONENT.get().floatValue();
    }

    /** 拾取装备概率系数，已换算到原版代码的 f=CRD/2 坐标。 */
    public static float rdPickupChance() {
        return doubled(RD_PICKUP_COEFFICIENT);
    }

    /** 生成装备附魔等级的随机上限 N（f 口径，不再乘 2）。 */
    public static int rdEnchantLevelRoll() {
        return RD_ENCHANT_LEVEL_ROLL.get();
    }

    /** 穿装备概率系数，已换算到 f=CRD/2 坐标。 */
    public static float rdEquipmentChance() {
        return doubled(RD_EQUIPMENT_CHANCE);
    }

    /** 武器附魔概率系数，已换算到 f=CRD/2 坐标。 */
    public static float rdWeaponEnchantChance() {
        return doubled(RD_WEAPON_ENCHANT_CHANCE);
    }

    /** 护甲附魔概率系数，已换算到 f=CRD/2 坐标。 */
    public static float rdArmorEnchantChance() {
        return doubled(RD_ARMOR_ENCHANT_CHANCE);
    }

    /** 史莱姆额外变大一级的概率系数，已换算到 f=CRD/2 坐标。 */
    public static float rdSlimeSizeChance() {
        return doubled(RD_SLIME_SIZE_CHANCE);
    }

    /** 蜘蛛带随机效果的概率系数，已换算到 f=CRD/2 坐标。 */
    public static float rdSpiderJockeyChance() {
        return doubled(RD_SPIDER_JOCKEY_CHANCE);
    }

    /** 僵尸生成强化整体倍率（领导者概率与随机索敌加成共用）。 */
    public static double rdZombieSpawnBonusScale() {
        return RD_ZOMBIE_SPAWN_BONUS_SCALE.get();
    }

    private static float doubled(ForgeConfigSpec.DoubleValue value) {
        return (float) (value.get() * 2.0D);
    }

    /** 尸壳饥饿时长（tick）：每个整数 RD 对应 seconds×20。 */
    public static int rdHuskHungerTicks() {
        return (int) Math.round(RD_HUSK_HUNGER_SECONDS.get() * 20.0D);
    }

    /** 档位默认的区域难度上限：和平/休闲 0，简单 1 …… 神明 8；更高档保持 8 封顶。 */
    private static double defaultRdCap(DifficultyLevel level) {
        return Math.max(0, Math.min(8, level.ordinal() - 1));
    }

    /** 僵尸鸡骑士生成概率（0.0~1.0，全局统一）。 */
    public static double zombieChickenJockeyChance() {
        return ZOMBIE_CHICKEN_JOCKEY_CHANCE.get();
    }

    /** 小僵尸生成概率（0.0~1.0，默认 0.05 即原版 5%）。 */
    public static double babyZombieChance() {
        return ZOMBIE_BABY_CHANCE.get();
    }

    /** 世界难度守卫是否开启（其他来源改写世界难度后是否自动校正）。 */
    public static boolean guardDifficulty() {
        return DIFFICULTY_GUARD_ENABLED.get();
    }

    /** 是否接管原版 {@code /difficulty} 命令（默认关闭）。 */
    public static boolean overrideVanillaDifficultyCommand() {
        return COMPAT_OVERRIDE_VANILLA_DIFFICULTY.get();
    }

    /** 模式随进度自动演进总开关是否开启。 */
    public static boolean autoProgressionEnabled() {
        return AUTO_PROGRESSION_ENABLED.get();
    }

    /**
     * 自动演进当前是否实际生效：总开关开启，且当前模式既不是和平也不是末日。
     * 和平模式下自动禁用演进（不会因击杀 Boss 提升难度）；
     * 到达末日封顶后同样静默失效，不再处理击杀、不累计点数、不广播，
     * 同时难度锁同步失效，允许玩家手动切换回其他模式。
     */
    public static boolean autoProgressionActive() {
        DifficultyLevel mode = getMode();
        return autoProgressionEnabled()
                && mode != DifficultyLevel.PEACEFUL
                && mode != DifficultyLevel.DOOMSDAY;
    }

    /** 是否采用 forge:bosses 标签判定触发演进（未激活时恒为 false）。 */
    public static boolean useForgeBossesTag() {
        return autoProgressionActive() && AUTO_PROGRESSION_USE_FORGE_BOSSES_TAG.get();
    }

    /** 自动演进生物白名单（未激活时为空列表）。 */
    public static List<? extends String> autoProgressionMobWhitelist() {
        if (!autoProgressionActive()) {
            return List.of();
        }
        return AUTO_PROGRESSION_MOB_WHITELIST.get();
    }

    /** 自动演进生物黑名单（未激活时为空列表）。 */
    public static List<? extends String> autoProgressionMobBlacklist() {
        if (!autoProgressionActive()) {
            return List.of();
        }
        return AUTO_PROGRESSION_MOB_BLACKLIST.get();
    }

    /** 是否允许击杀普通生物累积演进点数（未激活时恒为 false）。 */
    public static boolean autoProgressionKillRegularMobs() {
        return autoProgressionActive() && AUTO_PROGRESSION_KILL_REGULAR_MOBS.get();
    }

    /** 自动演进期间是否锁定手动调整难度（未激活时恒为 false）。 */
    public static boolean autoProgressionLockDifficulty() {
        return autoProgressionActive() && AUTO_PROGRESSION_LOCK_DIFFICULTY.get();
    }

    /**
     * 击杀一个触发源生物获得的难度点数，换算为 0.1 点的整数倍（即“十分位”计数，避免浮点累积误差）。
     * 配置值四舍五入到 1 位小数；未激活时恒为 0。
     */
    public static long autoProgressionPointsPerBossTenths() {
        if (!autoProgressionActive()) {
            return 0L;
        }
        return Math.max(0L, Math.round(AUTO_PROGRESSION_POINTS_PER_BOSS.get() * 10.0D));
    }

    /**
     * 击杀一只普通生物获得的难度点数（十分位整数）。配置值四舍五入到 1 位小数；
     * 未激活或 kill_regular_mobs 关闭时恒为 0。
     */
    public static long autoProgressionPointsPerRegularMobTenths() {
        if (!autoProgressionActive() || !AUTO_PROGRESSION_KILL_REGULAR_MOBS.get()) {
            return 0L;
        }
        return Math.max(0L, Math.round(AUTO_PROGRESSION_POINTS_PER_REGULAR_MOB.get() * 10.0D));
    }

    /**
     * 每提升一档模式所需的难度点数，换算为 0.1 点的整数倍；最小 0.1（防止除零/无限升档）。
     */
    public static long autoProgressionPointsPerLevelTenths() {
        return Math.max(1L, Math.round(AUTO_PROGRESSION_POINTS_PER_LEVEL.get() * 10.0D));
    }


    /** 首次进入新维度是否触发自动演进（未激活时恒为 false）。 */
    public static boolean autoProgressionDimensionEnabled() {
        return autoProgressionActive() && AUTO_PROGRESSION_DIMENSION_ENABLED.get();
    }

    /** 首次进入一个计分维度获得的难度点数（十分位整数）；未开启时恒为 0。 */
    public static long autoProgressionPointsPerDimensionTenths() {
        if (!autoProgressionDimensionEnabled()) {
            return 0L;
        }
        return Math.max(0L, Math.round(AUTO_PROGRESSION_DIMENSION_POINTS.get() * 10.0D));
    }

    /** 维度白名单（未激活或开关关闭时为空列表）。 */
    public static List<? extends String> autoProgressionDimensionWhitelist() {
        return autoProgressionDimensionEnabled() ? AUTO_PROGRESSION_DIMENSION_WHITELIST.get() : List.of();
    }

    /** 维度黑名单（未激活或开关关闭时为空列表）。 */
    public static List<? extends String> autoProgressionDimensionBlacklist() {
        return autoProgressionDimensionEnabled() ? AUTO_PROGRESSION_DIMENSION_BLACKLIST.get() : List.of();
    }

    /** 获得新进度是否触发自动演进（未激活时恒为 false）。 */
    public static boolean autoProgressionAdvancementEnabled() {
        return autoProgressionActive() && AUTO_PROGRESSION_ADVANCEMENT_ENABLED.get();
    }

    /** 完成一个计分进度获得的难度点数（十分位整数）；未开启时恒为 0。 */
    public static long autoProgressionPointsPerAdvancementTenths() {
        if (!autoProgressionAdvancementEnabled()) {
            return 0L;
        }
        return Math.max(0L, Math.round(AUTO_PROGRESSION_ADVANCEMENT_POINTS.get() * 10.0D));
    }

    /** 进度白名单（未激活或开关关闭时为空列表）。 */
    public static List<? extends String> autoProgressionAdvancementWhitelist() {
        return autoProgressionAdvancementEnabled() ? AUTO_PROGRESSION_ADVANCEMENT_WHITELIST.get() : List.of();
    }

    /** 进度黑名单（未激活或开关关闭时为空列表）。 */
    public static List<? extends String> autoProgressionAdvancementBlacklist() {
        return autoProgressionAdvancementEnabled() ? AUTO_PROGRESSION_ADVANCEMENT_BLACKLIST.get() : List.of();
    }

    /** 客户端记住的模式，解析失败时回退到普通。 */
    public static DifficultyLevel getClientMode() {
        DifficultyLevel level = DifficultyLevel.byKey(CLIENT_MODE.get());
        return level == null ? DifficultyLevel.NORMAL : level;
    }

    /** 客户端选择模式（创建世界界面/选项界面按钮回调）。 */
    public static void setClientMode(DifficultyLevel level) {
        CLIENT_MODE.set(level.getKey());
    }
}