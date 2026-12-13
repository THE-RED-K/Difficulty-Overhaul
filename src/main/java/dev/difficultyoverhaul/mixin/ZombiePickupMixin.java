package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 僵尸拾取装备概率系数：原版 {@code 0.55 × CRD}，改为配置值。
 * <p>
 * 用 {@link ModifyExpressionValue} 包裹常量表达式，而不是 {@code @ModifyConstant}：
 * 同一个常量上原版 Mixin 只允许一个 modifier 存活，别的模组若也改了 {@code 0.55F}
 * 会直接注入失败并可能拖崩启动；包裹式注入可以与它们共存，最终值仍由本模组裁决。
 */
@Mixin(Zombie.class)
public abstract class ZombiePickupMixin {

    @ModifyExpressionValue(method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "floatValue=0.55F"))
    private float difficultyOverhaul$pickupChance(float original) {
        return (float) DifficultyOverhaulConfig.rdPickupChance();
    }
}
