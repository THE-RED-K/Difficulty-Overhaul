package dev.difficultyoverhaul.api;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.Event;

/**
 * 自动演进的触发源判定事件：让其他模组把自有 Boss/生物纳入“击杀后提升难度”的范围。
 *
 * <p>派发时机：玩家击杀了一只生物，但本模组内置 Boss 判定（{@code forge:bosses} 标签、
 * 配置 {@code auto_progression.mob_whitelist}）认为它<b>不是</b>触发源时，才会派发本事件。
 * 黑名单生物不会派发本事件；普通生物击杀开关开启时，本事件先于普通击杀加分判定执行，
 * 监听方可把它提升为 Boss 级触发源。
 * 监听方调用 {@link #setTriggered(boolean) setTriggered(true)} 即可让这次击杀参与演进。
 *
 * <p>为什么只在“内置判定为否”时派发：内置判定已经为真的情况下结果不受事件影响，
 * 没必要多派发；若需要观察所有击杀，直接监听原版 {@code LivingDeathEvent} 即可。
 *
 * <p>前提：本事件只在自动演进整体启用、当前模式不是和平/末日且该实体不在黑名单时才会到达
 * （见 {@code DifficultyOverhaulConfig#autoProgressionActive()}）。
 *
 * <p>本事件不可取消：{@code setTriggered(false)} 无法否决内置标签（想关掉
 * {@code forge:bosses} 请用配置项 {@code auto_progression.use_forge_bosses_tag}）。
 *
 * @author THEREDK
 */
@SuppressWarnings("unused")
public class ProgressionTriggerEvent extends Event {

    private final LivingEntity killed;
    private final Player killer;
    private boolean triggered;

    public ProgressionTriggerEvent(LivingEntity killed, Player killer) {
        this.killed = killed;
        this.killer = killer;
    }

    /** 被击杀的生物。 */
    public LivingEntity getKilled() {
        return killed;
    }

    /** 完成击杀的玩家。 */
    public Player getKiller() {
        return killer;
    }

    /** 是否被监听方判定为触发源（默认 false）。 */
    public boolean isTriggered() {
        return triggered;
    }

    /** 标记这次击杀应触发难度演进。 */
    public void setTriggered(boolean triggered) {
        this.triggered = triggered;
    }
}
