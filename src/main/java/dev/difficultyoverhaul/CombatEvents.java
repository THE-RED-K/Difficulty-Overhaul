package dev.difficultyoverhaul;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * 怪物护甲后减伤与仇恨传播（1.21.1 NeoForge）。
 * <p>
 * {@link LivingDamageEvent.Pre} 在护甲、抗性、附魔等减伤结算后、吸收结算前触发，
 * 因此直接乘上天启/末日的受伤倍率就能精确表达“护甲后 -25%/-50%”。
 * {@link LivingDamageEvent.Post} 仅在确实造成扣血时传播仇恨。
 */
public final class CombatEvents {

    private CombatEvents() {
    }

    @SubscribeEvent
    public static void onDamagePre(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof Monster) || event.getEntity().level().isClientSide) {
            return;
        }
        double mult = DifficultyOverhaulConfig.incomingDamageMult(DifficultyOverhaulConfig.getMode());
        if (mult != 1.0D) {
            event.setNewDamage((float) (event.getNewDamage() * mult));
        }
    }

    @SubscribeEvent
    public static void onDamagePost(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Monster monster)
                || monster.level().isClientSide
                || event.getNewDamage() <= 0.0F) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof LivingEntity livingAttacker) {
            SensesHelper.propagateAnger(monster, livingAttacker);
        }
    }
}