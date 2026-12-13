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
 * <p><b>为什么用 {@code @ModifyExpressionValue} 而不是 {@code @ModifyConstant}（2026-12-13 实证）</b>：
 * {@code mob_ai_tweaks}（社区模组）的 {@code SpiderEntityMixin#modifyEffectSpawnChance}
 * 也 {@code @ModifyConstant} 了 {@code Spider#finalizeSpawn} 里的同一个 {@code 0.1F}。
 * Mixin 的规则是「一个常量只能被一个 modifier 改」⇒ 后应用者必然失败：
 * <pre>
 * InjectionError: Critical injection failure: Constant modifier method modifyEffectSpawnChance(F)F
 *     in mob-ai-tweaks.mixins.json:SpiderEntityMixin from mod mob_ai_tweaks
 *     failed injection check, (0/1) succeeded. Scanned 1 target(s).
 * </pre>
 * 而它那边 {@code defaultRequire: 1} ⇒ 直接崩启动 ✗。
 *
 * <p>{@code @ModifyExpressionValue} 是 MixinExtras 的<b>包裹式</b>注入器：它包裹的是
 * 「最终落地的表达式值」（包括对方 {@code @ModifyConstant} 的结果），因此<b>可以共存</b> ✓。
 * 语义上本模组仍然<b>决定最终概率</b>（配置值），符合"难度总控"的定位 ✓ ——
 * 对方的功能不再抛异常，只是最终数值由本模组统一裁决。
 *
 * <p>运行时 MixinExtras 由本模组自己的 <b>JarJar</b> 内置（{@code build.gradle} 里的
 * {@code jarJar('io.github.llamalad7:mixinextras-forge:[0.5.5,)')}），不依赖整合包里
 * 其它模组是否恰好带了它；编译期注解来自 {@code mixinextras-common}。
 */
@Mixin(Spider.class)
public abstract class SpiderJockeyMixin {

    /**
     * 把 {@code finalizeSpawn} 里的 {@code 0.1F}（蜘蛛骑士概率系数）换成配置值。
     *
     * <p>用 {@code CONSTANT} 型 {@code @At} 匹配原始常量，再整体替换其求值结果。
     */
    @ModifyExpressionValue(
            method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "floatValue=0.1F"))
    private float difficultyOverhaul$jockeyChance(float original) {
        return DifficultyOverhaulConfig.rdSpiderJockeyChance();
    }
}
