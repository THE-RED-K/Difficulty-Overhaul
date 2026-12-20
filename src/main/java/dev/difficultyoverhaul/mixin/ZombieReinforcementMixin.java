package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.difficultyoverhaul.ZombieAidHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 僵尸增援（1.21.1 NeoForge）。
 * <ul>
 *   <li>所有难度：每只僵尸剩余召唤次数为 0 时，把概率掷骰结果改为 1.0F（nextFloat 永远小于 1），
 *       使原版增援条件必然不成立；成功生成后登记父代次数与子代世代；</li>
 *   <li>末日：跳过 caller 充能的 remove/add 与 callee 充能的 add，取消两种 -0.05 衰减。</li>
 * </ul>
 */
@Mixin(Zombie.class)
public abstract class ZombieReinforcementMixin {

    @ModifyExpressionValue(method = "hurt",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float difficultyOverhaul$blockAidAtCap(float original) {
        if (!ZombieAidHelper.canSummon((Zombie) (Object) this)) {
            return 1.0F;
        }
        return original;
    }

    @WrapOperation(method = "hurt",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean difficultyOverhaul$skipCallerChargeRemoval(AttributeInstance instance, ResourceLocation id,
                                                               Operation<Boolean> original) {
        if (ZombieAidHelper.shouldSuppressVanillaCharges()) {
            return false;
        }
        return original.call(instance, id);
    }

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