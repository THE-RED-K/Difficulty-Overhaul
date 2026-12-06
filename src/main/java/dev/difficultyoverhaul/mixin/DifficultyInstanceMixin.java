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
 * 区域难度（RD）与限幅区域难度（CRD）的全量接管。
 *
 * <p><b>公式：</b>
 * <pre>
 * T = clamp(世界年龄 / D, 0, 1)
 * C = clamp(区块驻留 / D, 0, 1)     D = time_scale_days（默认 150 游戏日）
 * M = min(月相, T)
 * x = (wT×T + wC×C + wM×M) / (wT+wC+wM)   ∈ [0, 1]（权重可配置）
 * RD = 8 × x × (rd_cap / 8) × C^e        e = local_familiarity_exponent（默认 1）
 * CRD = RD / 4                     ∈ [0, 2]，不做钳位
 * 对外 getSpecialMultiplier() = CRD / 2  ∈ [0, 1]
 * </pre>
 *
 * <p>基础难度只保留“和平 → 0”与“非和平一律按困难报告”（给其它模组看），
 * 不再参与 RD 计算，因此世界难度被改写也不会让 RD 跳变。
 *
 * <p>{@code getSpecialMultiplier()} 不再使用原版的分段钳位，直接线性外推为 RD/4；
 * 这也是 0.5×CRD 的拾取率能在 RD=8 时恰好 100% 的前提。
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
     * 接管原版难度计算：两条时钟统一为 150 游戏日、从 0 起算、两条款同起同落。
     *
     * @author THEREDK
     * @reason 语义完全替换：原版公式把世界难度乘进结果，且两条时钟封顶时长不同
     */
    @Overwrite
    private float calculateDifficulty(Difficulty difficulty, long levelTime, long chunkInhabitedTime, float moonPhaseFactor) {
        if (difficulty == Difficulty.PEACEFUL) {
            return 0.0F;
        }
        float capFactor = DifficultyOverhaulConfig.rdCapFactor();
        if (capFactor <= 0.0F) {
            return 0.0F;
        }
        float scale = DifficultyOverhaulConfig.rdTimeScaleTicks();
        float t = Mth.clamp((float) levelTime / scale, 0.0F, 1.0F);
        float c = Mth.clamp((float) chunkInhabitedTime / scale, 0.0F, 1.0F);
        float m = Math.min(moonPhaseFactor, t);
        double[] weights = DifficultyOverhaulConfig.rdWeights();
        double sum = weights[0] + weights[1] + weights[2];
        float x = (float) ((weights[0] * t + weights[1] * c + weights[2] * m) / sum);
        // 局部门：未驻留的区块 C=0 → RD=0 → 所有特殊事件静默归零（原版语义）。
        // 指数 0 时 Math.pow(0,0)=1，等于完整关闭局部性。
        // 常见取值走快路径，避免每次查询都调用 Math.pow（生成/受伤路径上的热方法）。
        float exponent = DifficultyOverhaulConfig.rdLocalFamiliarityExponent();
        float gate = exponent == 1.0F ? c
                : exponent == 0.0F ? 1.0F
                : (float) Math.pow(c, exponent);
        return 8.0F * x * capFactor * gate;
    }

    /**
     * 对外暴露的限幅区域难度：{@code f = CRD / 2 = RD / 8}，范围 0~1。
     * <p>
     * 这是与第三方模组兼容的“归一化重标定”：原版与本模组都通过这个方法取值，
     * 无法按调用者分流，因此把公开值压回 0~1（第三方无感），由本模组把
     * 各消费点的系数乘 2 来维持“概率 = 系数 × CRD”的内部语义。
     * 与直接钳位不同，f 在 RD 上限处才饱和，曲线不会被截断。
     *
     * @author THEREDK
     * @reason 取消原版分段钳位并重标定为 0~1，供第三方与配置统一使用
     */
    @Overwrite
    public float getSpecialMultiplier() {
        return ((DifficultyInstance) (Object) this).getEffectiveDifficulty() / 8.0F;
    }

    /**
     * 原版 1.20.1 没有任何调用点，恒为 true 只影响第三方查询。
     *
     * @author THEREDK
     * @reason 本模组不使用“是否困难”作为门限
     */
    @Overwrite
    public boolean isHard() {
        return true;
    }

    /**
     * 恢复原版比较语义：幻术师（阈值 1.0）与幻影（阈值 rand×3）都必须由 RD 决定。
     * <p>
     * 若让“≤1 恒真”，局部门关闭（C=0）时幻术师仍会致盲，破坏“特殊事件静默归零”的完整语义。
     *
     * @author THEREDK
     * @reason 局部门引入后，所有阈值型事件都必须跟随 RD
     */
    @Overwrite
    public boolean isHarderThan(float value) {
        return ((DifficultyInstance) (Object) this).getEffectiveDifficulty() > value;
    }

}
