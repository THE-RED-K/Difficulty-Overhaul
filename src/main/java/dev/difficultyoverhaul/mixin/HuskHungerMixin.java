package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Husk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 尸壳饥饿时长系数：原版 {@code 140 × ⌊RD⌋} tick（每整数 7 秒），改为配置值。
 * <p>
 * 用包裹式注入（{@link ModifyExpressionValue}）替换 {@code @ModifyConstant}。
 */
@Mixin(Husk.class)
public abstract class HuskHungerMixin {

    @ModifyExpressionValue(method = "doHurtTarget",
            at = @At(value = "CONSTANT", args = "intValue=140"))
    private int difficultyOverhaul$hungerTicks(int original) {
        return DifficultyOverhaulConfig.rdHuskHungerTicks();
    }
}
