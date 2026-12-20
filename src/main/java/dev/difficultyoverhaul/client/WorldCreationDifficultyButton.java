package dev.difficultyoverhaul.client;

import dev.difficultyoverhaul.DifficultyLevel;
import dev.difficultyoverhaul.config.DifficultyOverhaulConfig;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

/**
 * 创建世界界面的十二档模式按钮。
 *
 * <p><b>极限模式的两条语义</b>：
 * <ol>
 *   <li>切换到极限时，若当前模式低于困难，立即变为困难；</li>
 *   <li>极限下只在“困难~末日”之间循环。</li>
 * </ol>
 *
 * <p><b>实现约束（踩过的两个坑，不要再犯）</b>：
 * <ul>
 *   <li><b>不在运行期替换控件</b>。{@code GridLayout} 的父级 {@code TabNavigationBar} 已经排布过，
 *       运行期插入的子项不会参与重新排布，且 {@code children} / {@code cellInhabitants} 下标
 *       一旦错位就删不掉旧控件——表现就是“候选列表换了，屏幕上还是旧值”。
 *       候选列表改用 {@link CycleButton.Builder#withValues(java.util.function.BooleanSupplier, List, List)}
 *       的“默认列表 / 另选列表”机制，由 {@code uiState::isHardcore} 在每次按键时实时选择。</li>
 *   <li><b>监听器里绝不调用 {@code state.setDifficulty(...)}</b>。该方法会同步再触发一次
 *       {@code onChanged()} 回调，若此时控件值尚未更新，监听器会读到旧值并再次写入，
 *       形成无限递归（StackOverflowError，界面直接失效）。极限下
 *       {@code WorldCreationUiState#getDifficulty()} 本就返回 {@code HARD}，无需写字段。</li>
 * </ul>
 *
 * <p>注意 {@link CycleButton#setValue} 只更新值与索引、不会触发按键回调，因此是安全的状态回写方式。
 *
 * @author THEREDK
 */
public final class WorldCreationDifficultyButton {

    private static final Logger LOGGER = LoggerFactory.getLogger("difficulty_overhaul");

    /** 普通（非极限）候选：全部十档，保持与原版按钮一致的循环顺序。 */
    private static final List<DifficultyLevel> ALL_LEVELS = List.of(DifficultyLevel.buttonOrder());

    /** 极限候选：困难~末日（仍按原有循环顺序）。 */
    private static final List<DifficultyLevel> HARD_AND_ABOVE = Arrays.stream(DifficultyLevel.buttonOrder())
            .filter(level -> level.ordinal() >= DifficultyLevel.HARD.ordinal())
            .toList();

    /** 当前界面上的按钮；界面重建（{@code init()} 再次执行）时指向新实例。 */
    private static CycleButton<DifficultyLevel> current;

    /** 已挂过监听器的 UiState：同一界面实例只挂一次，避免监听器堆积。 */
    private static WorldCreationUiState listenedState;

    /** 上一次观察到的极限状态，用于只在状态翻转时同步按钮。 */
    private static boolean lastHardcore;

    private WorldCreationDifficultyButton() {
    }

    /**
     * 由 {@code GameTab} 构造时调用：在原版难度按钮的位置创建十档按钮。
     *
     * @param uiState 当前创建界面的 UI 状态（同一界面多次 {@code init()} 时是同一实例）
     */
    public static void install(WorldCreationUiState uiState, GridLayout layout, int row, int column) {
        DifficultyLevel initial = clampMode(uiState, DifficultyOverhaulConfig.getClientMode());

        CycleButton<DifficultyLevel> button = CycleButton.builder(DifficultyLevel::getDisplayName)
                // 候选列表在按键时按极限状态实时切换，不需要重建控件
                .withValues(uiState::isHardcore, ALL_LEVELS, HARD_AND_ABOVE)
                .withInitialValue(initial)
                .create(0, 0, 210, 20, Component.translatable("options.difficulty"),
                        (clicked, mode) -> onPressed(uiState, clicked, mode));
        // withInitialValue 的 initialIndex 按“默认列表”计算，这里按当前候选列表重定位，
        // 保证界面以极限状态打开时第一次按键的循环起点正确。
        button.setValue(initial);
        button.setTooltip(Tooltip.create(initial.getInfo()));

        layout.addChild(button, row, column);

        current = button;
        lastHardcore = uiState.isHardcore();
        if (listenedState != uiState) {
            listenedState = uiState;
            uiState.addListener(WorldCreationDifficultyButton::onUiStateChanged);
        }
    }

    /** 按钮被按下：记忆客户端选择，并把世界难度对齐到“非和平=困难”。 */
    private static void onPressed(WorldCreationUiState uiState, CycleButton<DifficultyLevel> button,
                                  DifficultyLevel mode) {
        // 候选列表已在极限下过滤，这里只是兜底（例如其它模组替换了列表）
        DifficultyLevel value = clampMode(uiState, mode);
        if (value != mode) {
            button.setValue(value);
        }
        button.setTooltip(Tooltip.create(value.getInfo()));
        DifficultyOverhaulConfig.setClientMode(value);
        uiState.setDifficulty(value == DifficultyLevel.PEACEFUL ? Difficulty.PEACEFUL : Difficulty.HARD);
    }

    /**
     * UI 状态变化时同步按钮（仅在极限状态翻转时动作）。
     * <p>
     * 这里<b>不写</b> {@code state.setDifficulty}：极限模式下 {@code getDifficulty()} 已返回
     * {@code HARD}，写字段只会触发一次嵌套的 {@code onChanged()}，是递归的唯一来源。
     */
    private static void onUiStateChanged(WorldCreationUiState state) {
        CycleButton<DifficultyLevel> button = current;
        if (button == null) {
            return;
        }
        boolean hardcore = state.isHardcore();
        if (hardcore == lastHardcore) {
            return;
        }
        lastHardcore = hardcore;

        DifficultyLevel value = button.getValue();
        if (hardcore && value.ordinal() < DifficultyLevel.HARD.ordinal()) {
            value = DifficultyLevel.HARD;
            DifficultyOverhaulConfig.setClientMode(value);
            LOGGER.info("Hardcore world creation: difficulty mode clamped to 'hard' (was lower)");
        }
        // 极限↔普通切换后重新定位索引，使下一次按键的循环起点与当前候选列表一致
        button.setValue(value);
        button.setTooltip(Tooltip.create(value.getInfo()));
    }

    /** 极限模式只允许困难及以上：低于困难的候选一律抬到困难。 */
    private static DifficultyLevel clampMode(WorldCreationUiState uiState, DifficultyLevel mode) {
        if (uiState.isHardcore() && mode.ordinal() < DifficultyLevel.HARD.ordinal()) {
            DifficultyOverhaulConfig.setClientMode(DifficultyLevel.HARD);
            return DifficultyLevel.HARD;
        }
        return mode;
    }
}
