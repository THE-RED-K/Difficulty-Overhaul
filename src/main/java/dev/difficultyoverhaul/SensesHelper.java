package dev.difficultyoverhaul;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * 天启/末日的感知层特性。
 * <p>
 * 穿墙索敌：当当前模式为天启或末日时，敌对生物（Monster）的索敌条件与目标保持
 * 不再受视线阻挡；仍然受索敌距离、攻击规则等原版条件限制。
 * 仇恨传播：敌对生物实际受伤后，将攻击者仇恨传播给附近没有目标的同类怪物，不检查视线。
 * 由于路径寻找与近战攻击仍遵循原版规则，怪物可以隔墙锁定并寻路，但不能隔墙造成伤害。
 */
public final class SensesHelper {

    private SensesHelper() {
    }

    /** 当前模式是否启用天启/末日的感知层特性。 */
    public static boolean active() {
        return DifficultyOverhaulConfig.getMode().hasPiercingSenses();
    }

    /** 该生物是否应忽略索敌视线检查（仅敌对 Monster）。 */
    public static boolean ignoresLineOfSight(Mob mob) {
        return mob instanceof Monster && active();
    }

    /**
     * 将受害者受到的攻击传播给附近的空闲同类怪物。只传播一跳，不递归广播；
     * 被拉来的怪物之后自己受击时仍会再次触发传播。
     */
    public static void propagateAnger(LivingEntity victim, LivingEntity attacker) {
        if (!active() || !(victim instanceof Monster) || attacker == victim || attacker == null) {
            return;
        }
        if (!(victim.level() instanceof ServerLevel level) || !victim.canAttack(attacker)) {
            return;
        }
        double range = victim.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (range <= 0.0D) {
            return;
        }
        AABB search = victim.getBoundingBox().inflate(range, 10.0D, range);
        List<Monster> peers = level.getEntitiesOfClass(Monster.class, search, candidate ->
                candidate != victim
                        && candidate.isAlive()
                        && candidate.getTarget() == null
                        && candidate.getClass() == victim.getClass()
                        && Math.abs(candidate.getY() - victim.getY()) <= 10.0D
                        && candidate.distanceToSqr(victim) <= range * range
                        && candidate.canAttack(attacker));
        for (Monster peer : peers) {
            // 过滤回调已检查 getTarget()==null；列表内不会互相影响目标。
            peer.setTarget(attacker);
        }
    }
}