package dev.difficultyoverhaul.network;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.client.ClientModeCache;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务端 → 客户端：同步当前模式与服务端是否锁定手动调整。
 *
 * <p>为什么需要：本模组的模式存在 COMMON 配置里，而 COMMON 配置不会同步给客户端
 * （联机时各自读本地文件）。没有这个包，多人客户端根本无从得知服务端当前模式——
 * 非 OP 既不能改也不能查询，客户端的任何 UI/HUD 都只能显示本地那份可能过期的值。
 *
 * <p>发送时机：玩家登录（{@code PlayerLoggedInEvent}）与每次模式真正变化后（含配置热重载）。
 * 客户端把结果缓存在 {@link ClientModeCache}，供 F3 调试行与其他模组读取。
 *
 * <p>注意：{@link ClientModeCache} 是客户端专用类，必须经 {@link DistExecutor}
 * 延迟按侧调用——直接引用会在专用服务端触发类加载而崩服。
 *
 * @author THEREDK
 */
public record SyncModePacket(String mode, boolean locked) {

    /** 编码：模式键 + 锁定标记。 */
    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(mode);
        buf.writeBoolean(locked);
    }

    /** 解码：与 {@link #encode} 严格对称。 */
    public static SyncModePacket decode(FriendlyByteBuf buf) {
        return new SyncModePacket(buf.readUtf(), buf.readBoolean());
    }

    /** 主线程处理：写入客户端缓存。 */
    public void handle(Supplier<NetworkEvent.Context> context) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientModeCache.accept(mode, locked));
        context.get().setPacketHandled(true);
    }

    /** 由模式枚举构造（避免各处重复写 getKey）。 */
    public static SyncModePacket of(DifficultyLevel mode, boolean locked) {
        return new SyncModePacket(mode.getKey(), locked);
    }
}
