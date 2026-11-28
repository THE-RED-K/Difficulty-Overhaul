package dev.difficultyoverhaul.network;

import dev.difficultyoverhaul.DifficultyOverhaul;
import dev.difficultyoverhaul.DifficultyLevel;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：同步当前模式与服务端是否锁定手动调整。
 *
 * <p>为什么需要：本模组的模式存在 COMMON 配置里，而 COMMON 配置不会同步给客户端
 * （联机时各自读本地文件）。没有这个包，多人客户端根本无从得知服务端当前模式——
 * 非 OP 既不能改也不能查询，客户端任何 UI/HUD 都只能显示本地那份可能过期的值。
 *
 * <p>发送时机：玩家登录（{@code PlayerLoggedInEvent}）与每次模式真正变化后（含配置热重载）。
 * 客户端把结果缓存在 {@code ClientModeCache}，供 F3 调试行与其他模组读取。
 *
 * @author THEREDK
 */
public record SyncModePayload(String mode, boolean locked) implements CustomPacketPayload {

    public static final Type<SyncModePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(DifficultyOverhaul.MOD_ID, "sync_mode"));

    /**
     * 编码器基类型取 {@link ByteBuf} 而非 {@code RegistryFriendlyByteBuf}：
     * 字符串与布尔不涉及注册表查找，宽基类型可直接复用，且 {@code ByteBuf}
     * 是 {@code RegistryFriendlyByteBuf} 的父类型（满足注册接口的 {@code ? super} 约束）。
     */
    public static final StreamCodec<ByteBuf, SyncModePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SyncModePayload::mode,
            ByteBufCodecs.BOOL, SyncModePayload::locked,
            SyncModePayload::new);

    /** 由模式枚举构造（避免各处重复写 getKey）。 */
    public static SyncModePayload of(DifficultyLevel mode, boolean locked) {
        return new SyncModePayload(mode.getKey(), locked);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
