package dev.difficultyoverhaul;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.monster.Zombie;

/**
 * 僵尸增援次数与世代上限（所有难度统一生效）。
 * <p>
 * 规则：每只僵尸最多成功召唤 3 次，但上限随增援世代递减：
 * 自然生成的僵尸（第 0 代）最多 3 次，其增援（第 1 代）最多 2 次，
 * 再下一代最多 1 次，第 3 代及以后为 0 次。
 * <p>
 * 数据保存在实体持久化 NBT 中，随存档保存；未写入时世代和已用次数都视为 0。
 * 末日只取消两种原版 -0.05 属性衰减，本上限在所有模式都生效。
 */
public final class ZombieAidHelper {

    public static final int MAX_SUMMONS = 3;
    private static final String TAG_GENERATION = "DifficultyOverhaulAidGeneration";
    private static final String TAG_USED = "DifficultyOverhaulAidSummonsUsed";

    private ZombieAidHelper() {
    }

    public static int generation(Zombie zombie) {
        CompoundTag data = zombie.getPersistentData();
        return Math.max(0, data.getInt(TAG_GENERATION));
    }

    public static int usedSummons(Zombie zombie) {
        CompoundTag data = zombie.getPersistentData();
        return Math.max(0, data.getInt(TAG_USED));
    }

    /** 该僵尸在当前世代还允许成功召唤的次数。 */
    public static int remainingSummons(Zombie zombie) {
        int limit = Math.max(0, MAX_SUMMONS - generation(zombie));
        return Math.max(0, limit - usedSummons(zombie));
    }

    public static boolean canSummon(Zombie zombie) {
        return remainingSummons(zombie) > 0;
    }

    /**
     * 一次增援成功生成后调用：消耗父代一次额度，并把子代标记为下一代。
     * 子代的已用次数初始为 0，所以子代还能按 3 - 子代世代 的额度继续召唤。
     */
    public static void onAidSpawned(Zombie parent, Zombie child) {
        CompoundTag parentData = parent.getPersistentData();
        int parentGeneration = Math.max(0, parentData.getInt(TAG_GENERATION));
        int used = Math.max(0, parentData.getInt(TAG_USED));
        parentData.putInt(TAG_USED, used + 1);

        CompoundTag childData = child.getPersistentData();
        int childGeneration = Math.max(0, parentGeneration + 1);
        childData.putInt(TAG_GENERATION, childGeneration);
        childData.putInt(TAG_USED, 0);
    }

    /** 末日取消原版两种 -0.05 增援充能；其余模式保留原版。 */
    public static boolean shouldSuppressVanillaCharges() {
        return DifficultyOverhaulConfig.getMode() == DifficultyLevel.DOOMSDAY;
    }
}