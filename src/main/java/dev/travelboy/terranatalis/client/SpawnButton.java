package dev.travelboy.terranatalis.client;

import java.util.List;

import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** The "Spawn" cycle button on the Create World screen's Game tab. */
public final class SpawnButton {
    /** The option shown on the button of the open Create World screen; handed to the server on Create. */
    private static String selected;

    private SpawnButton() {}

    public static String selected() {
        return selected;
    }

    public static CycleButton<SpawnOption> create(WorldCreationUiState uiState) {
        NatalisConfig config = NatalisConfig.load();
        List<SpawnOption> options = config.options();
        SpawnOption initial = config.defaultSpawnOption();
        selected = initial.id();
        CycleButton<SpawnOption> button = CycleButton.<SpawnOption>builder(SpawnButton::valueText)
            .withValues(options)
            .withInitialValue(initial)
            .withTooltip(SpawnButton::tooltip)
            .create(0, 0, 210, 20, Component.translatable("terranatalis.gui.spawn"), (b, value) -> selected = value.id());
        uiState.addListener(state -> {
            boolean tfc = state.getSettings().selectedDimensions().overworld() instanceof ChunkGeneratorExtension;
            button.active = tfc && !state.isDebug();
        });
        return button;
    }

    static Component valueText(SpawnOption o) {
        return o.fullName();
    }

    static Tooltip tooltip(SpawnOption o) {
        MutableComponent t = Component.empty();
        MutableComponent desc = o.descriptionText();
        if (!desc.getString().isEmpty()) t.append(desc).append("\n\n");
        t.append(Component.translatable("terranatalis.gui.difficulty", o.difficultyName()));
        if (o.usesClimate()) {
            t.append("\n").append(Component.translatable("terranatalis.gui.temperature", num(o.minTemp()), num(o.maxTemp()))
                .withStyle(ChatFormatting.GRAY));
            t.append("\n").append(Component.translatable("terranatalis.gui.rainfall", num(o.minRain()), num(o.maxRain()))
                .withStyle(ChatFormatting.GRAY));
        }
        return Tooltip.create(t);
    }

    private static String num(float f) {
        return f == Math.rint(f) ? String.valueOf((int) f) : String.valueOf(f);
    }

}
