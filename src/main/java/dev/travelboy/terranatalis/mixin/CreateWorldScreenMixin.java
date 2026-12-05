package dev.travelboy.terranatalis.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.travelboy.terranatalis.client.SpawnButton;
import dev.travelboy.terranatalis.spawn.PendingChoice;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/**
 * Hands the chosen spawn option to the integrated server that is about to create the world. onCreate runs when the
 * player clicks Create World, before the server starts, so the choice is waiting when the spawn is placed.
 */
@Mixin(CreateWorldScreen.class)
public abstract class CreateWorldScreenMixin {
    @Inject(method = "onCreate", at = @At("HEAD"))
    private void terranatalis$rememberChoice(CallbackInfo ci) {
        PendingChoice.set(SpawnButton.selected());
    }
}
