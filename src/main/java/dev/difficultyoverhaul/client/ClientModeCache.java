package dev.difficultyoverhaul.client;

import dev.difficultyoverhaul.DifficultyLevel;

/**
 * 客户端缓存的服务端权威模式（由 {@code SyncModePayload} 写入）。
 *
 * <p>与客户端配置里的 {@code client.mode} 是两回事：后者是玩家上次在创建世界/选项界面
 * 里选的模式（新建世界时的初始值），而这里是**当前连接的服务器**实际生效的模式。
 * 联机时二者可能不同，因此不能混用。
 *
 * <p>本类仅客户端加载（只在 {@code playToClient} 的处理里被引用），
 * 不要在公共代码里直接调用。
 *
 * @author THEREDK
 */
public final class ClientModeCache {

    private static volatile DifficultyLevel mode;
    private static volatile boolean locked;

    private ClientModeCache() {
    }

    /** 收到服务端同步包时写入。未知键（版本不一致等）解析为 null，视为未同步。 */
    public static void accept(String key, boolean locked) {
        mode = DifficultyLevel.byKey(key);
        ClientModeCache.locked = locked;
    }

    /** 当前服务器实际生效的模式；尚未同步时返回 null。 */
    public static DifficultyLevel getMode() {
        return mode;
    }

    /** 服务端当前是否锁定手动调整（自动演进进行中）。 */
    public static boolean isLocked() {
        return locked;
    }
}
