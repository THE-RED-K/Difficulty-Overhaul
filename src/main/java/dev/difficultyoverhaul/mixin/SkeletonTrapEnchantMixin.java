package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.animal.horse.SkeletonTrapGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 骷髅陷阱马的装备附魔等级同样改为 {@code (int)(f × rand(N))}（主手与头盔两处）：
 * 随机上限 18 → 配置值，固定 +5 底数 → 0。
 */
@Mixin(SkeletonTrapGoal.class)
public abstract class SkeletonTrapEnchantMixin {

    @ModifyConstant(method = "createSkeleton", constant = @Constant(intValue = 18), require = 2)
    private int difficultyOverhaul$enchantLevelRange(int original) {
        return DifficultyOverhaulConfig.rdEnchantLevelRoll();
    }

    @ModifyConstant(method = "createSkeleton", constant = @Constant(floatValue = 5.0F), require = 2)
    private float difficultyOverhaul$removeFlatBonus(float original) {
        return 0.0F;
    }
}
