package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.DoorBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 末日“破门必成功”：允许末日僵尸无视生物破坏规则直接开始破门。
 * <p>
 * 只放行门类方块，且只对末日模式的僵尸生效；破门时间仍是原版 240 tick，
 * 不额外破坏相邻方块。其它模式与其它生物完全保持原版行为。
 */
@Mixin(BreakDoorGoal.class)
public abstract class BreakDoorGoalMixin {

    @ModifyExpressionValue(method = "canUse",
            at = @At(value = "INVOKE", remap = false,
                    target = "Lnet/neoforged/neoforge/common/CommonHooks;canEntityDestroy(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean difficultyOverhaul$forceDoomsdayDoorBreak(boolean original) {
        if (original || DifficultyOverhaulConfig.getMode() != DifficultyLevel.DOOMSDAY) {
            return original;
        }
        DoorInteractGoalAccessor accessor = (DoorInteractGoalAccessor) (Object) this;
        if (!(accessor.difficultyOverhaul$getMob() instanceof Zombie mob)) {
            return original;
        }
        return mob.level().getBlockState(accessor.difficultyOverhaul$getDoorPos()).getBlock() instanceof DoorBlock;
    }
}