package dev.difficultyoverhaul.api;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

/**
 * 自动演进<b>即将发生</b>时派发，可被其他模组取消。
 *
 * <p>触发条件：玩家击杀了一只被判定为触发源的生物（内置 {@code forge:bosses} 标签 /
 * 配置列表 / {@link ProgressionTriggerEvent}），且当前模式还能继续升档。
 * 取消后本次演进整体不生效：模式、存档数据、世界难度与广播都不变。
 *
 * <p>取消是“这一次”的：下一只触发源被击杀时仍会重新派发。若想长期阻止某类生物，
 * 应在 {@link ProgressionTriggerEvent} 里不标记（或直接关掉对应的配置项）。
 *
 * <p>本事件在服务器线程派发，派发点在模式应用之前，因此监听方读到的
 * {@code DifficultyOverhaulConfig.getMode()} 仍是旧模式。
 *
 * @author THEREDK
 */
@SuppressWarnings("unused")
@Cancelable
public class DifficultyProgressionEvent extends Event {

    private final LivingEntity killed;
    private final Player killer;
    private final DifficultyLevel currentMode;
    private final DifficultyLevel nextMode;

    public DifficultyProgressionEvent(LivingEntity killed, Player killer,
                                      DifficultyLevel currentMode, DifficultyLevel nextMode) {
        this.killed = killed;
        this.killer = killer;
        this.currentMode = currentMode;
        this.nextMode = nextMode;
    }

    /** 被击杀的触发源生物。 */
    public LivingEntity getKilled() {
        return killed;
    }

    /** 完成击杀的玩家。 */
    public Player getKiller() {
        return killer;
    }

    /** 演进前的模式。 */
    public DifficultyLevel getCurrentMode() {
        return currentMode;
    }

    /** 将要切换到的模式（取消后不会生效）。 */
    public DifficultyLevel getNextMode() {
        return nextMode;
    }
}
