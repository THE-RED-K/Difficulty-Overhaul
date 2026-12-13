package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 史莱姆额外变大一级的概率系数：原版 {@code 0.5 × CRD}，改为配置值（内部按 f=CRD/2 换算）。
 * <p>
 * 用包裹式注入（{@link ModifyExpressionValue}）替换 {@code @ModifyConstant}，
 * 以便与同样调整史莱姆生成概率的模组共存。
 */
@Mixin(Slime.class)
public abstract class SlimeSizeMixin {

    @ModifyExpressionValue(method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "floatValue=0.5F"))
    private float difficultyOverhaul$sizeChance(float original) {
        return DifficultyOverhaulConfig.rdSlimeSizeChance();
    }
}
