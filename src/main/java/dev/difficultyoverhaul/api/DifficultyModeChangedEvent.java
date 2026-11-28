package dev.difficultyoverhaul.api;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;

/**
 * 模式切换<b>已生效</b>后派发（配置、客户端记忆与世界难度均已写入）。
 *
 * <p>此事件不可取消，仅用于通知。监听方可在其中重新扫描已加载实体等
 * “切换后需要跟随变化”的状态。
 *
 * <p>配置热重载（整合包作者手动编辑 {@code difficulty_overhaul-common.toml}
 * 中的 {@code mode}）同样会派发本事件，因此按配置调整难度的附加内容无需关心
 * 切换究竟来自命令、按钮、自动演进还是手改配置文件。
 *
 * @author THEREDK
 */
public class DifficultyModeChangedEvent extends DifficultyModeEvent {

    public DifficultyModeChangedEvent(MinecraftServer server, DifficultyLevel oldMode, DifficultyLevel newMode,
                                      Difficulty oldVanillaDifficulty, Difficulty newVanillaDifficulty) {
        super(server, oldMode, newMode, oldVanillaDifficulty, newVanillaDifficulty);
    }
}
