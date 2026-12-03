package org.agmas.legion.init;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import org.agmas.legion.Legion;
import org.agmas.noellesroles.content.effects.SimpleMobEffect;

/**
 * 军团自建效果
 *
 * 三个效果都只当「状态标记」用，不带任何原版行为，判定全在代码里读 hasEffect。
 * 之所以不另开 CCA 组件：状态只有一个布尔位且换局即清，效果是最省的载体。
 */
public class ModEffects {

    /** 创伤：首次受创时施加，永久。标记「已被创伤」同时承载体力上限与恢复的双降 */
    public static final Holder<MobEffect> TRAUMA = register("trauma",
            new SimpleMobEffect(MobEffectCategory.HARMFUL, 0x6B0F1A));

    /** 狂暴：技能开启期间挂着，用来给创伤施加做门禁，也用来点亮 HUD */
    public static final Holder<MobEffect> RAMPAGE = register("rampage",
            new SimpleMobEffect(MobEffectCategory.BENEFICIAL, 0x8B1A1A));

    /**
     * 创伤施加冷却：施加成功后给施暴者挂 1.5 秒，没有任何显示位。
     * 存在意义只有一个——客户端 HUD 读它显示「创伤 就绪 / 冷却中」，
     * 因为真正的冷却表在服务端内存里，客户端看不到。
     */
    public static final Holder<MobEffect> TRAUMA_COOLDOWN = register("trauma_cooldown",
            new SimpleMobEffect(MobEffectCategory.NEUTRAL, 0x422323));

    /**
     * 左键开火门禁：开火成功后挂 10 秒，无显示位。
     * 与真冷却条分开——左键只认这一枚，右键挥杖的 20 秒冷却不会挡到它。
     */
    public static final Holder<MobEffect> MANA_COOLDOWN = register("mana_cooldown",
            new SimpleMobEffect(MobEffectCategory.NEUTRAL, 0xE37CB4));

    /**
     * 军团专属完全黑暗：创伤施加时挂 1.5 秒，只作渲染记号。
     * 不能复用原版 DARKNESS——别的系统（如关灯）也挂那个，判它会把整屏涂黑。
     */
    public static final Holder<MobEffect> TOTAL_DARKNESS = register("total_darkness",
            new SimpleMobEffect(MobEffectCategory.NEUTRAL, 0x000000));

    /**
     * 倒地：被三连击打中时挂 3 秒，只作状态标记与 HUD 用。
     * 匍匐姿态、降速、禁道具禁技能都在 DowndedHandler 里按这个效果判定
     */
    public static final Holder<MobEffect> DOWNED = register("downed",
            new SimpleMobEffect(MobEffectCategory.HARMFUL, 0x5A1F1F));

    private static Holder<MobEffect> register(String id, MobEffect effect) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT, Legion.id(id), effect);
    }

    public static void init() {
    }
}
