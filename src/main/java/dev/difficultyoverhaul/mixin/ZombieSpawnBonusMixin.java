package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 僵尸生成强化：领导者概率（原版 {@code 0.05 × CRD}）与随机索敌加成
 * （原版 {@code random × 1.5 × CRD}）都线性依赖同一个入参。
 * <p>
 * 对外 {@code getSpecialMultiplier()} 已是 {@code CRD/2}，这里把入参乘 2 还原成 CRD，
 * 再乘以配置的整体倍率；方法内另有一处与 CRD 无关的击退抗性随机值（{@code nextDouble() * 0.05F}），
 * 不受影响。
 */
@Mixin(Zombie.class)
public abstract class ZombieSpawnBonusMixin {

    @ModifyVariable(method = "handleAttributes", at = @At("HEAD"), argsOnly = true)
    private float difficultyOverhaul$scaleSpawnBonus(float multiplier) {
        return (float) (multiplier * 2.0D * DifficultyOverhaulConfig.rdZombieSpawnBonusScale());
    }
}
