package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Husk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 尸壳饥饿时长：原版 140×⌊RD⌋ tick（每整数 7 秒）→ 160×⌊RD⌋ tick（每整数 8 秒）。
 */
@Mixin(Husk.class)
public abstract class HuskHungerMixin {

    @ModifyConstant(method = "doHurtTarget", constant = @Constant(intValue = 140))
    private int difficultyOverhaul$hungerTicks(int original) {
        return DifficultyOverhaulConfig.rdHuskHungerTicks();
    }
}
