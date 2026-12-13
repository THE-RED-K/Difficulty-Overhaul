package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 骷髅拾取装备概率系数：原版 {@code 0.55 × CRD}，改为配置值，与僵尸保持一致。
 * <p>
 * 包裹式注入（{@link ModifyExpressionValue}）而非 {@code @ModifyConstant}：
 * 避免与同样修改 {@code 0.55F} 的模组发生"同一常量只能有一个 modifier"的硬冲突。
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonPickupMixin {

    @ModifyExpressionValue(method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "floatValue=0.55F"))
    private float difficultyOverhaul$pickupChance(float original) {
        return (float) DifficultyOverhaulConfig.rdPickupChance();
    }
}
