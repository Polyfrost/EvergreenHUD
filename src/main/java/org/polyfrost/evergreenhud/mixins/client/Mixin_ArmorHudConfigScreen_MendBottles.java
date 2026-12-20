package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.uku3lig.ukulib.config.option.CyclingOption;
import net.uku3lig.ukulib.config.option.WidgetCreator;
import org.polyfrost.evergreenhud.client.utils.UkuMendBottles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import ru.berdinskiybear.armorhud.config.ArmorHudConfig;

import java.util.Arrays;

/**
 * Adds the XP Bottles to Mend switch to the end of Uku's Armor HUD's own config screen. That screen has tabs from 26.3,
 * which don't scroll, and Warning is the only one with room for another option at small GUI sizes.
 */
@Pseudo
//~ if < 26.3 'ArmorHudConfigScreen$WarningTab' -> 'ArmorHudConfigScreen'
@Mixin(targets = "ru.berdinskiybear.armorhud.config.ArmorHudConfigScreen$WarningTab", remap = false)
public class Mixin_ArmorHudConfigScreen_MendBottles {
    @ModifyReturnValue(
        method = "getWidgets(Lru/berdinskiybear/armorhud/config/ArmorHudConfig;)[Lnet/uku3lig/ukulib/config/option/WidgetCreator;",
        at = @At("RETURN")
    )
    private WidgetCreator[] evergreenhud$addMendBottles(WidgetCreator[] original, ArmorHudConfig config) {
        UkuMendBottles option = (UkuMendBottles) config;
        WidgetCreator[] widgets = Arrays.copyOf(original, original.length + 1);
        // the first argument is a translation key, and a key with no translation shows as is
        widgets[original.length] = CyclingOption.ofBoolean(
            "XP Bottles to Mend",
            option.getXpBottlesToMend(),
            option::setXpBottlesToMend,
            value -> Tooltip.create(Component.literal(
                "Show a number on each damaged Mending armor piece: how many of your XP bottles to use on it, "
                    + "so all pieces end up at about the same durability. "
                    + "To mend a piece, wear only that one, hold no other damaged Mending items, and throw that many bottles. "
                    + "Added by EvergreenHUD."
            ))
        );
        return widgets;
    }
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public class Mixin_ArmorHudConfigScreen_MendBottles {}
*///?}
