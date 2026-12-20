package dev.difficultyoverhaul.server;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.DifficultyOverhaul;
import dev.difficultyoverhaul.api.DifficultyModeChangedEvent;
import dev.difficultyoverhaul.api.DifficultyModeChangingEvent;
import dev.difficultyoverhaul.api.DifficultyProgressionEvent;
import dev.difficultyoverhaul.api.ProgressionTriggerEvent;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import dev.difficultyoverhaul.network.DifficultyOverhaulNetwork;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraftforge.event.entity.player.AdvancementEvent;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Set;

/**
 * 服务器侧逻辑：模式切换、难度强制、/difficulty 命令注册与模式随进度自动演进。
 *
 * <p><b>关于“获得新物品”触发：</b>本模组有意不实现该触发源。FTB Quests（FTBQ）已提供成熟的
 * 新物品检测与任务系统，重复实现既增加兼容/性能维护成本，也难以覆盖各种获取路径；
 * 如确需按新物品推进难度，推荐在 FTBQ 中配置物品任务，并在任务奖励命令中调用
 * {@code /difficultyoverhaul addpoints <点数>} 或 {@code /difficultyoverhaul trigger}。
 */
public final class DifficultyOverhaulServer {
    private static final Logger LOGGER = LoggerFactory.getLogger(DifficultyOverhaul.MOD_ID);

    /** 世界难度守卫的检查间隔（tick）：20 tick = 1 秒。 */
    private static final int DIFFICULTY_GUARD_INTERVAL = 20;

    private static final SimpleCommandExceptionType ERROR_INVALID_MODE =
            new SimpleCommandExceptionType(Component.translatable("difficulty_overhaul.commands.invalid_mode"));
    private static final SimpleCommandExceptionType ERROR_DIFFICULTY_LOCKED =
            new SimpleCommandExceptionType(Component.translatable("difficulty_overhaul.commands.difficulty_locked"));
    private static final SimpleCommandExceptionType ERROR_PROGRESSION_INACTIVE =
            new SimpleCommandExceptionType(Component.translatable("difficulty_overhaul.commands.progression_inactive"));
    private static final SimpleCommandExceptionType ERROR_PROGRESSION_MAX =
            new SimpleCommandExceptionType(Component.translatable("difficulty_overhaul.commands.progression_max"));

    /**
     * 集成服务器新建世界时待应用的模式。
     * 由创建世界界面点击"创建"时记录（客户端线程），服务器线程启动时消费后清空。
     * 注意：不能依赖"模式配置是否已持久化"来判断新建世界——
     * Forge 的 COMMON 配置在 config/ 目录下为全局共享，一旦生成即存在，
     * 之后新建世界就会沿用已有模式、忽略创建界面选择的模式。
     */
    private static volatile DifficultyLevel pendingNewWorldMode;

    /**
     * 当前服务器实例上最后一次实际应用的模式。
     * <p>
     * 用于配置热重载时判定“配置文件里的模式是否真的换了”：热重载本身也会由本模组
     * 自己写回配置（{@code ConfigValue#set} 触发 nightconfig autosave → FileWatcher）而触发，
     * 此时配置值与已应用模式相同，必须直接忽略，避免无意义的世界难度改写与事件派发。
     * 服务器启动时重置为 {@code null}，避免沿用上一个世界的模式。
     */
    private static volatile DifficultyLevel lastAppliedMode;

    /**
     * 上一次观察到的“配置里的默认模式”（{@code mode} 键）。
     * <p>
     * 配置热重载会对整份文件触发，无法区分“改了 mode”与“改了别的项”；
     * 只有这个值真的变化时，才把新默认值同步到当前世界——否则玩家在游戏内切过的模式
     * 会因为作者改了个无关选项而被悄悄重置。
     */
    private static volatile DifficultyLevel lastConfiguredMode;

    /**
     * 触发演进的生物白名单/黑名单注册 ID 缓存。
     * <p>
     * 击杀判定是热路径（刷怪塔每秒几十次），原先每次都查注册表再遍历字符串列表；
     * 这里缓存成 {@code Set}，配置热重载/服务器启动时置空以重建。
     */
    private static volatile Set<String> progressionWhitelistIds;
    private static volatile Set<String> progressionBlacklistIds;

    /** 玩家持久化 NBT：已奖励过的维度 ID 列表（每个维度每位玩家只计一次）。 */
    private static final String PERSISTENT_DIMENSION_KEY = "DifficultyOverhaulAwardedDimensions";
    /** 玩家持久化 NBT：已奖励过的进度 ID 列表（每个进度每位玩家只计一次）。 */
    private static final String PERSISTENT_ADVANCEMENT_KEY = "DifficultyOverhaulAwardedAdvancements";

