package dev.difficultyoverhaul.server;

import dev.difficultyoverhaul.DifficultyLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 存档级的当前模式（{@code world/data/difficulty_overhaul.dat}）。
 *
 * <p>为什么需要：模式原先只存在全局的 COMMON 配置里，于是“难度模式”实际是世界之间共享的
 * ——新建一个世界会沿用上一个世界的模式，整合包作者也无法为不同存档设定不同难度。
 * 把模式写进存档后，每个世界各记各的，配置中的 {@code mode} 退化为“新世界的默认值”。
 *
 * <p>兼容旧存档：数据不存在时由 {@code DifficultyOverhaulServer#onServerStarting}
 * 以配置值作为种子写入，因此升级后第一次进入旧世界仍沿用原来的全局模式。
 *
 * @author THEREDK
 */
public final class ModeSavedData extends SavedData {

    /** 数据文件名（不含扩展名）：world/data/difficulty_overhaul.dat */
    private static final String DATA_NAME = "difficulty_overhaul";
    private static final String MODE_KEY = "mode";

    /** null 表示该存档还没有记录（旧存档首次加载）。 */
    private DifficultyLevel mode;

    public ModeSavedData() {
    }

    public ModeSavedData(DifficultyLevel mode) {
        this.mode = mode;
    }

    /** 从存档读取；键缺失或非法（例如手动改坏了存档、模式枚举被删）时视为未记录。 */
    public static ModeSavedData load(CompoundTag tag) {
        DifficultyLevel level = tag.contains(MODE_KEY, Tag.TAG_STRING)
                ? DifficultyLevel.byKey(tag.getString(MODE_KEY))
                : null;
        return new ModeSavedData(level);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (mode != null) {
            tag.putString(MODE_KEY, mode.getKey());
        }
        return tag;
    }

    /** 该存档记录的模式；null 表示尚未初始化。 */
    public DifficultyLevel getMode() {
        return mode;
    }

    /** 写入模式并标记为待保存（世界下次保存时落盘）。 */
    public void setMode(DifficultyLevel mode) {
        this.mode = mode;
        setDirty();
    }

    /** 取得（必要时创建）当前服务器的模式数据。 */
    public static ModeSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(ModeSavedData::load, ModeSavedData::new, DATA_NAME);
    }
}
