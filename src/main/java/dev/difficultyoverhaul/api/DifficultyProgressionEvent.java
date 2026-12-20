package dev.difficultyoverhaul.api;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * 自动演进<b>即将发生</b>时派发，可被其他模组取消。
 *
 * <p>触发条件：玩家击杀了一只被判定为触发源的生物（内置 {@code forge:bosses} 标签 /
 * 白名单 / {@link ProgressionTriggerEvent} / 开启普通生物击杀开关后的普通 Mob）、
 * 首次进入计分维度、完成计分进度，或通过指令直接触发演进；该触发不在黑名单中，
 * 且当前模式还能继续升档。取消后本次演进整体不生效：模式、存档数据、世界难度与广播都不变。
 *
 * <p>取消是“这一次”的：下一次触发时仍会重新派发。若想长期阻止某类生物/维度/进度，
 * 应在对应黑白名单或开关里配置。
 *
 * <p>本事件在服务器线程派发，派发点在模式应用之前，因此监听方读到的
 * {@code DifficultyOverhaulConfig.getMode()} 仍是旧模式。
 *
 * @author THEREDK
 */
@SuppressWarnings("unused")
@Cancelable
public class DifficultyProgressionEvent extends Event {

    @Nullable
    private final LivingEntity killed;
    @Nullable
    private final Player killer;
    private final String triggerSource;
    @Nullable
    private final String triggerId;
    private final DifficultyLevel currentMode;
    private final DifficultyLevel nextMode;

    /**
     * 兼容旧版的构造器：用于击杀触发，来源标记为 {@code "mob_kill"}。
     */
    public DifficultyProgressionEvent(LivingEntity killed, Player killer,
                                      DifficultyLevel currentMode, DifficultyLevel nextMode) {
        this(killed, killer, "mob_kill", null, currentMode, nextMode);
    }

    /**
     * 通用构造器。
     *
     * @param killed        被击杀的触发源生物；非击杀触发（维度/进度/指令）时为 {@code null}
     * @param killer        触发该次演进的玩家（命令可由控制台执行，此时为 {@code null}）
     * @param triggerSource 触发来源标识，如 {@code "boss_kill"}、{@code "regular_mob_kill"}、
     *                      {@code "dimension"}、{@code "advancement"}、{@code "command_addpoints"}、
     *                      {@code "command_trigger"}
     * @param triggerId     对应实体/维度/进度的注册 ID；指令触发时为 {@code null}
     * @param currentMode   演进前的模式
     * @param nextMode      将要切换到的模式
     */
    public DifficultyProgressionEvent(@Nullable LivingEntity killed, @Nullable Player killer,
                                      String triggerSource, @Nullable String triggerId,
                                      DifficultyLevel currentMode, DifficultyLevel nextMode) {
        this.killed = killed;
        this.killer = killer;
        this.triggerSource = triggerSource;
        this.triggerId = triggerId;
        this.currentMode = currentMode;
        this.nextMode = nextMode;
    }

    /** 被击杀的触发源生物；维度/进度/指令触发时为 {@code null}。 */
    @Nullable
    public LivingEntity getKilled() {
        return killed;
    }

    /** 完成触发的玩家；控制台指令触发时可能为 {@code null}。 */
    @Nullable
    public Player getKiller() {
        return killer;
    }

    /** 触发来源标识。 */
    public String getTriggerSource() {
        return triggerSource;
    }

    /** 对应实体/维度/进度的注册 ID；指令触发时为 {@code null}。 */
    @Nullable
    public String getTriggerId() {
        return triggerId;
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