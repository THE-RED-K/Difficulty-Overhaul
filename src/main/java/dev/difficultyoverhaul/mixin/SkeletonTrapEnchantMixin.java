package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.animal.horse.SkeletonTrapGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 骷髅陷阱马的装备附魔等级同样改为 {@code (int)(f × rand(N))}（主手与头盔两处）：
 * 随机上限 18 → 配置值，固定 +5 底数 → 0。
 * <p>
 * 两个常量在方法体里各出现两次，故沿用 {@code require = 2}；注入方式改为包裹式
 * （{@link ModifyExpressionValue}），可与其它模组对同一常量的修改共存。
 */
@Mixin(SkeletonTrapGoal.class)
public abstract class SkeletonTrapEnchantMixin {

    @ModifyExpressionValue(method = "createSkeleton",
            at = @At(value = "CONSTANT", args = "intValue=18"), require = 2)
    private int difficultyOverhaul$enchantLevelRange(int original) {
        return DifficultyOverhaulConfig.rdEnchantLevelRoll();
    }

    @ModifyExpressionValue(method = "createSkeleton",
            at = @At(value = "CONSTANT", args = "floatValue=5.0F"), require = 2)
    private float difficultyOverhaul$removeFlatBonus(float original) {
        return 0.0F;
    }
}
