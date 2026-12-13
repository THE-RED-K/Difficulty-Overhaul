package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.world.entity.monster.Spider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 蜘蛛带随机效果（蜘蛛骑士前置）的概率系数：原版 {@code 0.1 × CRD}，
 * 改为配置值（内部按 f=CRD/2 换算）。
 *
 * <p><b>为什么用 {@code @ModifyExpressionValue} 而不是 {@code @ModifyConstant}</b>：
 * 原版 Mixin 对同一个常量<b>只允许一个 modifier 存活</b>，社区里已有模组
 * （如 {@code mob_ai_tweaks} 的 {@code SpiderEntityMixin#modifyEffectSpawnChance}）
 * 也 {@code @ModifyConstant} 了这里的 {@code 0.1F}，后应用者必然失败并可能直接崩启动：
 * <pre>
 * InjectionError: Critical injection failure: Constant modifier method modifyEffectSpawnChance(F)F
 *     failed injection check, (0/1) succeeded. Scanned 1 target(s).
 * </pre>
 *
 * <p>{@link ModifyExpressionValue} 是 MixinExtras 的<b>包裹式</b>注入器：它包裹的是
 * 「最终落地的表达式值」（包括对方 {@code @ModifyConstant} 的结果），因此<b>可以共存</b>。
 * 语义上本模组仍然决定最终概率（配置值），符合"难度总控"的定位。
 *
 * <p>运行时 MixinExtras 由本模组自己的 <b>JarJar</b> 内置
 * （{@code build.gradle} 里的 {@code jarJar('io.github.llamalad7:mixinextras-neoforge:0.5.5')}）。
 */
@Mixin(Spider.class)
public abstract class SpiderJockeyMixin {

    @ModifyExpressionValue(method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "floatValue=0.1F"))
    private float difficultyOverhaul$jockeyChance(float original) {
        return DifficultyOverhaulConfig.rdSpiderJockeyChance();
    }
}
