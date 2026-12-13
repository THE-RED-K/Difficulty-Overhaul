package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 把原版三个"×CRD"的装备相关系数换成配置值。
 * <p>
 * 对外 {@code getSpecialMultiplier()} 已重标定为 {@code f = CRD/2}（0~1），
 * 因此这里返回的系数是配置值（CRD 口径）乘 2，语义仍是"概率 = 系数 × CRD"。
 * <p>
 * 三处均使用包裹式注入（{@link ModifyExpressionValue}）而非 {@code @ModifyConstant}：
 * 装备/附魔概率是众多整合包模组都会改的热点常量，包裹式可与它们共存。
 */
@Mixin(Mob.class)
public abstract class MobEquipmentChanceMixin {

    @ModifyExpressionValue(method = "populateDefaultEquipmentSlots",
            at = @At(value = "CONSTANT", args = "floatValue=0.15F"))
    private float difficultyOverhaul$equipmentChance(float original) {
        return DifficultyOverhaulConfig.rdEquipmentChance();
    }

    @ModifyExpressionValue(method = "enchantSpawnedWeapon",
            at = @At(value = "CONSTANT", args = "floatValue=0.25F"))
    private float difficultyOverhaul$weaponEnchantChance(float original) {
        return DifficultyOverhaulConfig.rdWeaponEnchantChance();
    }

    @ModifyExpressionValue(method = "enchantSpawnedArmor",
            at = @At(value = "CONSTANT", args = "floatValue=0.5F"))
    private float difficultyOverhaul$armorEnchantChance(float original) {
        return DifficultyOverhaulConfig.rdArmorEnchantChance();
    }
}
