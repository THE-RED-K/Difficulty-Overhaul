package dev.difficultyoverhaul.api;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * 模式切换<b>即将生效</b>时派发，可被其他模组取消。
 *
 * <p>取消后本次切换整体不生效：通用配置中的模式、客户端记忆、世界难度全部保持不变
 * （不会出现“配置已是新模式、世界难度仍是旧值”的半生效状态）。
 * 取消只对本次切换有效，后续切换仍会重新派发。
 *
 * <p>注意：由配置文件热重载触发的切换<b>不派发本事件</b>（也不可取消）——
 * 配置文件本身已经是权威来源，无法“撤销”作者手写的值；该路径只派发
 * {@link DifficultyModeChangedEvent}。
 *
 * @author THEREDK
 */
public class DifficultyModeChangingEvent extends DifficultyModeEvent implements ICancellableEvent {

    public DifficultyModeChangingEvent(MinecraftServer server, DifficultyLevel oldMode, DifficultyLevel newMode,
                                       Difficulty oldVanillaDifficulty, Difficulty newVanillaDifficulty) {
        super(server, oldMode, newMode, oldVanillaDifficulty, newVanillaDifficulty);
    }
}
