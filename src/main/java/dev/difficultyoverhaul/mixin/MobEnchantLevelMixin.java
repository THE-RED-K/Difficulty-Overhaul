package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 生成时的附魔等级：{@code (int)(5 + f × rand(18))} → {@code (int)(f × rand(N))}。
 * <p>
 * 去掉原版的固定 +5 底数，并把随机上限提到配置值（默认 51，即最大 50，约为原版 22 的两倍）。
 * f 是重标定后的 0~1 值，因此不需要再乘 2。
 */
@Mixin(Mob.class)
public abstract class MobEnchantLevelMixin {

    @ModifyConstant(method = {"enchantSpawnedWeapon", "enchantSpawnedArmor"},
            constant = @Constant(intValue = 18))
    private int difficultyOverhaul$enchantLevelRange(int original) {
        return DifficultyOverhaulConfig.rdEnchantLevelRoll();
    }

    @ModifyConstant(method = {"enchantSpawnedWeapon", "enchantSpawnedArmor"},
            constant = @Constant(floatValue = 5.0F))
    private float difficultyOverhaul$removeFlatBonus(float original) {
        return 0.0F;
    }
}
