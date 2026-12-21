package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import org.polyfrost.evergreenhud.client.utils.UkuMendBottles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Stores the XP Bottles to Mend switch in Uku's Armor HUD's config, which saves, loads and resets every field it has. */
@Pseudo
@Mixin(targets = "ru.berdinskiybear.armorhud.config.ArmorHudConfig", remap = false)
public class Mixin_ArmorHudConfig_MendBottles implements UkuMendBottles {
    // also the key in that mod's config file. OneConfig's HUD editor takes the label from armorhud.option.<name> in en_us.json
    @Unique
    private boolean xpBottlesToMend;

    @Override
    public boolean getXpBottlesToMend() {
        return xpBottlesToMend;
    }

    @Override
    public void setXpBottlesToMend(boolean value) {
        xpBottlesToMend = value;
    }
}
//?} else {
/*import net.minecraft.SharedConstants;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SharedConstants.class)
public class Mixin_ArmorHudConfig_MendBottles {}
*///?}
