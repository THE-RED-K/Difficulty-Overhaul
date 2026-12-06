package dev.difficultyoverhaul.mixin;

import dev.difficultyoverhaul.client.WorldCreationDifficultyButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.world.Difficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 创建世界界面（“游戏”标签页）难度按钮替换：
 * 原版难度按钮只有 4 档，这里在原位置替换为覆盖全部模式的循环按钮。
 * <p>
 * 极限模式的候选列表切换与取值同步全部由 {@link WorldCreationDifficultyButton} 负责：
 * 走 {@code CycleButton} 的“默认列表 / 另选列表”机制 + {@code uiState} 监听器，
 * <b>不在运行期增删控件</b>（那样不会参与外层 {@code TabNavigationBar} 的重新排布，
 * 会出现“列表已过滤但显示仍是旧值”的问题）。
 */
// GameTab 是包私有内部类，只能用字符串 targets
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public abstract class CreateWorldScreenGameTabMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void difficultyOverhaul$replaceDifficultyButton(CallbackInfo ci) {
        Screen screen = Minecraft.getInstance().screen;
        if (!(screen instanceof CreateWorldScreen createWorldScreen)) {
            return;
        }
        WorldCreationUiState uiState = createWorldScreen.getUiState();
        GridLayout layout = ((GridLayoutTabAccessor) (Object) this).getLayout();

        // 找到原版难度按钮（值类型为 Difficulty 的 CycleButton）
        CycleButton<?> difficultyButton = null;
        for (LayoutElement element : ((GridLayoutAccessor) (Object) layout).getChildren()) {
            if (element instanceof CycleButton<?> cycleButton && cycleButton.getValue() instanceof Difficulty) {
                difficultyButton = cycleButton;
                break;
            }
        }
        if (difficultyButton == null) {
            return;
        }

        // 记录原按钮所在网格位置，随后从布局中彻底移除
        List<LayoutElement> children = ((GridLayoutAccessor) (Object) layout).getChildren();
        List<?> cellInhabitants = ((GridLayoutAccessor) (Object) layout).getCellInhabitants();
        int index = children.indexOf(difficultyButton);
        if (index < 0 || index >= cellInhabitants.size()) {
            return;
        }
        GridLayoutCellInhabitantAccessor inhabitant = (GridLayoutCellInhabitantAccessor) (Object) cellInhabitants.get(index);
        int row = inhabitant.getRow();
        int column = inhabitant.getColumn();
        cellInhabitants.remove(index);
        children.remove(index);

        WorldCreationDifficultyButton.install(uiState, layout, row, column);
    }
}
