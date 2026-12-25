package dev.stentik.ctccore;

import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPOutputStream;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Branch metro-shots only: what the whole pack really has in it, for the texts of the quest book. */
public final class DataDump {
    private DataDump() {
    }

    public static void run(ServerLevel l, Path dir) throws Exception {
        var reg = l.registryAccess();
        var ops = RegistryOps.create(JsonOps.INSTANCE, reg);
        JsonObject o = new JsonObject();
        JsonObject biomes = new JsonObject(), placed = new JsonObject(), configured = new JsonObject();
        reg.registryOrThrow(Registries.BIOME).entrySet().forEach(e -> put(biomes, e.getKey().location().toString(), net.minecraft.world.level.biome.Biome.DIRECT_CODEC.encodeStart(ops, e.getValue())));
        reg.registryOrThrow(Registries.PLACED_FEATURE).entrySet().forEach(e -> put(placed, e.getKey().location().toString(), net.minecraft.world.level.levelgen.placement.PlacedFeature.DIRECT_CODEC.encodeStart(ops, e.getValue())));
        reg.registryOrThrow(Registries.CONFIGURED_FEATURE).entrySet().forEach(e -> put(configured, e.getKey().location().toString(), net.minecraft.world.level.levelgen.feature.ConfiguredFeature.DIRECT_CODEC.encodeStart(ops, e.getValue())));
        reg.registryOrThrow(Registries.BIOME).entrySet().forEach(e -> {   // with everything other mods put into it
            if (!(biomes.get(e.getKey().location().toString()) instanceof JsonObject b)) return;
            JsonArray fs = new JsonArray();
            e.getValue().getGenerationSettings().features().forEach(step -> {
                JsonArray a = new JsonArray();
                step.forEach(h -> h.unwrapKey().ifPresent(k -> a.add(k.location().toString())));
                fs.add(a);
            });
            b.add("features", fs);
            JsonObject sp = new JsonObject();
            for (var cat : net.minecraft.world.entity.MobCategory.values()) {
                JsonArray a = new JsonArray();
                e.getValue().getMobSettings().getMobs(cat).unwrap().forEach(m -> {
                    JsonObject x = new JsonObject();
                    x.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(m.type).toString());
                    x.addProperty("weight", m.getWeight().asInt());
                    a.add(x);
                });
                sp.add(cat.getName(), a);
            }
            b.add("spawners", sp);
        });
        o.add("biomes", biomes);
        write(dir, "biomes", biomes);
        o.add("placed", placed);
        write(dir, "placed", placed);
        o.add("configured", configured);
        write(dir, "configured", configured);
        JsonObject tags = new JsonObject();
        for (var key : java.util.List.of(Registries.BIOME, Registries.ITEM, Registries.BLOCK, Registries.ENTITY_TYPE)) {
            JsonObject t = new JsonObject();
            reg.registryOrThrow(key).getTags().forEach(p -> {
                JsonArray a = new JsonArray();
                p.getSecond().forEach(h -> h.unwrapKey().ifPresent(k -> a.add(k.location().toString())));
                t.add(p.getFirst().location().toString(), a);
            });
            tags.add(key.location().getPath(), t);
        }
        o.add("tags", tags);
        write(dir, "tags", tags);
        JsonObject mobs = new JsonObject();
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            try {
                var e = type.create(l);
                if (!(e instanceof LivingEntity x)) continue;
                JsonObject m = new JsonObject();
                m.addProperty("health", x.getMaxHealth());
                m.addProperty("armor", x.getArmorValue());
                if (x.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) m.addProperty("damage", x.getAttributeValue(Attributes.ATTACK_DAMAGE));
                m.addProperty("category", type.getCategory().getName());
                m.addProperty("fire", type.fireImmune());
                m.addProperty("name", type.getDescription().getString());
                var table = l.getServer().reloadableRegistries().getLootTable(x.getType().getDefaultLootTable());
                m.add("loot", net.minecraft.world.level.storage.loot.LootTable.DIRECT_CODEC.encodeStart(ops, table).result().orElse(new JsonObject()));
                if (x instanceof net.minecraft.world.entity.animal.Animal an) {   // food
                    JsonArray food = new JsonArray();
                    for (var it : BuiltInRegistries.ITEM) if (an.isFood(new net.minecraft.world.item.ItemStack(it))) food.add(BuiltInRegistries.ITEM.getKey(it).toString());
                    m.add("food", food);
                }
                mobs.add(id.toString(), m);
                x.discard();
            } catch (Throwable t) {
                mobs.addProperty(id.toString(), String.valueOf(t));
            }
        }
        o.add("mobs", mobs);
        write(dir, "mobs", mobs);
        JsonObject blocks = new JsonObject();
        for (var b : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(b).toString();
            if (!id.matches(".*(_ore|debris|sapling|flower|_log|_stem).*")) continue;
            put(blocks, id, net.minecraft.world.level.storage.loot.LootTable.DIRECT_CODEC.encodeStart(ops, l.getServer().reloadableRegistries().getLootTable(b.getLootTable())));
        }
        o.add("blocks", blocks);
        write(dir, "blocks", blocks);
        JsonObject recipes = new JsonObject();
        for (var r : l.getServer().getRecipeManager().getRecipes()) {
            try {
                put(recipes, r.id().toString(), net.minecraft.world.item.crafting.Recipe.CODEC.encodeStart(ops, r.value()));
            } catch (Throwable t) {
                // some special recipes cannot be written down
            }
        }
        o.add("recipes", recipes);
        write(dir, "recipes", recipes);
        JsonArray items = new JsonArray();
        for (var i : BuiltInRegistries.ITEM) items.add(BuiltInRegistries.ITEM.getKey(i).toString());
        o.add("items", items);
        write(dir, "items", items);
        JsonObject names = new JsonObject();
        Language.getInstance().getLanguageData().forEach((k, v) -> {
            if (k.matches("(biome|item|block|entity|structure)\\..*")) names.addProperty(k, v);
        });
        o.add("names", names);
        write(dir, "names", names);
        JsonObject structures = new JsonObject();
        reg.registryOrThrow(Registries.STRUCTURE).entrySet().forEach(e -> {
            JsonArray a = new JsonArray();
            e.getValue().biomes().forEach(h -> h.unwrapKey().ifPresent(k -> a.add(k.location().toString())));
            structures.add(e.getKey().location().toString(), a);
        });
        o.add("structures", structures);
        write(dir, "structures", structures);
        JsonObject dims = new JsonObject();
        for (ServerLevel d : l.getServer().getAllLevels()) {
            JsonArray a = new JsonArray();
            d.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().forEach(h -> h.unwrapKey().ifPresent(k -> a.add(k.location().toString())));
            dims.add(d.dimension().location().toString(), a);
            JsonObject st = new JsonObject();
            for (int i = 0; i < 40000; i++) {   // what is really there: 200 x 200 points, 400 blocks apart, three heights
                int x = (i % 200 - 100) * 400, z = (i / 200 - 100) * 400;
                for (int y : new int[] { 70, 10, -40 }) {
                    var h = d.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, d.getChunkSource().randomState().sampler());
                    String k = h.unwrapKey().map(q -> q.location().toString()).orElse("?");
                    st.addProperty(k, (st.has(k) ? st.get(k).getAsInt() : 0) + 1);
                }
                if (i > 8000 && !d.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) break;
            }
            dims.add("sample " + d.dimension().location(), st);
        }
        write(dir, "dims", dims);
        JsonArray mods = new JsonArray();
        net.neoforged.fml.ModList.get().getMods().forEach(m -> mods.add(m.getModId() + " " + m.getVersion()));
        o.add("mods", mods);
        write(dir, "mods", mods);
    }

    static void over(net.minecraft.server.MinecraftServer s, Path dir) throws Exception {
        ServerLevel d = s.overworld();
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        var g = d.getChunkSource().getGenerator();
        g.getBiomeSource().possibleBiomes().forEach(h -> h.unwrapKey().ifPresent(k -> a.add(k.location().toString())));
        o.add("possible", a);
        JsonObject st = new JsonObject();
        for (int i = 0; i < 160000; i++) {
            int x = (i % 400 - 200) * 256, z = (i / 400 - 200) * 256;
            for (int y : new int[] { 200, 66, 0, -50 }) {
                var h = g.getBiomeSource().getNoiseBiome(x >> 2, y >> 2, z >> 2, d.getChunkSource().randomState().sampler());
                String k = h.unwrapKey().map(q -> q.location().toString()).orElse("?");
                st.addProperty(k, (st.has(k) ? st.get(k).getAsInt() : 0) + 1);
            }
        }
        o.add("sample", st);
        o.addProperty("source", String.valueOf(g.getBiomeSource().getClass()));
        write(dir, "over", o);
    }

    private static void write(Path dir, String name, JsonElement what) throws Exception {
        Files.createDirectories(dir);
        try (var w = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(dir.resolve("dump_" + name + ".json.gz"))), StandardCharsets.UTF_8)) {
            new com.google.gson.Gson().toJson(what, w);
        }
        org.slf4j.LoggerFactory.getLogger("ctccore/clienttest").info("clienttest dumped {}", name);
    }

    private static void put(JsonObject o, String key, com.mojang.serialization.DataResult<JsonElement> r) {
        r.result().ifPresentOrElse(x -> o.add(key, x), () -> o.addProperty(key, "error " + r.error().map(Object::toString).orElse("")));
    }
}
