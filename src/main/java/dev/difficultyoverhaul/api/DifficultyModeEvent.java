package dev.difficultyoverhaul.api;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraftforge.eventbus.api.Event;

/**
 * 模式切换事件的公共基类，携带切换前后的模组模式与原版世界难度。
 *
 * <p>本模组的所有模式切换（{@code /difficulty} 命令、选项界面按钮、随进度自动演进、
 * 通用配置热重载）都汇聚在 {@code DifficultyOverhaulServer#applyMode}，
 * 由该处统一派发 {@link DifficultyModeChangingEvent}（可取消）与
 * {@link DifficultyModeChangedEvent}（已生效通知）。
 *
 * <p>仅在模式真正发生变化时派发——监听方可以认为
 * {@code getOldMode() != getNewMode()} 恒成立；若配置中的模式未变（例如服务器启动
 * 沿用已有模式），只强制世界难度，不派发事件。
 *
 * <p>事件在服务器线程派发（配置热重载会先切回服务器线程）。{@code server} 为当前
 * 服务器实例，集成服务器与专用服务器均为非空。
 *
 * @author THEREDK
 */
@SuppressWarnings("unused")
public abstract class DifficultyModeEvent extends Event {

    private final MinecraftServer server;
    private final DifficultyLevel oldMode;
    private final DifficultyLevel newMode;
    private final Difficulty oldVanillaDifficulty;
    private final Difficulty newVanillaDifficulty;

    protected DifficultyModeEvent(MinecraftServer server, DifficultyLevel oldMode, DifficultyLevel newMode,
                                  Difficulty oldVanillaDifficulty, Difficulty newVanillaDifficulty) {
        this.server = server;
        this.oldMode = oldMode;
        this.newMode = newMode;
        this.oldVanillaDifficulty = oldVanillaDifficulty;
        this.newVanillaDifficulty = newVanillaDifficulty;
    }

    /** 发生切换的服务器实例。 */
    public MinecraftServer getServer() {
        return server;
    }

    /** 切换前的模组模式。 */
    public DifficultyLevel getOldMode() {
        return oldMode;
    }

    /** 切换后的模组模式。 */
    public DifficultyLevel getNewMode() {
        return newMode;
    }

    /** 切换前的原版世界难度（{@code level.dat} 中的值）。 */
    public Difficulty getOldVanillaDifficulty() {
        return oldVanillaDifficulty;
    }

    /**
     * 切换后的原版世界难度。
     * <p>
     * 在 {@link DifficultyModeChangingEvent} 中为<b>期望目标值</b>（和平→和平，其余一律困难）；
     * 在 {@link DifficultyModeChangedEvent} 中为<b>实际写入后的值</b>
     * （极限模式下原版会把非困难值强制为困难，故可能与该模式的目标值不同）。
     */
    public Difficulty getNewVanillaDifficulty() {
        return newVanillaDifficulty;
    }
}
