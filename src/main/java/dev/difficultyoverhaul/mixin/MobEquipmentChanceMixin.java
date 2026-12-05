package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 把原版三个“×CRD”的装备相关系数换成配置值。
 * <p>
 * 对外 {@code getSpecialMultiplier()} 已重标定为 {@code f = CRD/2}（0~1），
 * 因此这里返回的系数是配置值（CRD 口径）乘 2，语义仍是“概率 = 系数 × CRD”。
 */
@Mixin(Mob.class)
public abstract class MobEquipmentChanceMixin {

    @ModifyConstant(method = "populateDefaultEquipmentSlots", constant = @Constant(floatValue = 0.15F))
    private float difficultyOverhaul$equipmentChance(float original) {
        return DifficultyOverhaulConfig.rdEquipmentChance();
    }

    @ModifyConstant(method = "enchantSpawnedWeapon", constant = @Constant(floatValue = 0.25F))
    private float difficultyOverhaul$weaponEnchantChance(float original) {
        return DifficultyOverhaulConfig.rdWeaponEnchantChance();
    }

    @ModifyConstant(method = "enchantSpawnedArmor", constant = @Constant(floatValue = 0.5F))
    private float difficultyOverhaul$armorEnchantChance(float original) {
        return DifficultyOverhaulConfig.rdArmorEnchantChance();
    }
}
