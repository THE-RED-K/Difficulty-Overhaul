package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 史莱姆额外变大一级的概率系数：原版 {@code 0.5 × CRD}，改为配置值（内部按 f=CRD/2 换算）。
 */
@Mixin(Slime.class)
public abstract class SlimeSizeMixin {

    @ModifyConstant(method = "finalizeSpawn", constant = @Constant(floatValue = 0.5F))
    private float difficultyOverhaul$sizeChance(float original) {
        return DifficultyOverhaulConfig.rdSlimeSizeChance();
    }
}
