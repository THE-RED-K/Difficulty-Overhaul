package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.difficultyoverhaul.SensesHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 天启/末日的穿墙索敌：索敌条件中的视线检查对敌对怪物恒通过。
 * <p>
 * 这里只把具体的 {@code hasLineOfSight} 结果在 {@link SensesHelper} 判定为生效时改为 true，
 * 不修改 {@code checkLineOfSight} 字段，因此不会影响玩家的其它 TargetingConditions 调用，
 * 并且游戏中途切换模式时对已生成怪物立即生效。
 */
@Mixin(TargetingConditions.class)
public abstract class TargetingConditionsMixin {

    @ModifyExpressionValue(method = "test",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/sensing/Sensing;hasLineOfSight(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean difficultyOverhaul$pierceLineOfSight(boolean original, @Local Mob mob) {
        return original || SensesHelper.ignoresLineOfSight(mob);
    }
}