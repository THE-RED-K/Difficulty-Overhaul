package dev.difficultyoverhaul.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.DoorInteractGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取 {@link DoorInteractGoal} 的受保护字段（mob/doorPos 定义在父类，不能直接在子类 Mixin 中 @Shadow）。
 */
@Mixin(DoorInteractGoal.class)
public interface DoorInteractGoalAccessor {

    @Accessor("mob")
    Mob difficultyOverhaul$getMob();

    @Accessor("doorPos")
    BlockPos difficultyOverhaul$getDoorPos();
}