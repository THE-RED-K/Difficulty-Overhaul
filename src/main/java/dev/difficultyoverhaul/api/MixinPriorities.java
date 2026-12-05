package dev.difficultyoverhaul.api;

/**
 * 本模组 Mixin 的优先级常量（单一事实来源）。
 *
 * <p><b>为什么"接管型"mixin 要用低优先级</b>：
 * <ol>
 *   <li>Mixin 按优先级<b>升序</b>应用 —— {@code MixinInfo#compareTo} 的字节码为
 *       {@code return this.priority - other.priority}（同级再按注册顺序 {@code order}），
 *       故优先级越低越早写入目标方法。</li>
 *   <li>一个方法被某个 mixin {@code @Overwrite} 之后，其它模组的注入
 *       （{@code @Inject} / {@code @ModifyVariable} / MixinExtras 的 {@code @WrapOperation} 等）
 *       能否落入该方法体，取决于 {@code InjectionPoint#checkPriority(mergedPriority, myPriority)}：
 *       其字节码等价于 {@code mergedPriority < myPriority} —— <b>注入方的优先级必须严格高于接管方</b>，
 *       否则在 PREINJECT 阶段抛出
 *       {@code InvalidInjectionException: ... cannot inject into ... merged by ... with priority ...}；
 *       由于 {@code injectors.defaultRequire = 1}，这会直接导致游戏启动崩溃。
 *       <p><b>实测教训</b>：Apotheosis 7.4.8 的 {@code ItemStackMixin} 声明
 *       {@code priority=500}，与 {@code TAKE_OVER}(500) <b>平级</b> ⇒ {@code 500 < 500} 不成立 ⇒
 *       注入失败、启动崩溃。因此接管型 mixin 的优先级必须**严格低于**可能在同一方法上注入的模组。</li>
 *   <li>反过来，{@code @Overwrite} 之间的冲突是"<b>先写入者胜出</b>"：后写入者被
 *       {@code Method overwrite conflict ... Skipping method} 跳过。因此低优先级同时保证
 *       本模组的接管不会被别的 {@code @Overwrite} 取代 —— 两头都稳。</li>
 * </ol>
 *
 * <p><b>使用范围</b>：本模组的接管型 mixin 全部使用 {@link #TAKE_OVER_FINAL}
 * （{@code -Integer.MAX_VALUE}），即"最先写入、不可被取代"：
 * <ul>
 *   <li>1.20.1：{@code DifficultyInstanceMixin}（{@code calculateDifficulty} 的
 *       {@code @Overwrite}，以及同类的 {@code getSpecialMultiplier} / {@code isHard} /
 *       {@code isHarderThan}）</li>
 *   <li>1.21.1：同上，另加 {@code MobSpawnEnchantLevelMixin#enchant}（生成附魔等级）</li>
 * </ul>
 *
 * <p>只做注入 / 重定向 / 常量替换的 mixin 一律保持默认优先级 1000。把它们也压低<b>不会</b>换来
 * "先替换、别人叠加"：{@code @ModifyConstant} 属于重定向族，同一常量上只有一个注入器能存活
 * （后写入且优先级更高者胜），压低只会让自己被别的模组覆盖；而且注入方优先级必须严格高于
 * 目标方法的接管方，压到最低会导致任何第三方 {@code @Overwrite} 同一方法时本模组启动崩溃。
 *
 * <p>Mixin 默认优先级是 1000，生态中绝大多数 mixin 配置都使用默认值（实测某大型整合包 793 个配置：
 * 792 个 1000、1 个 {@code Integer.MAX_VALUE}，无一低于 1000）。若某个整合包存在优先级 ≤ 本模组
 * 接管值的模组仍冲突，按 {@link #TAKE_OVER_OVER_OVER}、{@link #TAKE_OVER_OVER_OVER_OVER} …
 * 继续下调即可，下面的常量阶梯就是为此准备的。
 *
 * @author THEREDK
 */
@SuppressWarnings("unused")
public final class MixinPriorities {

    /**
     * 接管型（{@code @Overwrite}）mixin 的优先级：低于 Mixin 默认值 1000，
     * 确保其它模组的注入仍可落入本模组接管后的方法体，同时本模组的接管不被取代。
     */
    public static final int TAKE_OVER = 500;

    public static final int TAKE_OVER_OVER = 250;

    public static final int TAKE_OVER_OVER_OVER = 0;

    public static final int TAKE_OVER_OVER_OVER_OVER = -250;

    public static final int TAKE_OVER_OVER_OVER_OVER_OVER = -500;

    public static final int TAKE_OVER_OVER_OVER_OVER_OVER_OVER = -750;

    public static final int TAKE_OVER_OVER_OVER_OVER_OVER_OVER_OVER = -1000;

    /** 最低优先级：最先写入，任何模组都不能取代或早于它。 */
    public static final int TAKE_OVER_FINAL = -Integer.MAX_VALUE;

    public static final int WRAPPER = 750;

    /**
     * 最高优先级（最后应用）：供"必须最后定案"的守卫类使用。
     */
    public static final int FINAL = Integer.MAX_VALUE;

    private MixinPriorities() {
    }
}
