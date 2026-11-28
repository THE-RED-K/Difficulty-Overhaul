package dev.difficultyoverhaul.config;

import dev.difficultyoverhaul.server.DifficultyOverhaulServer;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * 通用配置热重载联动：整合包作者手改 {@code difficulty_overhaul-common.toml} 后，
 * 把“配置里的模式”同步到世界难度、客户端记忆与 {@code DifficultyModeChangedEvent}。
 * <p>
 * 为什么需要：Forge 用 nightconfig 的 {@code FileWatcher} 监听配置文件
 * （{@code ConfigFileTypeHandler#reader} 里 {@code FileWatcher.defaultInstance().addWatch}），
 * 改动会触发热重载并把新值写进配置对象——若不在这里补一次应用，
 * 各倍率（每次调用实时读配置）已经按新模式生效，而世界难度与客户端记忆仍停在旧模式，
 * 出现“模式显示旧档、实际伤害新档”的半生效状态。
 * <p>
 * 注意：{@code ModConfigEvent} 实现 {@code IModBusEvent}，必须注册在 mod 事件总线上，
 * 不能注册到 {@code MinecraftForge.EVENT_BUS}。
 * <p>
 * 线程：监听回调由 nightconfig 的 WatchService 线程触发，而模式写入与会话状态修改
 * 必须回到服务器线程，故统一 {@code server.execute(...)} 转发。主菜单/世界未运行时
 * 直接返回，交由 {@code ServerStartingEvent} 在下次启动时统一应用。
 *
 * @author THEREDK
 */
public final class ConfigReloadHandler {

    private ConfigReloadHandler() {
    }

    @SubscribeEvent
    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        ModConfig config = event.getConfig();
        // 只关心本模组的通用配置：CLIENT 配置只影响创建世界界面的初始值，无需联动世界难度
        if (config.getType() != ModConfig.Type.COMMON || config.getSpec() != DifficultyOverhaulConfig.SPEC) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        // 倍率等数值是按配置解析后缓存的，文件变了必须先失效
        DifficultyOverhaulConfig.invalidateTunings();
        server.execute(() -> DifficultyOverhaulServer.onModeConfigReloaded(server));
    }
}
