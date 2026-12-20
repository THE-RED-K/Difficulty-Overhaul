package dev.difficultyoverhaul;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 怪物护甲后减伤与仇恨传播（1.20.1 Forge）。
 * <p>
 * {@link LivingDamageEvent} 在护甲、抗性、附魔和吸收结算之后触发；本事件拿到的是
 * 穿透吸收后、实际扣除生命的伤害，因此乘上天启/末日的受伤倍率即可保证减伤发生在护甲之后。
 * （若怪物带有伤害吸收，减伤只作用于扣除生命的剩余部分；原版怪物通常没有吸收。）
 */
public final class CombatEvents {

    private CombatEvents() {
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        if (!(event.getEntity() instanceof Monster monster) || monster.level().isClientSide) {
            return;
        }
        float amount = event.getAmount();
        if (amount <= 0.0F) {
            return;
        }

        double mult = DifficultyOverhaulConfig.incomingDamageMult(DifficultyOverhaulConfig.getMode());
        if (mult != 1.0D) {
            event.setAmount((float) (amount * mult));
        }

        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof LivingEntity livingAttacker) {
            SensesHelper.propagateAnger(monster, livingAttacker);
        }
    }
}