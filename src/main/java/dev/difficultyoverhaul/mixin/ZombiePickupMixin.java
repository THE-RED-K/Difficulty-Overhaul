package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 僵尸拾取装备概率：0.55×CRD → 0.5×CRD。
 * 配合 CRD 线性外推到 2，拾取率在 RD=8 时恰好 100%。
 */
@Mixin(Zombie.class)
public abstract class ZombiePickupMixin {

    @ModifyConstant(method = "finalizeSpawn", constant = @Constant(floatValue = 0.55F))
    private float difficultyOverhaul$pickupChance(float original) {
        return (float) DifficultyOverhaulConfig.rdPickupChance();
    }
}
