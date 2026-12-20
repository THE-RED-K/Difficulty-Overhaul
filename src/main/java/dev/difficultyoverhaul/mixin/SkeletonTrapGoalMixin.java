package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.SkeletonHorse;
import net.minecraft.world.entity.animal.horse.SkeletonTrapGoal;
import net.minecraft.world.entity.monster.Skeleton;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 末日骷髅陷阱连发：总计最多 5 波，每波固定 50% 概率在 60 tick 后追加下一波。
 * <p>
 * 第 1 波完全沿用原版结构（陷阱马上的 1 只骷髅 + 3 匹新骷髅马上的 3 只骷髅）；
 * 后续每波追加 4 只新的骷髅骑士。每次续发前重新检查：陷阱马存活、区块已加载、
 * 32 格内仍有玩家；任一条件不满足即停止。其它模式不接管，保持原版单波。
 */
@Mixin(SkeletonTrapGoal.class)
public abstract class SkeletonTrapGoalMixin extends Goal {

    @Unique
    private static final int DIFFICULTY_OVERHAUL_MAX_TRAP_WAVES = 5;
    @Unique
    private static final int DIFFICULTY_OVERHAUL_TRAP_WAVE_INTERVAL = 60;
    @Unique
    private static final double DIFFICULTY_OVERHAUL_TRAP_PLAYER_RANGE = 32.0D;

    @Shadow
    @Final
    private SkeletonHorse horse;

    @Unique
    private boolean difficultyOverhaul$triggered;

    @Invoker("createHorse")
    protected abstract AbstractHorse difficultyOverhaul$createHorse(DifficultyInstance difficulty);

    @Invoker("createSkeleton")
    protected abstract Skeleton difficultyOverhaul$createSkeleton(DifficultyInstance difficulty, AbstractHorse mount);

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void difficultyOverhaul$tickDoomsdayTrap(CallbackInfo ci) {
        // 一旦本 Mixin 接管触发，即使随后切换模式也继续由本 Mixin 压制原版 tick，避免重复触发第一波。
        if (this.difficultyOverhaul$triggered) {
            ci.cancel();
            return;
        }
        if (DifficultyOverhaulConfig.getMode() != DifficultyLevel.DOOMSDAY) {
            return;
        }
        ci.cancel();
        this.difficultyOverhaul$triggered = true;

        ServerLevel level = (ServerLevel) this.horse.level();
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (!this.horse.isAlive()) {
                return;
            }
            this.difficultyOverhaul$spawnFirstWave(level);
            this.difficultyOverhaul$scheduleNextWave(level, 1);
        }));
    }

    @Unique
    private void difficultyOverhaul$spawnFirstWave(ServerLevel level) {
        DifficultyInstance difficulty = level.getCurrentDifficultyAt(this.horse.blockPosition());
        this.horse.setTrap(false);
        this.horse.setTamed(true);
        this.horse.setAge(0);

        LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning == null) {
            return;
        }
        lightning.moveTo(this.horse.getX(), this.horse.getY(), this.horse.getZ());
        lightning.setVisualOnly(true);
        level.addFreshEntity(lightning);

        Skeleton rider = this.difficultyOverhaul$createSkeleton(difficulty, this.horse);
        if (rider == null) {
            return;
        }
        rider.startRiding(this.horse);
        level.addFreshEntityWithPassengers(rider);

        for (int i = 0; i < 3; i++) {
            AbstractHorse extraHorse = this.difficultyOverhaul$createHorse(difficulty);
            if (extraHorse == null) {
                continue;
            }
            Skeleton extraRider = this.difficultyOverhaul$createSkeleton(difficulty, extraHorse);
            if (extraRider == null) {
                continue;
            }
            extraRider.startRiding(extraHorse);
            extraHorse.push(
                    this.horse.getRandom().triangle(0.0D, 1.1485D),
                    0.0D,
                    this.horse.getRandom().triangle(0.0D, 1.1485D));
            level.addFreshEntityWithPassengers(extraHorse);
        }
    }

    @Unique
    private void difficultyOverhaul$scheduleNextWave(ServerLevel level, int completedWave) {
        if (completedWave >= DIFFICULTY_OVERHAUL_MAX_TRAP_WAVES) {
            return;
        }
        // 每波固定 50% 概率续发，直到第 5 波结束。
        if (level.getRandom().nextFloat() >= 0.5F) {
            return;
        }
        MinecraftServer server = level.getServer();
        server.tell(new TickTask(server.getTickCount() + DIFFICULTY_OVERHAUL_TRAP_WAVE_INTERVAL, () -> {
            if (!this.horse.isAlive() || this.horse.isRemoved()) {
                return;
            }
            if (this.horse.level() != level || !level.hasChunkAt(this.horse.blockPosition())) {
                return;
            }
            if (!level.hasNearbyAlivePlayer(
                    this.horse.getX(), this.horse.getY(), this.horse.getZ(),
                    DIFFICULTY_OVERHAUL_TRAP_PLAYER_RANGE)) {
                return;
            }
            this.difficultyOverhaul$spawnAdditionalWave(level);
            this.difficultyOverhaul$scheduleNextWave(level, completedWave + 1);
        }));
    }

    @Unique
    private void difficultyOverhaul$spawnAdditionalWave(ServerLevel level) {
        DifficultyInstance difficulty = level.getCurrentDifficultyAt(this.horse.blockPosition());

        LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(level);
        if (lightning != null) {
            lightning.moveTo(this.horse.getX(), this.horse.getY(), this.horse.getZ());
            lightning.setVisualOnly(true);
            level.addFreshEntity(lightning);
        }

        for (int i = 0; i < 4; i++) {
            AbstractHorse extraHorse = this.difficultyOverhaul$createHorse(difficulty);
            if (extraHorse == null) {
                continue;
            }
            Skeleton rider = this.difficultyOverhaul$createSkeleton(difficulty, extraHorse);
            if (rider == null) {
                continue;
            }
            rider.startRiding(extraHorse);
            extraHorse.push(
                    this.horse.getRandom().triangle(0.0D, 1.1485D),
                    0.0D,
                    this.horse.getRandom().triangle(0.0D, 1.1485D));
            level.addFreshEntityWithPassengers(extraHorse);
        }
    }
}