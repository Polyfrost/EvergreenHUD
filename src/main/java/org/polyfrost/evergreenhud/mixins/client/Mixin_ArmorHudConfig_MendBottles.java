package org.polyfrost.evergreenhud.mixins.client;

//? if > 1.8.9 {
import org.polyfrost.evergreenhud.client.utils.UkuMendBottles;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

/** Stores the XP Bottles to Mend switch in Uku's Armor HUD's config, which saves, loads and resets every field it has. */
@Pseudo
@Mixin(targets = "ru.berdinskiybear.armorhud.config.ArmorHudConfig", remap = false)
public class Mixin_ArmorHudConfig_MendBottles implements UkuMendBottles {
    // also the key in that mod's config file. OneConfig's HUD editor takes the label from armorhud.option.<name> in en_us.json
    @AllowInjector.MixinMemberPrefix(reason = "Uku's config saves fields by name, so this name is the key in its config file")
    @Unique
    private boolean xpBottlesToMend;

    @Override
    public boolean evergreenhud$getXpBottlesToMend() {
        return xpBottlesToMend;
    }

    @Override
    public void evergreenhud$setXpBottlesToMend(boolean value) {
        xpBottlesToMend = value;
    }
}
//?}
