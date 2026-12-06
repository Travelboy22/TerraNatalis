package dev.travelboy.terranatalis.spawn;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * /terranatalis info | climate | options | find &lt;option&gt; (operators only). For checking a world and tuning the config:
 * "find" runs the same climate search as world creation, without generating any chunk.
 */
public final class NatalisCommands {
    private NatalisCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("terranatalis")
            .requires(s -> s.hasPermission(2))
            .then(Commands.literal("info").executes(NatalisCommands::info))
            .then(Commands.literal("climate").executes(NatalisCommands::climate))
            .then(Commands.literal("options").executes(NatalisCommands::options))
            .then(Commands.literal("find")
                .then(Commands.argument("option", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(NatalisConfig.load().options().stream().map(SpawnOption::id), b))
                    .executes(NatalisCommands::find))));
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        ServerLevel overworld = ctx.getSource().getServer().overworld();
        NatalisSpawnData d = NatalisSpawnData.get(overworld);
        if (d.optionId.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("terranatalis.command.info.none"), false);
            return 0;
        }
        SpawnOption option = NatalisConfig.load().find(d.optionId).orElse(null);
        Component name = option != null ? option.displayName() : Component.literal(d.optionId);
        ctx.getSource().sendSuccess(() -> Component.translatable("terranatalis.command.info.option", name,
            Component.translatable("terranatalis.command.outcome." + d.outcome)), false);
        if (d.pos != null) {
            BlockPos p = d.pos;
            ctx.getSource().sendSuccess(() -> Component.translatable("terranatalis.command.info.spawn",
                coords(p.getX(), p.getY(), p.getZ()), fmt(d.averageTemp), fmt0(d.rainfall)), false);
            sendLandform(ctx.getSource(), overworld, p);
        }
        return 1;
    }

    private static int climate(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        BlockPos pos = BlockPos.containing(src.getPosition());
        // TFC 3.x's own yearly average is the sea level value; the current temperature is lowered with height.
        // Show the average at this height, as the spawn search uses it (TFC's value where the generator is not TFC's).
        float avgAtHeight = dev.travelboy.terranatalis.api.TerraNatalisAPI.getAverageTemperature(level, pos.getX(), pos.getY(), pos.getZ());
        float avg = Float.isNaN(avgAtHeight) ? Climate.getAverageTemperature(level, pos) : avgAtHeight;
        float now = Climate.getTemperature(level, pos);
        float rain = Climate.getRainfall(level, pos);
        src.sendSuccess(() -> Component.translatable("terranatalis.command.climate",
            coords(pos.getX(), pos.getY(), pos.getZ()), fmt(avg), fmt(now), fmt0(rain)), false);
        sendLandform(src, level, pos);
        return 1;
    }

    /** "Landform: tfc:plains (preferred), river nearby, coast nearby", for TFC worlds. */
    private static void sendLandform(CommandSourceStack src, ServerLevel level, BlockPos pos) {
        SpawnSearch search = SpawnSearch.of(level).orElse(null);
        if (search == null) return;
        NatalisConfig config = NatalisConfig.load();
        var landform = search.landformAt(pos.getX(), pos.getZ());
        String id = landform.unwrapKey().map(k -> k.location().toString()).orElse("?");
        int score = search.score(pos.getX(), pos.getZ(), landform, config);
        // The same test as the search: at least min_land_fraction of 16 points within land_check_radius are land.
        // A spot a few blocks from the chosen candidate can land just under the line near a coast, so say "coastal"
        // with the count rather than calling it an island.
        int land = search.landPoints(pos.getX(), pos.getZ(), config);
        String kind = search.onMainland(pos.getX(), pos.getZ(), config) ? "mainland" : land * 2 >= SpawnSearch.LAND_POINTS ? "coastal" : "sea";
        src.sendSuccess(() -> Component.translatable("terranatalis.command.landform", id, score,
            Component.translatable("terranatalis.command.landform." + kind), land, SpawnSearch.LAND_POINTS, config.landCheckRadius())
            .withStyle(ChatFormatting.GRAY), false);
    }

    private static int options(CommandContext<CommandSourceStack> ctx) {
        NatalisConfig config = NatalisConfig.load();
        for (SpawnOption o : config.options()) {
            MutableComponent line = Component.literal(o.id() + ": ").append(o.fullName());
            if (o.usesClimate()) {
                line.append(Component.translatable("terranatalis.command.options.ranges",
                    fmt(o.minTemp()), fmt(o.maxTemp()), fmt0(o.minRain()), fmt0(o.maxRain())).withStyle(ChatFormatting.GRAY));
            }
            ctx.getSource().sendSuccess(() -> line, false);
        }
        return config.options().size();
    }

    private static int find(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack src = ctx.getSource();
        String id = StringArgumentType.getString(ctx, "option");
        NatalisConfig config = NatalisConfig.load();
        SpawnOption option = config.find(id).orElse(null);
        if (option == null) {
            src.sendFailure(Component.translatable("terranatalis.command.find.unknown", id));
            return 0;
        }
        if (!option.usesClimate()) {
            src.sendFailure(Component.translatable("terranatalis.command.find.tfc_default", option.displayName()));
            return 0;
        }
        ServerLevel level = src.getServer().getLevel(Level.OVERWORLD);
        SpawnSearch search = level == null ? null : SpawnSearch.of(level).orElse(null);
        if (search == null) {
            src.sendFailure(Component.translatable("terranatalis.command.find.not_tfc"));
            return 0;
        }
        long start = System.nanoTime();
        SpawnSearch.Walker walker = search.walker(level, option, config);
        java.util.List<SpawnSearch.Candidate> pool = search.nextPool(walker, config, java.util.List.of());
        SpawnSearch.Candidate c = pool.isEmpty() ? null : pool.get(0);
        long ms = (System.nanoTime() - start) / 1_000_000L;
        if (c == null) {
            src.sendFailure(Component.translatable("terranatalis.command.find.none", option.displayName(), walker.samples(), ms));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("terranatalis.command.find.found", option.displayName(),
            coords(c.x(), c.estimatedY(), c.z()), c.landform(), c.score(), fmt(c.averageTemp()), fmt0(c.climate().rainfall()), c.samples(), ms), false);
        return 1;
    }

    /** Green, underlined coordinates; clicking puts a /tp command in the chat box. */
    private static Component coords(int x, int y, int z) {
        String text = x + " " + y + " " + z;
        String tp = "/tp @s " + text;
        return Component.literal(text).withStyle(s -> s.withColor(ChatFormatting.GREEN).withUnderlined(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, tp))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tp))));
    }

    private static String fmt(float f) {
        return String.format("%.1f", f);
    }

    private static String fmt0(float f) {
        return String.format("%.0f", f);
    }
}
