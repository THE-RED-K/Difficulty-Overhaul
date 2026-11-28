package dev.difficultyoverhaul.network;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.DifficultyOverhaul;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 网络通道：目前仅有「服务端 → 客户端」的模式同步包。
 *
 * <p>通道在类加载时向 {@code NetworkRegistry} 注册，故 {@link #register()} 必须在
 * mod 构造期调用一次（由 {@link DifficultyOverhaul} 完成）。
 *
 * <p>协议版本固定为 {@code "1"}：客户端与服务端版本不一致时由 Forge 直接拒绝连接，
 * 避免新旧协议混发导致解码错位。
 *
 * @author THEREDK
 */
public final class DifficultyOverhaulNetwork {

    private static final String PROTOCOL_VERSION = "1";
    private static int nextMessageId;

    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            // 通道名用 ResourceLocation，命名空间固定为 mod id
            // （用 fromNamespaceAndPath 而非构造函数：1.20.1 映射已把构造标记为待删除）
            .named(ResourceLocation.fromNamespaceAndPath(DifficultyOverhaul.MOD_ID, "main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

    private DifficultyOverhaulNetwork() {
    }

    /** 注册全部包（mod 构造期调用一次）。 */
    public static void register() {
        CHANNEL.messageBuilder(SyncModePacket.class, nextMessageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SyncModePacket::encode)
                .decoder(SyncModePacket::decode)
                .consumerMainThread(SyncModePacket::handle)
                .add();
    }

    /** 向单个玩家同步当前模式（登录时调用）。 */
    public static void syncTo(ServerPlayer player, DifficultyLevel mode, boolean locked) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), SyncModePacket.of(mode, locked));
    }

    /**
     * 向所有在线玩家广播当前模式（切换/热重载后调用）。
     * 无人在线时直接跳过，避免无意义地构造与分发数据包。
     */
    public static void syncToAll(MinecraftServer server, DifficultyLevel mode, boolean locked) {
        if (server.getPlayerList().getPlayerCount() == 0) {
            return;
        }
        CHANNEL.send(PacketDistributor.ALL.noArg(), SyncModePacket.of(mode, locked));
    }
}
