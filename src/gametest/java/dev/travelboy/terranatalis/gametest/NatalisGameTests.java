package dev.travelboy.terranatalis.gametest;

import java.util.HashSet;
import java.util.Set;

import com.google.gson.JsonParser;

import dev.travelboy.terranatalis.TerraNatalis;
import dev.travelboy.terranatalis.config.NatalisConfig;
import dev.travelboy.terranatalis.config.SpawnOption;
import dev.travelboy.terranatalis.spawn.RingWalk;
import dev.travelboy.terranatalis.spawn.SpawnSearch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Dev-only tests (not in the mod jar). */
@GameTestHolder(TerraNatalis.MOD_ID)
@PrefixGameTestTemplate(false)
public class NatalisGameTests {
    private static final String T = "empty";

    /** Cold Sweat's habitable world temperature in the pack: 41 to 100 F. */
    private static final float COLD_SWEAT_MIN_C = 5f, COLD_SWEAT_MAX_C = 37.8f;

    @GameTest(template = T)
    public static void ringWalkCoversEveryPointNearestFirst(GameTestHelper h) {
        RingWalk w = new RingWalk(100, -50, 10, 30);
        Set<Long> seen = new HashSet<>();
        int lastRing = 0, count = 0;
        while (w.next()) {
            count++;
            int ring = Math.max(Math.abs(w.x() - 100), Math.abs(w.z() + 50)) / 10;
            if (count == 1) h.assertTrue(w.x() == 100 && w.z() == -50, "first point is the center");
            h.assertTrue(ring >= lastRing, "rings never go back inward");
            h.assertTrue(ring == w.ring(), "ring() matches the point");
            lastRing = ring;
            h.assertTrue(seen.add(((long) w.x() << 32) ^ (w.z() & 0xffffffffL)), "no point twice");
        }
        h.assertTrue(count == 7 * 7, "a 3-ring walk visits 49 points, got " + count);
        h.succeed();
    }

    @GameTest(template = T)
    public static void farRingsAreThinnedButReached(GameTestHelper h) {
        // 200 rings: the first 32 in full, then sparser; the walk still ends on the outermost rings
        RingWalk w = new RingWalk(0, 0, 1, 200);
        int count = 0, lastRing = 0, maxRing = 0;
        while (w.next()) {
            count++;
            int ring = Math.max(Math.abs(w.x()), Math.abs(w.z()));
            h.assertTrue(ring >= lastRing, "rings never go back inward");
            lastRing = ring;
            maxRing = Math.max(maxRing, ring);
        }
        int full = (2 * 200 + 1) * (2 * 200 + 1);
        h.assertTrue(maxRing >= 196, "reaches the outer rings, got " + maxRing);
        h.assertTrue(count < full / 4, "thinned: " + count + " of " + full);
        h.assertTrue(count > (2 * 32 + 1) * (2 * 32 + 1), "the first 32 rings are complete");
        h.succeed();
    }

    @GameTest(template = T)
    public static void defaultsAreSane(GameTestHelper h) {
        NatalisConfig c = NatalisConfig.defaults();
        Set<String> ids = new HashSet<>();
        for (SpawnOption o : c.options()) h.assertTrue(ids.add(o.id()), "duplicate id " + o.id());
        SpawnOption def = c.defaultSpawnOption();
        h.assertTrue(def.id().equals("latium") && def.usesClimate(), "default is the temperate climate start");
        // The temperate start's yearly average stays well inside Cold Sweat's habitable range
        h.assertTrue(def.minTemp() > COLD_SWEAT_MIN_C && def.maxTemp() < COLD_SWEAT_MAX_C, "latium inside Cold Sweat's range");
        h.assertTrue(c.find("fortuna").map(o -> !o.usesClimate()).orElse(false), "fortuna leaves the spawn to TFC");
        h.succeed();
    }

    @GameTest(template = T)
    public static void configRoundTripsThroughJson(GameTestHelper h) {
        NatalisConfig c = NatalisConfig.defaults();
        NatalisConfig back = NatalisConfig.fromJson(JsonParser.parseString(c.toJson().toString()).getAsJsonObject());
        h.assertTrue(back.equals(c), "defaults survive a JSON round trip");
        h.succeed();
    }

    @GameTest(template = T)
    public static void customOptionsParse(GameTestHelper h) {
        String json = """
            { "default_option": "nope", "search_step": 4,
              "options": [
                { "id": "baetica", "name": "Baetica", "climate": "Warm", "difficulty": "easy",
                  "temperature": [24, 16], "rainfall": [100, 300], "center_x": 500, "center_z": -2000 },
                { "id": "sors", "mode": "tfc_default" } ] }""";
        NatalisConfig c = NatalisConfig.fromJson(JsonParser.parseString(json).getAsJsonObject());
        SpawnOption b = c.find("baetica").orElseThrow();
        h.assertTrue(b.minTemp() == 16 && b.maxTemp() == 24, "reversed range is sorted");
        h.assertTrue(b.centerX() == 500 && b.centerZ() == -2000, "center read");
        h.assertTrue(b.matches(20, 200) && !b.matches(25, 200) && !b.matches(20, 301), "range checks");
        h.assertTrue(b.matches(16, 100) && b.matches(24, 300), "range ends are inclusive");
        h.assertTrue(!c.find("sors").orElseThrow().usesClimate(), "tfc_default mode");
        h.assertTrue(c.resolve("unknown").id().equals("baetica"), "unknown default falls back to the first option");
        h.assertTrue(c.searchStep() == 16, "step clamped to 16");
        h.assertTrue(c.maxHeightAboveSea() == 48 && b.maxHeightAboveSea() == null, "height cap defaults");
        h.succeed();
    }

    @GameTest(template = T)
    public static void elevationCoolsTheAverage(GameTestHelper h) {
        h.assertTrue(SpawnSearch.averageTempAtHeight(15f, 63) == 15f, "no change at sea level");
        float hill = SpawnSearch.averageTempAtHeight(15f, 120);
        h.assertTrue(hill < 15f && hill > 0f, "57 blocks up is cooler, got " + hill);
        h.succeed();
    }

    /** Only meaningful when the test server's overworld uses TFC's generator; otherwise it just reports that. */
    @GameTest(template = T, timeoutTicks = 2000)
    public static void everyClimateOptionFindsAMatchingColumn(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().overworld();
        var search = SpawnSearch.of(level);
        if (search.isEmpty()) {
            TerraNatalis.LOGGER.info("GameTest: overworld is not a TFC world, climate search not tested here");
            h.succeed();
            return;
        }
        NatalisConfig c = NatalisConfig.defaults();
        for (SpawnOption o : c.options()) {
            if (!o.usesClimate()) continue;
            long t = System.nanoTime();
            SpawnSearch.Candidate cand = search.get().walker(level, o, c).next();
            long ms = (System.nanoTime() - t) / 1_000_000L;
            h.assertTrue(cand != null, "no column for " + o.id());
            SpawnSearch.Climate cl = search.get().climateAt(cand.x(), cand.z());
            TerraNatalis.LOGGER.info("GameTest: {} -> {} {}: {} C sea level, {} mm ({} samples, {} ms)",
                o.id(), cand.x(), cand.z(), cl.seaLevelTemp(), cl.rainfall(), cand.samples(), ms);
            h.assertTrue(o.matches(cand.averageTemp(), cl.rainfall()), o.id() + " column out of range");
            h.assertTrue(search.get().spawnable(cand.x(), cand.z()), o.id() + " column not spawnable land");
        }
        h.succeed();
    }
}
