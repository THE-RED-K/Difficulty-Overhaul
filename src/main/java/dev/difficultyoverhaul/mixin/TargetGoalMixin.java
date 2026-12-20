package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.SensesHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 天启/末日的穿墙索敌：目标保持阶段的 mustSee 视线检查对敌对怪物恒通过，
 * 否则怪物隔墙锁定后会因连续看不到目标而在 unseenMemoryTicks 后丢失目标。
 */
@Mixin(TargetGoal.class)
public abstract class TargetGoalMixin {

    @Shadow
    @Final
    protected Mob mob;

    @ModifyExpressionValue(method = "canContinueToUse",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/sensing/Sensing;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean difficultyOverhaul$keepPiercedTarget(boolean original) {
        return original || SensesHelper.ignoresLineOfSight(this.mob);
    }
}