    private DifficultyOverhaulServer() {
    }

    /** 记录即将创建的新世界要使用的模式（仅客户端创建世界界面调用）。 */
    public static void setPendingNewWorldMode(DifficultyLevel mode) {
        pendingNewWorldMode = mode;
    }

    /** 丢弃待应用的新世界模式（创建世界界面被关闭/放弃创建时调用）。 */
    public static void clearPendingNewWorldMode() {
        pendingNewWorldMode = null;
    }

    /**
     * 服务器启动时解析本存档的模式并应用：
     * 非和平模式一律强制为困难，以兼容其他模组在困难模式下的特殊内容。
     * <p>
     * 模式来源按优先级：
     * <ol>
     *   <li>刚由创建世界界面创建的新世界 → 创建界面选择的模式（{@link #pendingNewWorldMode}）；</li>
     *   <li>存档里已有记录的世界 → 该存档自己的模式（每存档独立）；</li>
     *   <li>旧存档（本模组升级前创建，无存档数据）→ 以配置中的 {@code mode} 为种子并写入存档。</li>
     * </ol>
     * <p>
     * 这里只应用、<b>不派发</b> {@code DifficultyModeChangingEvent}/{@code ChangedEvent}：
     * “载入存档”不是一次模式切换，派发会让监听方误以为游戏中发生了变更。
     * 需要初始化的模组可在 {@code ServerStartedEvent} 里读取
     * {@code DifficultyOverhaulConfig.getMode()}。
     */
    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        // 新服务器实例：清空上一个世界留下的“已应用模式”记录
        lastAppliedMode = null;

        progressionWhitelistIds = null;
        progressionBlacklistIds = null;
        ModeSavedData data = ModeSavedData.get(server);
        // 迁移判定必须在写入本世界模式之前：此刻 data.getMode() != null
        // 才说明“旧版本管理过这个世界”（旧版本会无条件给它加难度锁）
        boolean previouslyManaged = data.getMode() != null;
        DifficultyLevel mode;
        String source;
        if (!server.isDedicatedServer() && pendingNewWorldMode != null) {
            // 新世界：采用创建界面选择的模式，并写入该存档的数据
            mode = pendingNewWorldMode;
            pendingNewWorldMode = null;
            data.setMode(mode);
            source = "new world";
        } else if (data.getMode() != null) {
            // 已有存档：用该存档自己记录的模式
            mode = data.getMode();
            source = "save data";
        } else {
            // 旧存档/首次加载：以配置为种子并落盘，保证升级后行为不变
            mode = DifficultyOverhaulConfig.getConfiguredMode();
            data.setMode(mode);
            source = "config (migrated)";
        }

        // 早期版本无条件把世界难度锁上（那批锁不是玩家意图，且原版不可逆），
        // 升级后一次性解除；此后锁只由玩家设置，模组不再写（见 applyDifficulty）。
        if (!data.isUnlockApplied()) {
            data.setUnlockApplied(true);
            if (previouslyManaged && server.getWorldData().isDifficultyLocked()) {
                server.setDifficultyLocked(false);
                LOGGER.warn("Removed a difficulty lock left by an earlier version (one time only; "
                        + "world difficulty is managed by the mod again unless you lock it yourself)");
            }
        }

        // 极限模式只允许困难及以上：旧存档或配置里的低档一律抬到困难
        DifficultyLevel clamped = clampForHardcore(server, mode);
        if (clamped != mode) {
            mode = clamped;
            data.setMode(mode);
            source = source + " (hardcore clamp)";
        }

