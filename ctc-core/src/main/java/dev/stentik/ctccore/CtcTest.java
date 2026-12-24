package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 2.8 test commands for operators (/ctctest ...): kits, elites with chips, Relic chips, an anomaly on the spot,
 * skipping drill waves, unlocking or resetting the routes and the End portal, the Wall title and the gates.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CtcTest {
    private CtcTest() {
    }

    private static final SuggestionProvider<CommandSourceStack> CHIPS = (c, b) -> {
        String rest = b.getRemaining();
        int cut = rest.lastIndexOf(' ') + 1;
        var sub = b.createOffset(b.getStart() + cut);
        List<String> ids = new ArrayList<>();
        for (ChipType t : ChipType.values()) ids.add(t.id);
        return SharedSuggestionProvider.suggest(ids, sub);
    };
    private static final SuggestionProvider<CommandSourceStack> MOBS = (c, b) -> SharedSuggestionProvider.suggest(
            List.of("zombie", "husk", "skeleton", "stray", "wither_skeleton", "vindicator", "pillager", "spider", "ravager", "piglin_brute", "blaze", "creeper"), b);

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("ctctest").requires(s -> s.hasPermission(2))
                .then(Commands.literal("kit").executes(CtcTest::kit))
                .then(Commands.literal("elite").then(Commands.argument("mob", StringArgumentType.word()).suggests(MOBS)
                        .executes(c -> elite(c, false, ""))
                        .then(Commands.argument("chips", StringArgumentType.greedyString()).suggests(CHIPS)
                                .executes(c -> elite(c, false, StringArgumentType.getString(c, "chips"))))))
                .then(Commands.literal("champion").then(Commands.argument("mob", StringArgumentType.word()).suggests(MOBS)
                        .executes(c -> elite(c, true, ""))
                        .then(Commands.argument("chips", StringArgumentType.greedyString()).suggests(CHIPS)
                                .executes(c -> elite(c, true, StringArgumentType.getString(c, "chips"))))))
                .then(Commands.literal("relic").then(Commands.argument("chip", StringArgumentType.word()).suggests(CHIPS).executes(c -> {
                    ChipType t = ChipType.byId(StringArgumentType.getString(c, "chip"));
                    if (t == null) return fail(c, "Unknown chip.");
                    give(c.getSource().getPlayerOrException(), ChipItem.relicOf(t));
                    return ok(c, "Relic " + t.id + " chip given.");
                })))
                // 2.8: put a chip straight into the held item (level 1-4 with Amplifiers), no slot limit
                .then(Commands.literal("chip").then(Commands.argument("chip", StringArgumentType.word()).suggests(CHIPS)
                        .executes(c -> chip(c, 1))
                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 4)).executes(c -> chip(c, IntegerArgumentType.getInteger(c, "level"))))))
                // 2.8: Weapon / Armor Mastery - awaken the held weapon and the worn armor at once, or add drill XP (home / far)
                .then(Commands.literal("awaken").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = 0;
                    for (var sl : new net.minecraft.world.entity.EquipmentSlot[] { net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                            net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                            net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
                        ItemStack s = p.getItemBySlot(sl);
                        if (!CombatMastery.gear(s) || CombatMastery.awake(s)) continue;
                        java.util.List<String> d = new java.util.ArrayList<>(s.getOrDefault(CtcCore.COMBAT.get(), java.util.List.of()));
                        d.removeIf(e -> e.startsWith("#trial:"));
                        d.add("#awake");
                        s.set(CtcCore.COMBAT.get(), java.util.List.copyOf(d));
                        n++;
                    }
                    return ok(c, n + " pieces awakened (Mastery level 1).");
                }))
                .then(Commands.literal("masteryxp").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000))
                        .executes(c -> masteryXp(c, true))
                        .then(Commands.literal("far").executes(c -> masteryXp(c, false)))))
                // 3.3: as after a won Sky arena of that tier
                .then(Commands.literal("masterysky").then(Commands.argument("tier", IntegerArgumentType.integer(1, 3)).executes(c -> {
                    CombatMastery.skyXp(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "tier"), false);
                    return ok(c, "Mastery XP of one won Sky arena given.");
                })))
                .then(Commands.literal("rift").executes(CtcTest::rift))
                // 3.1: all runs of the nearest anomaly won (its drill grows into the Deep Drill)
                .then(Commands.literal("opendeposit").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    for (Rifts.Rift r : Rifts.get(p.serverLevel()).list)
                        if (r.built && r.runs > 0 && r.core().closerThan(p.blockPosition(), 64)) {
                            while (r.runs > 0) Rifts.used(p.serverLevel(), r);
                            return ok(c, "Deposit open: " + r.ore.label + ".");
                        }
                    return fail(c, "No anomaly with runs left within 64 blocks.");
                }))
                .then(Commands.literal("wave").executes(c -> {
                    if (!Seismic.CREATE) return fail(c, "Create is missing.");
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    return CreateMachines.skipWave(p.serverLevel(), p.blockPosition()) ? ok(c, "Next wave comes now.") : fail(c, "No running drill within 64 blocks.");
                }))
                .then(Commands.literal("win").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int n = 0;
                    for (Entity e : p.serverLevel().getEntities((Entity) null, new AABB(p.blockPosition()).inflate(64), e -> e.getTags().contains(Seismic.RIFT_MOB))) {
                        e.kill();
                        n++;
                    }
                    return ok(c, n + " rift mobs killed (after the last wave this wins the run).");
                }))
                .then(Commands.literal("shards").then(Commands.argument("amount", IntegerArgumentType.integer(1, 100000)).executes(c -> {
                    ItemStack tool = c.getSource().getPlayerOrException().getMainHandItem();
                    if (!Mastery.tool(tool)) return fail(c, "Hold a tool.");
                    Mastery.addShards(tool, IntegerArgumentType.getInteger(c, "amount"));
                    return ok(c, "Shards added.");
                })))
                .then(Commands.literal("routes")
                        .then(Commands.literal("unlock").executes(c -> routes(c, true)))
                        .then(Commands.literal("reset").executes(c -> routes(c, false))))
                .then(Commands.literal("portal")
                        .then(Commands.literal("stable").executes(c -> portal(c, true)))
                        .then(Commands.literal("unstable").executes(c -> portal(c, false))))
                .then(Commands.literal("wallseen").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.getPersistentData().remove("ctcSawWall");
                    return ok(c, "THE WALL will show again when you come near it.");
                }))
                .then(Commands.literal("gates")
                        .then(Commands.literal("open").executes(c -> gates(c, true)))
                        .then(Commands.literal("close").executes(c -> gates(c, false)))
                        .then(Commands.literal("reset").executes(c -> {
                            WallWorks w = WallWorks.get(c.getSource().getServer());
                            for (WallWorks.Gate g : w.gates) {
                                WallWorks.setGate(c.getSource().getServer().overworld(), g, false);
                                g.everOpened = false;
                                g.progress = 0;
                            }
                            w.setDirty();
                            return ok(c, "Gates closed and need cranking again.");
                        }))));
    }

    private static int chip(CommandContext<CommandSourceStack> c, int level) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ItemStack s = p.getMainHandItem();
        ChipType t = ChipType.byId(StringArgumentType.getString(c, "chip"));
        if (t == null) return fail(c, "Unknown chip.");
        if (Gear.of(s) == Gear.NONE) return fail(c, "Hold a weapon, tool or armor piece.");
        java.util.List<String> chips = new java.util.ArrayList<>(s.getOrDefault(CtcCore.CHIPS.get(), java.util.List.of()));
        if (!chips.contains(t.id)) chips.add(t.id);
        s.set(CtcCore.CHIPS.get(), java.util.List.copyOf(chips));
        java.util.List<String> amps = new java.util.ArrayList<>(Chips.amps(s));
        amps.removeIf(x -> x.startsWith(t.id + ":"));
        for (int i = 1; i < level && t.leveled(); i++) amps.add(t.id + ":" + Math.min(3, i));
        if (amps.isEmpty()) s.remove(CtcCore.AMPS.get());
        else s.set(CtcCore.AMPS.get(), java.util.List.copyOf(amps));
        return ok(c, t.id + " chip (level " + Chips.rawLevel(s, t) + ") put into " + s.getHoverName().getString() + ".");
    }

    private static int masteryXp(CommandContext<CommandSourceStack> c, boolean home) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        int amount = IntegerArgumentType.getInteger(c, "amount");
        CombatMastery.drillXp(p.serverLevel(), p.blockPosition(), java.util.List.of(p.getUUID()), amount, home ? "wilds" : "moon");
        return ok(c, amount + " Mastery XP (" + (home ? "Wilds" : "planets") + ") given to the awakened weapon in hand and worn armor.");
    }

    private static int ok(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text).withStyle(ChatFormatting.GREEN), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal(text));
        return 0;
    }

    private static void give(ServerPlayer p, ItemStack s) {
        if (!p.getInventory().add(s)) p.drop(s, false);
    }

    private static void give(ServerPlayer p, String id, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        if (item != null && item != net.minecraft.world.item.Items.AIR) give(p, new ItemStack(item, count));
    }

    private static int kit(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        give(p, "ctccore:seismic_scanner", 1);
        give(p, "ctccore:seismic_drill", 1);
        give(p, "minecraft:coal_block", 16);
        give(p, "create:blaze_cake", 2);
        give(p, "ctccore:irradiated_core", 4);
        give(p, "ctccore:irradiation_chamber", 1);
        give(p, "createnuclear:lead_block", 8);
        give(p, "ctccore:resonant_core", 1);
        give(p, "ctccore:astral_key", 1);
        give(p, "ctccore:nav_data_mars", 1);
        give(p, "ctccore:nav_data_inner", 1);
        give(p, "ctccore:mastery_shard_cache", 4);
        give(p, "create:hand_crank", 1);
        return ok(c, "Test kit given.");
    }

    private static int elite(CommandContext<CommandSourceStack> c, boolean champion, String chips) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel l = p.serverLevel();
        String id = StringArgumentType.getString(c, "mob");
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id.contains(":") ? id : "minecraft:" + id));
        if (!(type.create(l) instanceof Mob m)) return fail(c, "Not a mob: " + id);
        List<ChipType> list = new ArrayList<>();
        for (String s : chips.trim().split("[ ,]+")) {
            if (s.isEmpty()) continue;
            ChipType t = ChipType.byId(s);
            if (t == null) return fail(c, "Unknown chip: " + s);
            list.add(t);
        }
        var look = p.getLookAngle();
        m.moveTo(p.getX() + look.x * 4, p.getY(), p.getZ() + look.z * 4, p.getYRot() + 180, 0);
        m.finalizeSpawn(l, l.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.COMMAND, null);
        m.setPersistenceRequired();
        if (list.isEmpty()) {   // 2.8 fix: without chips given, roll two combat chips (a plain mob was spawned before)
            ChipType[] pool = { ChipType.COPPER, ChipType.IRON, ChipType.EMBER, ChipType.TERRA, ChipType.KINETIC, ChipType.LUNAR,
                    ChipType.MARTIAN, ChipType.MERCURY, ChipType.VOID, ChipType.GRAVITY, ChipType.DUST, ChipType.ACID, ChipType.FLARE };
            while (list.size() < 2) {
                ChipType t = pool[l.random.nextInt(pool.length)];
                if (!list.contains(t)) list.add(t);
            }
        }
        Elites.equip(m, list, true);
        if (champion) {
            m.addTag(Seismic.RIFT_MOB);
            m.addTag(Seismic.CHAMPION);
            var hp = m.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                hp.addPermanentModifier(new AttributeModifier(CtcCore.id("rift_champion"), 1.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                m.setHealth(m.getMaxHealth());
            }
            m.setCustomName(Component.literal("Rift Champion").withStyle(ChatFormatting.GOLD));
            m.setCustomNameVisible(true);
            m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20 * 60 * 30, 0, false, false));
        }
        l.addFreshEntity(m);
        return ok(c, (champion ? "Champion " : "Elite ") + id + (list.isEmpty() ? "" : " with " + list.size() + " chip(s)") + " summoned.");
    }

    private static int rift(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        ServerLevel l = p.serverLevel();
        if (Rifts.place(l) == null) return fail(c, "No rifts in this dimension (Overworld, Moon, Mars, Venus, Mercury, End).");
        Rifts data = Rifts.get(l);
        Rifts.Rift r = new Rifts.Rift();
        var look = p.getLookAngle().normalize();
        r.x = (int) Math.round(p.getX() + look.x * 22);
        r.z = (int) Math.round(p.getZ() + look.z * 22);
        r.runs = Rifts.RUNS;
        r.ore = Deposit.random(Rifts.place(l), l.random);
        r.northSouth = Math.abs(look.z) > Math.abs(look.x);
        data.list.add(r);
        data.setDirty();
        Rifts.build(l, data, r);
        return r.built ? ok(c, "Anomaly built 22 blocks ahead (core at " + r.x + " " + r.y + " " + r.z + ", 3 runs).") : fail(c, "No ground there.");
    }

    private static int routes(CommandContext<CommandSourceStack> c, boolean on) {
        Routes r = Routes.get(c.getSource().getServer());
        r.mars = on;
        r.inner = on;
        r.setDirty();
        return ok(c, on ? "Routes to Mars, Venus and Mercury charted." : "Routes reset: Mars, Venus and Mercury locked.");
    }

    private static int portal(CommandContext<CommandSourceStack> c, boolean on) {
        Routes r = Routes.get(c.getSource().getServer());
        r.endStable = on;
        r.setDirty();
        return ok(c, on ? "End portal stable." : "End portal unstable again.");
    }

    private static int gates(CommandContext<CommandSourceStack> c, boolean open) {
        WallWorks w = WallWorks.get(c.getSource().getServer());
        if (w.gates.isEmpty()) return fail(c, "No gates yet (/ctcwall build).");
        for (WallWorks.Gate g : w.gates) WallWorks.setGate(c.getSource().getServer().overworld(), g, open);
        return ok(c, open ? "All gates open." : "All gates closed.");
    }
}
