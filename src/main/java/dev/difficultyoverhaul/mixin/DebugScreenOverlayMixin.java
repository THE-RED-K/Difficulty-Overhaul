package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.client.ClientModeCache;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 在 F3 调试界面的左侧信息列表末尾追加一行当前难度模式。
 *
 * <p>数据来源是服务端同步包（{@link ClientModeCache}）：单人与多人一致，
 * 多人时显示的是服务器实际生效的模式，而不是客户端本地配置里可能过期的值。
 * 未收到同步（尚未进服）时显示“未同步”。
 *
 * <p>这是同步机制的主要消费点——用于验证同步链路，也给玩家一个不依赖 OP 权限
 * 就能看到当前模式的途径（{@code /difficulty} 查询同样已对所有人开放）。
 *
 * <p>调试界面是纯文本 {@code List<String>}，故这里用 {@code getString()} 取无样式文本。
 *
 * @author THEREDK
 */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenOverlayMixin {

    @Inject(method = "getGameInformation", at = @At("RETURN"))
    private void difficultyOverhaul$appendModeLine(CallbackInfoReturnable<List<String>> cir) {
        List<String> lines = cir.getReturnValue();
        if (lines == null) {
            return;
        }
        DifficultyLevel mode = ClientModeCache.getMode();
        if (mode == null) {
            lines.add(Component.translatable("difficulty_overhaul.debug.mode_unknown").getString());
            return;
        }
        Component line = ClientModeCache.isLocked()
                ? Component.translatable("difficulty_overhaul.debug.mode_locked", mode.getDisplayName())
                : Component.translatable("difficulty_overhaul.debug.mode", mode.getDisplayName());
        lines.add(line.getString());
    }
}
