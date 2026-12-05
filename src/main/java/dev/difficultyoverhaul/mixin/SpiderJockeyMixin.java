package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * 蜘蛛带随机效果（蜘蛛骑士前置）的概率系数：原版 {@code 0.1 × CRD}，
 * 改为配置值（内部按 f=CRD/2 换算）。
 */
@Mixin(Spider.class)
public abstract class SpiderJockeyMixin {

    @ModifyConstant(method = "finalizeSpawn", constant = @Constant(floatValue = 0.1F))
    private float difficultyOverhaul$jockeyChance(float original) {
        return DifficultyOverhaulConfig.rdSpiderJockeyChance();
    }
}
