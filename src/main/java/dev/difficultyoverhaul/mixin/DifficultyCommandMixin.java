package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.server.DifficultyOverhaulServer;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.DifficultyCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 可选地接管原版 {@code /difficulty} 的注册（由
 * {@code compat.override_vanilla_difficulty_command} 控制，<b>默认关闭</b>）。
 * <p>
 * 关闭时（默认）：原版命令保持原样，本模组只提供 {@code /difficultyoverhaul}。
 * 打开时：取消原版注册，随后由 {@code DifficultyOverhaulServer#onRegisterCommands}
 * 在 {@code RegisterCommandsEvent} 里把 {@code /difficulty} 注册成与
 * {@code /difficultyoverhaul} 等价的别名。
 * <p>
 * 为什么默认不接管：{@code /difficulty} 是原版命令名，语义与本模组不同
 * （原版改世界难度、本模组改模式）。若原版命令仍在而本模组也注册同名节点，
 * Brigadier 的 {@code CommandNode#addChild} 会把两者合并——子节点求并集，
 * 同名节点的 executor 被<b>后注册者静默覆盖</b>；此外其他模组若注入原版
 * {@code DifficultyCommand#register}，在被取消后会变成静默不执行的死代码。
 * 这两类问题都比“原版命令设置的难度被难度守卫校正回去”更难排查，故默认避让。
 * <p>
 * 注意：本注入点只是“是否取消原版注册”的开关，不承载任何命令实现；
 * 命令注册统一在 {@code RegisterCommandsEvent} 里完成，两条路径不会重复注册。
 */
@Mixin(DifficultyCommand.class)
public abstract class DifficultyCommandMixin {

    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private static void difficultyOverhaul$cancelVanillaRegistration(CommandDispatcher<CommandSourceStack> dispatcher,
                                                                    CallbackInfo ci) {
        if (DifficultyOverhaulServer.isVanillaOverrideEnabled()) {
            ci.cancel();
        }
    }
}
