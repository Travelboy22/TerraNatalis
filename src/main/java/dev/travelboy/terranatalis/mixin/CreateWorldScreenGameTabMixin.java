package dev.travelboy.terranatalis.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.sugar.Local;

import dev.travelboy.terranatalis.client.SpawnButton;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/** Adds the Spawn button under "Allow Commands" on the Game tab. */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public abstract class CreateWorldScreenGameTabMixin {
    @Shadow
    @Final
    CreateWorldScreen this$0;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void terranatalis$addSpawnButton(CallbackInfo ci, @Local GridLayout.RowHelper rowHelper) {
        rowHelper.addChild(SpawnButton.create(this$0.getUiState()));
    }
}
