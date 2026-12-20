package dev.difficultyoverhaul;

import net.minecraftforge.event.entity.living.ZombieEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * 所有难度统一的僵尸增援硬上限（1.20.1 Forge）。
 * <p>
 * 原版/其它模组可能在 {@link ZombieEvent.SummonAidEvent} 中把结果改为 ALLOW；
 * 这里以 LOWEST 优先级最后裁决：只要该僵尸已经没有可用召唤次数，就强制 DENY。
 * 成功生成后的计数与子代世代登记在 {@code ZombieMixin} 包裹的真实生成调用里完成。
 */
public final class ZombieAidEvents {

    private ZombieAidEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSummonAid(ZombieEvent.SummonAidEvent event) {
        if (!ZombieAidHelper.canSummon(event.getEntity())) {
            event.setResult(Event.Result.DENY);
        }
    }
}