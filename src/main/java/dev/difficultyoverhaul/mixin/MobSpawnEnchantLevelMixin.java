package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.api.MixinPriorities;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.providers.EnchantmentsByCostWithDifficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * 1.21 的生成附魔等级由 {@code EnchantmentsByCostWithDifficulty} 计算（{@code MOB_SPAWN_EQUIPMENT}
 * 是原版唯一实例）。原式：
 * <pre>
 * int i = Mth.randomBetweenInclusive(random, minCost, minCost + (int)(f * maxCostSpan));
 * </pre>
 * 即 {@code 5 .. 5 + ⌊f × 17⌋}（f=1 时 5–22）。本模组把**原版默认实例**（minCost=5、maxCostSpan=17）
 * 改为与 1.20.1 分支一致的绝对公式：
 * <pre>
 * int level = (int)(f * random.nextInt(N));   // N = enchant_level_roll，默认 51，最大 50
 * </pre>
 * 去掉了固定 +5 底数并把上限提高到配置值。
 *
 * <p>数据包或其它模组若注册了**不同参数**的同类 provider，则保留它们自己的
 * {@code minCost} / {@code maxCostSpan}，仍走原版公式——避免把第三方配置静默吞掉。
 *
 * <p>优先级取 {@link MixinPriorities#TAKE_OVER_FINAL}：接管型必须最先写入，
 * 保证公式不被其它 {@code @Overwrite} 取代，同时第三方注入仍可叠加（只需优先级更高）。
 *
 * @author THEREDK
 * @reason 1.21 把生成附魔改为数据驱动 provider，没有可修改的常量，只能接管这一处计算
 */
@Mixin(value = EnchantmentsByCostWithDifficulty.class, priority = MixinPriorities.TAKE_OVER_FINAL)
public abstract class MobSpawnEnchantLevelMixin {

    /** 原版 MOB_SPAWN_EQUIPMENT 的参数；只有这组参数才使用本模组的绝对公式。 */
    private static final int VANILLA_MIN_COST = 5;
    private static final int VANILLA_MAX_COST_SPAN = 17;

    @Overwrite
    public void enchant(ItemStack stack, ItemEnchantments.Mutable enchantments,
                        RandomSource random, DifficultyInstance difficulty) {
        float multiplier = difficulty.getSpecialMultiplier();
        EnchantmentsByCostWithDifficulty provider = (EnchantmentsByCostWithDifficulty) (Object) this;
        int level;
        if (provider.minCost() == VANILLA_MIN_COST && provider.maxCostSpan() == VANILLA_MAX_COST_SPAN) {
            level = (int) (multiplier * (float) random.nextInt(DifficultyOverhaulConfig.rdEnchantLevelRoll()));
        } else {
            // 自定义 provider：完整保留其参数与原版公式
            level = Mth.randomBetweenInclusive(random, provider.minCost(),
                    provider.minCost() + (int) (multiplier * (float) provider.maxCostSpan()));
        }
        for (EnchantmentInstance instance
                : EnchantmentHelper.selectEnchantment(random, stack, level, provider.enchantments().stream())) {
            enchantments.upgrade(instance.enchantment, instance.level);
        }
    }
}
