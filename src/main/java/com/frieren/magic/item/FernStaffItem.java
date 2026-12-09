package com.frieren.magic.item;

import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Fern's Staff: Crafted from wood, a mana crystal, and a cloth ribbon.
 * Features reduced charge time (2.0x casting speed + minimum quick-draw floor)
 * and +50% projectile velocity, fitting Fern's rapid Zoltraak style.
 */
public class FernStaffItem extends StaffItem {
    private static final int MIN_RAPID_CHARGE_TICKS = 10;

    public FernStaffItem(Properties properties) {
        super(properties, 2.0f, 0.80f, 1.50f);
    }

    @Override
    protected int computeEffectiveChargeTicks(int duration) {
        // Quick-tap casts still reach rapid-fire threshold immediately, while sustained holds charge twice as fast
        return Math.max(MIN_RAPID_CHARGE_TICKS, super.computeEffectiveChargeTicks(duration));
    }

    @Override
    protected void appendStaffDescription(List<Component> tooltipComponents) {
        tooltipComponents.add(Component.translatable("tooltip.frieren_magic.fern_staff.desc"));
    }
}
