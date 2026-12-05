package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 骷髅拾取装备概率：0.55×CRD → 0.5×CRD，与僵尸保持一致。
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonPickupMixin {

    @ModifyConstant(method = "finalizeSpawn", constant = @Constant(floatValue = 0.55F))
    private float difficultyOverhaul$pickupChance(float original) {
        return (float) DifficultyOverhaulConfig.rdPickupChance();
    }
}
