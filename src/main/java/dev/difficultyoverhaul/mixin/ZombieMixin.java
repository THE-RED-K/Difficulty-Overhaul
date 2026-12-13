package dev.difficultyoverhaul.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 僵尸生成的两个概率配置化（与 1.21.1 分支语义一致）。
 *
 * <p><b>小僵尸概率</b>：接管 {@link Zombie#getSpawnAsBabyOdds(RandomSource)}（HEAD 处替换返回值），
 * 改读本模组的 {@code baby_zombie_chance}（默认 0.05，与原版一致；键路径与 1.21.1 一致）。
 * <p>
 * 为什么不用 Forge 的 {@code zombieBabyChance}：它属于 {@code ForgeConfig.SERVER}，
 * 只有在 {@code config/forge-server.toml} 存在时才生效——整合包首次启动前该文件尚未生成，
 * 缺失时回落默认 0.05（等于没改）；纯客户端连远程服务器时更是完全拿不到该配置。
 * 放在本模组自己的 COMMON 配置里就与其它选项同源，整合包可直接预置。
 * <p>
 * 为什么用 HEAD + {@code setReturnValue} 而不是改常量：该写法不与任何注入器互斥
 * （其它模组改 {@code 0.05F} 也不会冲突），且仍消费一次随机掷骰，副作用与原版一致；
 * 原方法体（含 Forge 对服务端配置的读取）被整体短路，结果只由本配置决定。
 *
 * <p><b>鸡骑士概率</b>：原版 {@code Zombie#finalizeSpawn} 中"骑乘附近已有鸡"与"生成新鸡"
 * 两处各自独立掷骰 {@code nextFloat() < 0.05D}（实证反编译），这里用
 * {@code @ModifyExpressionValue} 包裹该常量（而非 {@code @ModifyConstant}，避免与
 * 其它模组在同一常量上互斥），统一替换为 {@code zombie.chicken_jockey_chance}。
 * 鸡骑士的前置是小僵尸，因此 {@code baby_zombie_chance = 0.0} 时该值自然无效。
 */
@Mixin(Zombie.class)
public abstract class ZombieMixin {

    @Inject(method = "getSpawnAsBabyOdds", at = @At("HEAD"), cancellable = true)
    private static void difficultyOverhaul$applyBabySpawnChance(
            RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(random.nextFloat() < (float) DifficultyOverhaulConfig.babyZombieChance());
    }

    @ModifyExpressionValue(method = "finalizeSpawn",
            at = @At(value = "CONSTANT", args = "doubleValue=0.05D"))
    private double difficultyOverhaul$applyChickenJockeyChance(double original) {
        return DifficultyOverhaulConfig.zombieChickenJockeyChance();
    }
}
