package dev.difficultyoverhaul.network;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.client.ClientModeCache;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * 网络通道：目前仅有「服务端 → 客户端」的模式同步包。
 *
 * <p>1.21.1 使用 {@link CustomPacketPayload} + {@link net.minecraft.network.codec.StreamCodec}
 * 的新载荷 API，注册入口是 mod 事件总线上的 {@link RegisterPayloadHandlersEvent}
 * （由 {@code DifficultyOverhaul} 构造期 {@code modEventBus.addListener(...)} 挂上）。
 *
 * <p>协议版本固定为 {@code "1"}：客户端与服务端版本不一致时由 NeoForge 直接拒绝连接，
 * 避免新旧协议混发导致解码错位。
 *
 * <p>注意：{@code ClientModeCache} 是客户端专用类，只在 {@code playToClient} 的处理
 * 里被引用，专用服务端永远不会执行到该 lambda——这是 NeoForge 的标准写法。
 *
 * @author THEREDK
 */
public final class DifficultyOverhaulNetwork {

    private static final String PROTOCOL_VERSION = "1";

    private DifficultyOverhaulNetwork() {
    }

    /** 注册同步包（mod 事件总线）。 */
    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL_VERSION).playToClient(
                SyncModePayload.TYPE,
                SyncModePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> ClientModeCache.accept(payload.mode(), payload.locked())));
    }

    /** 向单个玩家同步当前模式（登录时调用）。 */
    public static void syncTo(ServerPlayer player, DifficultyLevel mode, boolean locked) {
        PacketDistributor.sendToPlayer(player, SyncModePayload.of(mode, locked));
    }

    /**
     * 向所有在线玩家广播当前模式（切换/热重载后调用）。
     * 无人在线时直接跳过，避免无意义地构造与分发数据包。
     */
    public static void syncToAll(MinecraftServer server, DifficultyLevel mode, boolean locked) {
        if (server.getPlayerList().getPlayerCount() == 0) {
            return;
        }
        PacketDistributor.sendToAllPlayers(SyncModePayload.of(mode, locked));
    }
}
