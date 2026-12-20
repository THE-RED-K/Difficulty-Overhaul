package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.difficultyoverhaul.ZombieAidHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 僵尸增援（1.20.1 Forge）。
 * <ul>
 *   <li>末日：跳过原版 caller / callee 两个 -0.05 属性修饰符，增援概率不再逐次、逐代衰减；</li>
 *   <li>所有难度：真实生成增援后登记父代成功次数与子代世代（上限逻辑由
 *       {@code ZombieAidEvents} 在进入生成循环前以 DENY 强制拦截）。</li>
 * </ul>
 */
@Mixin(Zombie.class)
public abstract class ZombieReinforcementMixin {

    @WrapOperation(method = "hurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V",
                    ordinal = 0))
    private void difficultyOverhaul$skipCallerCharge(AttributeInstance instance, AttributeModifier modifier,
                                                     Operation<Void> original) {
        if (!ZombieAidHelper.shouldSuppressVanillaCharges()) {
            original.call(instance, modifier);
        }
    }

    @WrapOperation(method = "hurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addPermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V",
                    ordinal = 1))
    private void difficultyOverhaul$skipCalleeCharge(AttributeInstance instance, AttributeModifier modifier,
                                                     Operation<Void> original) {
        if (!ZombieAidHelper.shouldSuppressVanillaCharges()) {
            original.call(instance, modifier);
        }
    }

    @WrapOperation(method = "hurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private void difficultyOverhaul$recordAidSpawn(ServerLevel level, Entity entity, Operation<Void> original) {
        if (entity instanceof Zombie child) {
            ZombieAidHelper.onAidSpawned((Zombie) (Object) this, child);
        }
        original.call(level, entity);
    }
}