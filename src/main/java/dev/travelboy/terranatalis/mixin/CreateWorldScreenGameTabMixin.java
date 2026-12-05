package dev.travelboy.terranatalis.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.travelboy.terranatalis.client.SpawnButton;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/**
 * Adds the Spawn button under "Allow Commands" on the Game tab. The tab builds its widgets in its constructor into a
 * local GridLayout.RowHelper. Forge 1.20.1 has no MixinExtras (the 1.21.1 branch uses @Local), so the first
 * createRowHelper call (the tab's main column) is redirected to remember that helper, and the button is added to it
 * at the constructor's end. The screen is read from Minecraft.screen (the tabs are built in the screen's init, after
 * setScreen), not from the synthetic outer-class field, whose name differs in an obfuscated 1.20.1 install.
 */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public abstract class CreateWorldScreenGameTabMixin {
    @Unique
    private GridLayout.RowHelper terranatalis$rows;

    @Redirect(method = "<init>", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/gui/layouts/GridLayout;createRowHelper(I)Lnet/minecraft/client/gui/layouts/GridLayout$RowHelper;"))
    private GridLayout.RowHelper terranatalis$captureRows(GridLayout layout, int columns) {
        GridLayout.RowHelper rows = layout.createRowHelper(columns);
        terranatalis$rows = rows;
        return rows;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void terranatalis$addSpawnButton(CallbackInfo ci) {
        if (terranatalis$rows != null && Minecraft.getInstance().screen instanceof CreateWorldScreen screen) {
            var button = SpawnButton.create(screen.getUiState());
            if (button != null) terranatalis$rows.addChild(button);
        }
        terranatalis$rows = null;
    }
}
