package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.api.MixinPriorities;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 特殊倍率 / 有效难度的“下限保底”。
 *
 * <p><b>为什么单独成类、并取 {@link MixinPriorities#INJECT_LATE}：</b>
 * 这两个方法会被其它模组在 {@code RETURN} 处改写（实测整合包中 majrusz-library 的
 * {@code MixinDifficultyInstance} 就在 {@code getSpecialMultiplier} 的 RETURN 读取返回值
 * 后派发 {@code OnClampedRegionalDifficultyGet} 事件）。若把保底写在接管类
 * （优先级 {@code TAKE_OVER_FINAL}）里、且在 {@code HEAD} 处取消，取消会让方法立即返回，
 * <b>其它模组在 RETURN 处的注入整段不执行</b>，其功能静默失效。
 *
 * <p>改为“最后应用（优先级高于默认 1000）+ 在现值上取 max”后：
 * <ul>
 *   <li>其它模组先按默认优先级完成改写；</li>
 *   <li>本模组只把结果抬到当前模式的下限，不会再抹掉别人的修改；</li>
 *   <li>取消只作用于优先级更高（更晚）的注入，而本类已是 1500，影响面极小。</li>
 * </ul>
 *
 * <p>下限语义：原版 {@code getSpecialMultiplier()} 在有效难度 eff∈[2.0, 4.0] 时线性映射到
 * [0.0, 1.0]；{@code getEffectiveDifficulty()} 的保底因此换算为 {@code 2.0 + 2.0*floor}，
 * 使僵尸点燃、尸壳饥饿、骷髅陷阱马等直接读取有效难度的分支与特殊倍率完全对齐。
 * 和平 / 休闲的 floor 为 0，等效于不处理，概率保持原版自然浮动。
 */
@Mixin(value = DifficultyInstance.class, priority = MixinPriorities.INJECT_LATE)
public abstract class DifficultyInstanceFloorMixin {

    @Inject(method = "getSpecialMultiplier", at = @At("RETURN"), cancellable = true)
    private void difficultyOverhaul$applySpecialMultiplierFloor(CallbackInfoReturnable<Float> cir) {
        float floor = (float) DifficultyOverhaulConfig.specialMultiplierFloor(DifficultyOverhaulConfig.getMode());
        if (floor <= 0.0F) {
            return;
        }
        cir.setReturnValue(Math.max(cir.getReturnValueF(), floor));
    }

    @Inject(method = "getEffectiveDifficulty", at = @At("RETURN"), cancellable = true)
    private void difficultyOverhaul$applyEffectiveDifficultyFloor(CallbackInfoReturnable<Float> cir) {
        float floor = (float) DifficultyOverhaulConfig.specialMultiplierFloor(DifficultyOverhaulConfig.getMode());
        if (floor <= 0.0F) {
            return;
        }
        cir.setReturnValue(Math.max(cir.getReturnValueF(), 2.0F + 2.0F * floor));
    }
}