        DifficultyOverhaulConfig.setRuntimeMode(mode);
        // 记录当前配置中的默认值，供热重载时判断“作者是否真的改了 mode”
        lastConfiguredMode = DifficultyOverhaulConfig.getConfiguredMode();
        if (!server.isDedicatedServer()) {
            // 客户端记忆同步：创建世界界面下次新建时默认用该档
            DifficultyOverhaulConfig.setClientMode(mode);
        }
        applyDifficulty(server, mode);
        lastAppliedMode = mode;
        LOGGER.info("Applied difficulty mode '{}' (source: {}), world difficulty is now {}",
                mode.getKey(), source, server.getWorldData().getDifficulty());
        DifficultyOverhaulNetwork.syncToAll(server, mode,
                DifficultyOverhaulConfig.autoProgressionLockDifficulty());
    }

    /**
     * 服务器停止：清理会话状态，避免泄漏到下一个世界。
     * <p>
     * {@code pendingNewWorldMode} 在创建世界界面点击“创建”时写入、由
     * {@link #onServerStarting} 消费；若创建失败/中途放弃则不会被消费，
     * 一旦残留，之后加载已有世界就会把陈旧模式套上去并覆盖配置。
     * 创建界面的 {@code onClose} 已负责清一次，这里再兜底一次。
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        pendingNewWorldMode = null;
        lastAppliedMode = null;
        lastConfiguredMode = null;
        // 丢弃运行时覆盖：回到主菜单后 getMode() 应回退到配置里的“新世界默认值”
        DifficultyOverhaulConfig.clearRuntimeMode();
    }

    /**
     * 玩家登录后立即同步当前模式与锁定状态。
     * <p>
     * COMMON 配置不会自动同步到客户端（联机时各自读本地文件），没有这一步的话
     * 多人客户端只能显示本地过期的模式，非 OP 也无从查询（{@code /difficulty} 的
     * 修改分支要求权限 2）。登录时补发一次即可保证客户端从第一刻起就是最新值。
     */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        DifficultyOverhaulNetwork.syncTo(player,
                DifficultyOverhaulConfig.getMode(),
                DifficultyOverhaulConfig.autoProgressionLockDifficulty());
    }

    /**
     * 世界难度守卫：其他模组/命令绕过本模组改写世界难度后，在 1 秒内校正回当前模式对应的值。
     * <p>
     * 为什么需要：{@code DifficultyInstanceMixin} 让缩放始终按困难判定，但
     * {@code level.getDifficulty()}（其他模组直接读它）与刷怪开关
     * （{@code MinecraftServer#updateMobSpawningFlags}）仍取决于世界数据，
     * 漂移后会出现“难度写着普通、怪却按困难刷”的不一致。
     * <p>
     * 只写世界难度，不改配置、不派发模式事件（模式本身并未变化）。
     * 可通过 {@code difficulty_guard.enabled} 关闭。
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        // 先做廉价的取模判断：省掉 19/20 次配置读取（剩下 1/20 才需要读 guard 开关）
        if (server.getTickCount() % DIFFICULTY_GUARD_INTERVAL != 0) {
            return;
        }
        DifficultyLevel mode = lastAppliedMode;
        if (mode == null || !DifficultyOverhaulConfig.guardDifficulty()) {
            return;
        }
        // 玩家锁定了本世界难度：守卫不再纠正（“不可更改”对模组自身同样成立，见 applyDifficulty）
        if (server.getWorldData().isDifficultyLocked()) {
            return;
        }
        Difficulty expected = expectedDifficulty(server, mode);
        Difficulty actual = server.getWorldData().getDifficulty();
        if (actual != expected) {
            server.setDifficulty(expected, false);
            LOGGER.debug("世界难度被外部改为 {}，已按当前模式 {} 校正为 {}", actual, mode.getKey(), expected);
        }
    }

    /**
     * 模式随进度自动演进：监听生物死亡事件，击杀来源为玩家且被杀生物属于触发源时，
     * 为该存档累积难度点数，点数攒够“每档所需点数”才把模式沿难度方向提升一档（Enum 顺序）。
     * 默认 {@code points_per_boss = points_per_level = 10000.0}，因此默认击杀 1 个 Boss 正好升 1 档；
     * 把每只点数配成 0.1 时最多需要 10 万次击杀。
     * 和平模式自动禁用演进（见 {@link DifficultyOverhaulConfig#autoProgressionActive}），
     * 最高档（末日）封顶不再提升。
     */
    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!DifficultyOverhaulConfig.autoProgressionActive()) {
            return;
        }
        LivingEntity killed = event.getEntity();
        if (killed.level().isClientSide) {
            return;
        }
        // 仅统计"玩家击败"的击杀，避免环境伤害/指令误杀导致难度失控
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof Player player)) {
            return;
        }
        // 黑名单优先级最高：不触发任何演进，也不派发扩展事件
        if (autoProgressionBlacklistContains(killed.getType())) {
            return;
        }
        // 内置 Boss 触发源（标签/白名单）优先；不成立时给其他模组一次机会（见 ProgressionTriggerEvent）
        boolean bossTrigger = isProgressionTrigger(killed) || postProgressionTriggerEvent(killed, player);
        // 普通生物击杀：仅对 Mob 生效（排除玩家、盔甲架等非 Mob 实体），且需显式开启
        boolean regularTrigger = !bossTrigger
                && DifficultyOverhaulConfig.autoProgressionKillRegularMobs()
                && killed instanceof Mob;
        if (!bossTrigger && !regularTrigger) {
            return;
        }
        MinecraftServer server = killed.level().getServer();
        if (server == null) {
            return;
        }
        long awardedPoints = bossTrigger
                ? DifficultyOverhaulConfig.autoProgressionPointsPerBossTenths()
                : DifficultyOverhaulConfig.autoProgressionPointsPerRegularMobTenths();
        awardProgressionPointsAndAdvance(server, killed, player,
                bossTrigger ? "boss_kill" : "regular_mob_kill", typeId(killed.getType()), awardedPoints);
    }

    /** 首次进入计分维度时加分并结算升档（每位玩家每个维度只计一次）。 */
    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!DifficultyOverhaulConfig.autoProgressionDimensionEnabled()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String id = event.getTo().location().toString();
        if (!isAllowedByLists(id,
                DifficultyOverhaulConfig.autoProgressionDimensionWhitelist(),
                DifficultyOverhaulConfig.autoProgressionDimensionBlacklist())) {
            return;
        }
        if (!markPlayerAwardOnce(player, PERSISTENT_DIMENSION_KEY, id)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        awardProgressionPointsAndAdvance(server, null, player, "dimension", id,
                DifficultyOverhaulConfig.autoProgressionPointsPerDimensionTenths());
    }

    /** 完成计分进度时加分并结算升档（每位玩家每个进度只计一次，默认忽略 recipes/*）。 */
    @SubscribeEvent
    public static void onAdvancementEarn(AdvancementEvent.AdvancementEarnEvent event) {
        if (!DifficultyOverhaulConfig.autoProgressionAdvancementEnabled()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Advancement advancement = event.getAdvancement();
        ResourceLocation key = advancement.getId();
        String id = key.toString();
        if (!isAllowedByLists(id,
                DifficultyOverhaulConfig.autoProgressionAdvancementWhitelist(),
                DifficultyOverhaulConfig.autoProgressionAdvancementBlacklist())) {
            return;
        }
        // 白名单为空时默认忽略配方解锁进度，避免开局大量配方进度刷分；白名单可显式放行
        if (DifficultyOverhaulConfig.autoProgressionAdvancementWhitelist().isEmpty()
                && key.getPath().startsWith("recipes/")) {
            return;
        }
        if (!markPlayerAwardOnce(player, PERSISTENT_ADVANCEMENT_KEY, id)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        awardProgressionPointsAndAdvance(server, null, player, "advancement", id,
                DifficultyOverhaulConfig.autoProgressionPointsPerAdvancementTenths());
    }

    /**
     * 增加点数并逐档结算自动演进。killed 仅击杀触发时非空；player 在控制台指令触发时可为空。
     */
    private static void awardProgressionPointsAndAdvance(MinecraftServer server,
                                                         @Nullable LivingEntity killed,
                                                         @Nullable Player player,
                                                         String triggerSource,
                                                         @Nullable String triggerId,
                                                         long awardedPoints) {
        DifficultyLevel current = DifficultyOverhaulConfig.getMode();
        if (nextProgressionLevel(current) == null) {
            // 已处于最高档：自动演进静默失效，不广播、不累计点数。
            return;
        }
        // 难度点数：先按本次触发加点，再逐档结算（点数可能一次攒够多档）
        ModeSavedData data = ModeSavedData.get(server);
        long pointsPerLevel = DifficultyOverhaulConfig.autoProgressionPointsPerLevelTenths();
        data.addProgressionPointsTenths(awardedPoints);

        DifficultyLevel next;
        while (data.getProgressionPointsTenths() >= pointsPerLevel
                && (next = nextProgressionLevel(current)) != null) {
            // 可取消的“演进即将发生”：其他模组可阻止这一次升档（模式/点数/广播都不变，点数留待下次）
            DifficultyProgressionEvent progression = new DifficultyProgressionEvent(
                    killed, player, triggerSource, triggerId, current, next);
            if (MinecraftForge.EVENT_BUS.post(progression)) {
                break;
            }
            // 切换前事件同样可取消；未生效时不扣点数
            if (!applyMode(server, next, current, true)) {
                break;
            }
            data.addProgressionPointsTenths(-pointsPerLevel);
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("difficulty_overhaul.progression.level_up", next.getDisplayName()), false);
            current = next;
        }
    }

    /**
     * 直接触发一次演进（不消耗点数），供指令/外部命令调用；仍遵守事件取消与最高档封顶。
     */
    private static boolean triggerProgressionOnce(MinecraftServer server, @Nullable Player player, String triggerSource) {
        DifficultyLevel current = DifficultyOverhaulConfig.getMode();
        DifficultyLevel next = nextProgressionLevel(current);
        if (next == null) {
            return false;
        }
        DifficultyProgressionEvent event = new DifficultyProgressionEvent(
                null, player, triggerSource, null, current, next);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            return false;
        }
        if (!applyMode(server, next, current, true)) {
            return false;
        }
        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("difficulty_overhaul.progression.level_up", next.getDisplayName()), false);
        return true;
    }

    /** 黑白名单判定：黑名单优先；白名单为空默认放行，非空仅放行白名单。 */
    private static boolean isAllowedByLists(String id, java.util.List<? extends String> whitelist,
                                            java.util.List<? extends String> blacklist) {
        if (blacklist.contains(id)) {
            return false;
        }
        return whitelist.isEmpty() || whitelist.contains(id);
    }

    /** 记录玩家一次性奖励；已记录过返回 false。数据存于玩家持久化 NBT 随玩家存档保存。 */
    private static boolean markPlayerAwardOnce(ServerPlayer player, String nbtKey, String id) {
        CompoundTag persistent = player.getPersistentData();
        ListTag list = persistent.getList(nbtKey, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (id.equals(list.getString(i))) {
                return false;
            }
        }
        list.add(StringTag.valueOf(id));
        persistent.put(nbtKey, list);
        return true;
    }

    /**
     * 判定被杀生物是否属于 Boss 级触发源：
     * Boss 实体标签（受 use_forge_bosses_tag 开关控制）或白名单中的注册 ID。
     */
    private static boolean isProgressionTrigger(LivingEntity killed) {
        return (DifficultyOverhaulConfig.useForgeBossesTag()
                && killed.getType().is(Tags.EntityTypes.BOSSES))
                || autoProgressionWhitelistContains(killed.getType());
    }

    private static boolean autoProgressionWhitelistContains(EntityType<?> type) {
        Set<String> ids = progressionWhitelistIds;
        if (ids == null) {
            ids = Set.copyOf(DifficultyOverhaulConfig.autoProgressionMobWhitelist());
            progressionWhitelistIds = ids;
        }
        return containsTypeId(ids, type);
    }

    private static boolean autoProgressionBlacklistContains(EntityType<?> type) {
        Set<String> ids = progressionBlacklistIds;
        if (ids == null) {
            ids = Set.copyOf(DifficultyOverhaulConfig.autoProgressionMobBlacklist());
            progressionBlacklistIds = ids;
        }
        return containsTypeId(ids, type);
    }

    private static boolean containsTypeId(Set<String> ids, EntityType<?> type) {
        String id = typeId(type);
        return id != null && ids.contains(id);
    }

    @Nullable
    private static String typeId(EntityType<?> type) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return key == null ? null : key.toString();
    }

    /**
     * 内置判定不成立时，给其他模组一次“把这只生物算作演进触发源”的机会。
     * 见 {@link ProgressionTriggerEvent}。
     */
    private static boolean postProgressionTriggerEvent(LivingEntity killed, Player killer) {
        ProgressionTriggerEvent event = new ProgressionTriggerEvent(killed, killer);
        MinecraftForge.EVENT_BUS.post(event);
        return event.isTriggered();
    }

    /**
     * 沿 Enum 顺序取下一档模式；已是最高档（末日）时返回 null。
     * <p>
     * 注意：演进沿 {@link DifficultyLevel#values()} 的声明顺序（和平最低、末日最高）。
     * 末日（DOOMSDAY）作为最高档被显式封顶：继续击杀 Boss 不再提升模式，也不会产生越界。
     */
    private static DifficultyLevel nextProgressionLevel(DifficultyLevel current) {
        DifficultyLevel[] values = DifficultyLevel.values();
        // 防御：即使枚举扩展（在神明之后新增），取名 logical last 也视为最高档
        int lastIndex = values.length - 1;
        if (current.ordinal() >= lastIndex) {
            return null;
        }
        return values[current.ordinal() + 1];
    }

    /**
     * 切换模式（由按钮或命令调用，必须在服务器线程）。
     * 自动演进开启且锁定难度时直接忽略手动调整（命令与按钮均不生效）。
     * <p>
     * 实际写入由 {@link #applyMode} 完成。
     */
    public static void setMode(MinecraftServer server, DifficultyLevel mode) {
        if (DifficultyOverhaulConfig.autoProgressionLockDifficulty()) {
            return;
        }
        applyMode(server, mode);
    }

    /**
     * 应用模式的内部实现：写入配置、同步客户端记忆并调整世界难度。
     * 自动演进的步进与服务器启动沿用配置均从此经过，不受难度锁限制。
     * <p>
     * 事件的“切换前模式”取配置中的当前值（即持久化的模式）。
     */
    private static void applyMode(MinecraftServer server, DifficultyLevel mode) {
        applyMode(server, mode, DifficultyOverhaulConfig.getMode(), true);
    }

    /**
     * 应用模式的核心实现：唯一的世界难度写入点，也是全部模式事件的派发点。
     *
     * @param previous   切换前的模式（用于变更判定与事件；热重载路径下与配置中的新值不同）
     * @param cancelable 是否允许其他模组通过 {@link DifficultyModeChangingEvent} 否决本次切换
     *                   （配置文件热重载为权威来源，不可取消）
     * @return 是否已生效（被否决时返回 false，配置、客户端记忆与世界难度均未改动）
     */
    private static boolean applyMode(MinecraftServer server, DifficultyLevel mode,
                                     DifficultyLevel previous, boolean cancelable) {
        // 极限模式只允许困难及以上（命令、按钮、自动演进、热重载都会经过这里）
        mode = clampForHardcore(server, mode);
        boolean changed = previous != mode;
        Difficulty oldVanilla = server.getWorldData().getDifficulty();
        Difficulty target = targetDifficulty(mode);

        if (changed && cancelable) {
            DifficultyModeChangingEvent event =
                    new DifficultyModeChangingEvent(server, previous, mode, oldVanilla, target);
            if (MinecraftForge.EVENT_BUS.post(event)) {
                // 被否决：整体不生效，避免“配置新档、难度旧档”的半生效状态
                return false;
            }
        }

        // 模式以存档为唯一事实来源：写进当前世界的数据，而不是改写全局配置
        // （配置里的 mode 只是“新世界的默认值”，不随游戏内切换而变动）
        ModeSavedData.get(server).setMode(mode);
        DifficultyOverhaulConfig.setRuntimeMode(mode);
        if (!server.isDedicatedServer()) {
            DifficultyOverhaulConfig.setClientMode(mode);
        }
        applyDifficulty(server, mode);
        lastAppliedMode = mode;

        if (changed) {
            LOGGER.info("Difficulty mode changed: '{}' -> '{}'", previous.getKey(), mode.getKey());
            // 实际难度以写入后的世界数据为准（极限模式会把非困难值强制为困难）
            MinecraftForge.EVENT_BUS.post(new DifficultyModeChangedEvent(
                    server, previous, mode, oldVanilla, server.getWorldData().getDifficulty()));
        }
        // 无条件同步：除了模式本身，锁定状态也可能随配置一起变化
        DifficultyOverhaulNetwork.syncToAll(server, mode,
                DifficultyOverhaulConfig.autoProgressionLockDifficulty());
        return true;
    }

    /** 模式对应的原版世界难度目标：和平→和平，其余一律困难。 */
    private static Difficulty targetDifficulty(DifficultyLevel mode) {
        return mode == DifficultyLevel.PEACEFUL ? Difficulty.PEACEFUL : Difficulty.HARD;
    }

    /**
     * 当前模式下世界难度的期望值。
     * <p>
     * 极限模式（Hardcore）下原版 {@code setDifficulty} 会把任何非困难值强制为困难，
     * 因此期望值同步取困难——否则守卫会每秒重复写同一个值。
     */
    private static DifficultyLevel clampForHardcore(MinecraftServer server, DifficultyLevel mode) {
        if (server.getWorldData().isHardcore() && mode.ordinal() < DifficultyLevel.HARD.ordinal()) {
            return DifficultyLevel.HARD;
        }
        return mode;
    }

    private static Difficulty expectedDifficulty(MinecraftServer server, DifficultyLevel mode) {
        if (server.getWorldData().isHardcore()) {
            return Difficulty.HARD;
        }
        return targetDifficulty(mode);
    }

    /**
     * 按当前模式写入世界难度。
     * <p>
     * <b>锁定即让位</b>：原版难度锁的语义是“这个世界难度不可更改”（原版通过禁用难度按钮
     * 实现）。既然不可更改，本模组也必须连自己都不写——否则该语义就是假的。
     * 因此锁定后这里直接返回，世界难度冻结在锁定时刻的值。
     * <p>
     * 锁定期间模式仍可切换：伤害/血量/护甲/索敌/特殊倍率下限都按模式实时读取，
     * 不依赖世界难度档位，只是不再改写 {@code level.getDifficulty()}。
     * <p>
     * 模组自身<b>从不</b>写难度锁：锁由玩家通过原版锁图标设置，因此天然按存档独立、
     * 不会跨世界生效；早期版本遗留的锁由 {@link ModeSavedData} 的一次性迁移解除。
     */
    private static void applyDifficulty(MinecraftServer server, DifficultyLevel mode) {
        if (server.getWorldData().isDifficultyLocked()) {
            return;
        }
        Difficulty target = expectedDifficulty(server, mode);
        if (server.getWorldData().getDifficulty() != target) {
            // 未锁定时用非强制写入即可；强制（forced=true）只用于绕过锁，而锁定世界我们已经让位
            server.setDifficulty(target, false);
        }
    }

    /**
     * 通用配置热重载后的模式同步（由 {@code ConfigReloadHandler} 在服务器线程调用）。
     * <p>
     * 仅当配置文件中的模式与当前已应用的模式不同才动作；配置文件是权威来源，
     * 故不受“自动演进期间锁定难度”约束，也不派发可取消的 Changing 事件
     * （值已被作者写入文件，无法撤销），只补发 {@link DifficultyModeChangedEvent}。
     */
    public static void onModeConfigReloaded(MinecraftServer server) {
        // 配置变了：触发源缓存（白名单/黑名单）可能也变了，先作废
        progressionWhitelistIds = null;
        progressionBlacklistIds = null;
        DifficultyLevel applied = lastAppliedMode;
        if (applied == null) {
            return; // 该服务器尚未应用过模式：交给 ServerStartingEvent 统一处理
        }
        // 只比较“配置里的默认值”，运行时模式由存档数据决定，不受配置文件影响
        DifficultyLevel desired = DifficultyOverhaulConfig.getConfiguredMode();
        DifficultyLevel observed = lastConfiguredMode;
        lastConfiguredMode = desired;
        if (desired == observed) {
            // 默认值没变（只是改了别的配置项）：仅补一次同步，锁定状态可能变了
            DifficultyOverhaulNetwork.syncToAll(server, applied,
                    DifficultyOverhaulConfig.autoProgressionLockDifficulty());
            return;
        }
        if (desired == applied) {
            return; // 默认值改成了与当前世界相同的一档，无需动作
        }
        // 作者显式改了默认值：同步到当前世界（并写入该存档的数据）
        applyMode(server, desired, applied, false);
    }

    /** 本模组命令名（权威入口，不与原版/其他模组撞名）。 */
    public static final String COMMAND_NAME = "difficultyoverhaul";

    /**
     * 注册本模组命令（{@code RegisterCommandsEvent}，服务器启动构建命令树时触发）。
     * <p>
     * 总是注册 {@code /difficultyoverhaul}；仅当 {@code compat.override_vanilla_difficulty_command}
     * 打开时，额外把 {@code /difficulty} 注册为等价别名（此时原版注册已被
     * {@code DifficultyCommandMixin} 取消）。
     * <p>
     * 为什么别名受开关控制：{@code /difficulty} 是原版命令名，与本模组语义不同
     * （原版改世界难度，本模组改模式）；若原版命令仍然存在而我们又注册同名节点，
     * Brigadier 会把两者合并（子节点求并集、同名节点的 executor 被后注册者静默覆盖），
     * 出现“补全能用但执行到别人身上”的怪异行为。默认不接管，交还原版。
     */
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        registerCommand(dispatcher, COMMAND_NAME);
        if (isVanillaOverrideEnabled()) {
            registerCommand(dispatcher, "difficulty");
        }
    }

    /**
     * 注册一条完整命令树。
     * <p>
     * 查询对<b>所有玩家</b>开放（不需要权限）；修改仍要求权限等级 2。
     * 原版把整个 {@code /difficulty} 都限制在权限 2，导致普通玩家连“当前是什么难度”
     * 都问不了——本模组的模式是服务器权威值，查询本身没有副作用，没必要限制。
     */
    private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        dispatcher.register(Commands.literal(name)
                .executes(DifficultyOverhaulServer::showDifficulty)
                .then(Commands.argument("difficulty", StringArgumentType.word())
                        .requires(source -> source.hasPermission(2))
                        .suggests((context, builder) -> {
                            for (DifficultyLevel level : DifficultyLevel.values()) {
                                builder.suggest(level.getKey());
                            }
                            return builder.buildFuture();
                        })
                        .executes(DifficultyOverhaulServer::setModeCommand))
                .then(Commands.literal("addpoints")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("points", DoubleArgumentType.doubleArg(0.1D, 1000000000.0D))
                                .executes(DifficultyOverhaulServer::addPointsCommand)))
                .then(Commands.literal("trigger")
                        .requires(source -> source.hasPermission(2))
                        .executes(DifficultyOverhaulServer::triggerProgressionCommand)));
    }

    /**
     * 兼容开关的安全读取。
     * <p>
     * {@code DifficultyCommandMixin} 在服务器构建命令树时（原版注册点）会调用本方法，
     * 此刻万一配置尚未加载（例如配置解析失败），不能让整个服务器启动崩掉——
     * 按“不接管原版命令”的默认语义处理。
     */
    public static boolean isVanillaOverrideEnabled() {
        try {
            return DifficultyOverhaulConfig.overrideVanillaDifficultyCommand();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 查询当前模式（命令根节点的默认执行分支，**不设任何权限要求**，所有玩家可用）。
     * <p>
     * 自动演进开启时额外输出当前存档的难度点数与每档阈值，让“还差多少才升档”是可见信息
     * 而不是隐藏数字；该附加行同样随查询分支对所有人开放。
     */
    private static int showDifficulty(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        DifficultyLevel mode = DifficultyOverhaulConfig.getMode();
        source.sendSuccess(() -> Component.translatable("commands.difficulty.query", mode.getDisplayName()), false);
        if (DifficultyOverhaulConfig.autoProgressionEnabled()) {
            ModeSavedData data = ModeSavedData.get(source.getServer());
            long points = data.getProgressionPointsTenths();
            long required = DifficultyOverhaulConfig.autoProgressionPointsPerLevelTenths();
            source.sendSuccess(() -> Component.translatable("difficulty_overhaul.commands.progression_points",
                    formatPoints(points), formatPoints(required)), false);
        }
        return mode.ordinal();
    }

    /** 把以 0.1 点为单位的整数格式化为 1 位小数的点数文本。 */
    private static String formatPoints(long tenths) {
        return String.format(Locale.ROOT, "%.1f", tenths / 10.0D);
    }

    private static int setModeCommand(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String name = StringArgumentType.getString(context, "difficulty");
        DifficultyLevel mode = DifficultyLevel.byKey(name);
        if (mode == null) {
            throw ERROR_INVALID_MODE.create();
        }
        if (DifficultyOverhaulConfig.autoProgressionLockDifficulty()) {
            throw ERROR_DIFFICULTY_LOCKED.create();
        }
        setMode(context.getSource().getServer(), mode);
        // 极限模式会把低档抬到困难，提示以实际生效档位为准
        DifficultyLevel applied = DifficultyOverhaulConfig.getMode();
        context.getSource().sendSuccess(
                () -> Component.translatable("commands.difficulty.success", applied.getDisplayName()), true);
        // 世界难度被玩家锁定：模式已生效但难度不会被改写，明确告知避免误解
        if (context.getSource().getServer().getWorldData().isDifficultyLocked()) {
            context.getSource().sendSuccess(
                    () -> Component.translatable("difficulty_overhaul.commands.world_difficulty_locked"), false);
        }
        return mode.ordinal();
    }
    private static int addPointsCommand(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        if (!DifficultyOverhaulConfig.autoProgressionActive()) {
            throw ERROR_PROGRESSION_INACTIVE.create();
        }
        MinecraftServer server = source.getServer();
        double amount = DoubleArgumentType.getDouble(context, "points");
        long tenths = Math.max(1L, Math.round(amount * 10.0D));
        awardProgressionPointsAndAdvance(server, null, source.getPlayer(), "command_addpoints", null, tenths);
        ModeSavedData data = ModeSavedData.get(server);
        long points = data.getProgressionPointsTenths();
        long required = DifficultyOverhaulConfig.autoProgressionPointsPerLevelTenths();
        source.sendSuccess(() -> Component.translatable("difficulty_overhaul.commands.points_added",
                formatPoints(tenths), formatPoints(points), formatPoints(required)), true);
        return 1;
    }

    private static int triggerProgressionCommand(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        if (!DifficultyOverhaulConfig.autoProgressionActive()) {
            throw ERROR_PROGRESSION_INACTIVE.create();
        }
        MinecraftServer server = source.getServer();
        if (nextProgressionLevel(DifficultyOverhaulConfig.getMode()) == null) {
            throw ERROR_PROGRESSION_MAX.create();
        }
        if (!triggerProgressionOnce(server, source.getPlayer(), "command_trigger")) {
            source.sendFailure(Component.translatable("difficulty_overhaul.commands.progression_cancelled"));
            return 0;
        }
        DifficultyLevel applied = DifficultyOverhaulConfig.getMode();
        source.sendSuccess(() -> Component.translatable("difficulty_overhaul.commands.trigger_success",
                applied.getDisplayName()), true);
        return 1;
    }
}