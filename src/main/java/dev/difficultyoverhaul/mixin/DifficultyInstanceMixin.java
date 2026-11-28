package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.api.MixinPriorities;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 将难度实例的基础难度强制为“困难”（和平模式除外），并统一保证
 * 特殊事件倍率与依赖有效难度的概率项不低于当前模式的下限。
 * <p>
 * 这使游戏内所有按难度分支的逻辑（特殊技能、装备掉落、刷怪等，含其他模组的困难内容）
 * 一律按困难模式判定。有效难度、特殊倍率等字段均由基础难度派生，因此一处修改全局生效。
 * <p>
 * 本类含接管型 {@code @Overwrite}（{@code calculateDifficulty}），按 {@link MixinPriorities}
 * 惯例取最低优先级 {@code TAKE_OVER_FINAL}：接管体最先写入，其它模组的注入仍可叠加其上。
 * 特殊倍率 / 有效难度的下限保底另见 {@link DifficultyInstanceFloorMixin}——它必须在其它模组
 * 的 RETURN 改写之后才执行，因此不能留在本类（本类所有注入都取最低优先级）。
 * <p>
 * 1.21.1 中 {@link DifficultyInstance} 构造函数签名由 1.20.1 的
 * {@code (Difficulty, Difficulty, long, long, float)} 简化为 {@code (Difficulty, long, long, float)}，
 * 第一个参数仍为基础难度（base），因此 ordinal = 0 的注入点不变。
 */
@Mixin(value = DifficultyInstance.class, priority = MixinPriorities.TAKE_OVER_FINAL)
public abstract class DifficultyInstanceMixin {

    @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static Difficulty difficultyOverhaul$forceHard(Difficulty base) {
        if (DifficultyOverhaulConfig.getMode() == DifficultyLevel.PEACEFUL) {
            return base;
        }
        return Difficulty.HARD;
    }

    /**
     * 接管原版难度计算，去掉两处与本模组语义冲突的枝杈：
     * <ul>
     *   <li>区块驻留项在困难难度乘 1.0、其余难度乘 0.75——本模组所有非和平模式
     *       一律按困难判定，保留该分支会让有效难度无谓地随世界难度档位分层；</li>
     *   <li>简单难度把区块驻留项再乘 0.5，属于原版对“简单”的额外削弱。</li>
     * </ul>
     * 接管后改为纯线性累积（基础 0.75 + 世界时间项 + 区块驻留项 + 月相项），
     * 有效难度只随驻留时间与月相自然增长，与世界难度档位无关。
     *
     * @author THEREDK
     * @reason 使用 @Overwrite 彻底接管该方法
     */
    @Overwrite
    private float calculateDifficulty(Difficulty difficulty, long levelTime, long chunkInhabitedTime, float moonPhaseFactor) {
        if (difficulty == Difficulty.PEACEFUL) {
            return 0.0F;
        } else {
            float f = 0.75F;
            float f1 = Mth.clamp(((float)levelTime + -72000.0F) / 1440000.0F, 0.0F, 1.0F) * 0.25F;
            f += f1;
            float f2 = 0.0F;
            f2 += Mth.clamp((float)chunkInhabitedTime / 3600000.0F, 0.0F, 1.0F) * 0.75F;
            f2 += Mth.clamp(moonPhaseFactor * 0.25F, 0.0F, f1);
            f += f2;
            return (float)difficulty.getId() * f;
        }
    }

}