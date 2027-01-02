package dev.stentik.ctccore;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** CI only (part of the ship test): a Deep Drill has to dig and give out ore, a Wall Breacher has to leave a clear passage. */
public final class SelfTest31 {
    private static final Logger LOG = LoggerFactory.getLogger("ctccore/shiptest");
    private static final BlockPos CORE = new BlockPos(3000, 100, 3000);
    private static WallBreach.Breach breach;
    private static int late;

    private SelfTest31() {
    }

    /** 3.5.4: the crash of 20 and 29 December: while chunks unload, more of them land on the same list. */
    private static void unloads() {
        var stored = new java.util.ArrayList<Long>();
        var self = new net.minecraft.world.level.entity.PersistentEntitySectionManager[1];
        var storage = new net.minecraft.world.level.entity.EntityPersistentStorage<net.minecraft.world.entity.Entity>() {
            @Override
            public java.util.concurrent.CompletableFuture<net.minecraft.world.level.entity.ChunkEntities<net.minecraft.world.entity.Entity>> loadEntities(net.minecraft.world.level.ChunkPos pos) {
                return java.util.concurrent.CompletableFuture.completedFuture(new net.minecraft.world.level.entity.ChunkEntities<>(pos, java.util.List.of()));
            }

            @Override
            public void storeEntities(net.minecraft.world.level.entity.ChunkEntities<net.minecraft.world.entity.Entity> e) {
                stored.add(e.getPos().toLong());
                if (e.getPos().x < 1000) for (int i = 0; i < 40; i++)
                    self[0].updateChunkStatus(new net.minecraft.world.level.ChunkPos(1000 + i * 7, e.getPos().x * 13 + e.getPos().z), net.minecraft.world.level.entity.Visibility.HIDDEN);
            }

            @Override
            public void flush(boolean sync) {}
        };
        var nothing = new net.minecraft.world.level.entity.LevelCallback<net.minecraft.world.entity.Entity>() {
            @Override public void onCreated(net.minecraft.world.entity.Entity e) {}
            @Override public void onDestroyed(net.minecraft.world.entity.Entity e) {}
            @Override public void onTickingStart(net.minecraft.world.entity.Entity e) {}
            @Override public void onTickingEnd(net.minecraft.world.entity.Entity e) {}
            @Override public void onTrackingStart(net.minecraft.world.entity.Entity e) {}
            @Override public void onTrackingEnd(net.minecraft.world.entity.Entity e) {}
            @Override public void onSectionChange(net.minecraft.world.entity.Entity e) {}
        };
        var m = new net.minecraft.world.level.entity.PersistentEntitySectionManager<net.minecraft.world.entity.Entity>(net.minecraft.world.entity.Entity.class, nothing, storage);
        self[0] = m;
        int n = 24;
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) m.updateChunkStatus(new net.minecraft.world.level.ChunkPos(x, z), net.minecraft.world.level.entity.Visibility.TICKING);
        m.tick();
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) m.updateChunkStatus(new net.minecraft.world.level.ChunkPos(x, z), net.minecraft.world.level.entity.Visibility.HIDDEN);
        for (int i = 0; i < 4; i++) m.tick();
        check(stored.size() == n * n && new java.util.HashSet<>(stored).size() == n * n, "unloads: " + stored.size() + " of " + n * n + " chunks stored");
        // the same the way the game does it without the fix, only to see it in the log
        try {
            var set = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) set.add(net.minecraft.world.level.ChunkPos.asLong(x, z));
            int[] k = { 0 };
            set.removeIf((it.unimi.dsi.fastutil.longs.LongPredicate) l -> {
                if (k[0] < 23040) for (int i = 0; i < 40; i++) set.add(net.minecraft.world.level.ChunkPos.asLong(1000 + i * 7, k[0]++));
                return true;
            });
            LOG.info("unloads ok (the old way went through this time)");
        } catch (RuntimeException e) {
            LOG.info("unloads ok (the old way: {})", e.toString());
        }
        check(ServerExit.alive(java.util.List.of("main")) && ServerExit.alive(java.util.List.of("x", "Server thread")) && !ServerExit.alive(java.util.List.of("DestroyJavaVM", "RenderManager-0-0")), "exit watch");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new IllegalStateException(what);
    }

    public static void start(ServerLevel l) {
        for (String id : new String[] { "createpropulsion:platinum_ingot", "createpropulsion:raw_platinum", "createpropulsion:platinum_sheet", "createpropulsion:copycat_wing",
                "createpropulsion:thruster", "createpropulsion:solid_fuel_thruster", "createpropulsion:liquid_vector_thruster", "createpropulsion:ion_thruster",
                "createpropulsion:vector_thruster", "createpropulsion:vector_core", "createpropulsion:rcs_thruster", "createpropulsion:single_rcs_thruster",
                "simulated:gimbal_sensor", "simulated:redstone_magnet", "simulated:gyroscopic_mechanism", "create:portable_fluid_interface", "create:redstone_link", "sim_copycats:light_copycat" })
            check(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElse(Items.AIR) != Items.AIR, "missing item " + id);
        for (String id : new String[] { "createpropulsion:crushing/scorchia", "create:splashing/crushed_raw_gold", "createpropulsion:stonecutting/copycat_wing_from_zinc" })
            check(l.getServer().getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent(), "missing recipe " + id);
        String sky = dev.stentik.ctccore.sky.SkyParkour.selfTest(l.getServer().getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM));
        check(sky == null, "sky parkour: " + sky);
        LOG.info("sky parkour ok");
        String drill = DrillEvents.selfTest(l, CORE.above(3));
        check(drill == null, "drill events: " + drill);
        LOG.info("drill events ok");
        String levels = CombatMastery.selfTest();
        check(levels == null, "weapon and armor mastery: " + levels);
        for (String part : new String[] { "cutter_head", "void_chamber", "placer_array", "plan_reader", "drive_unit", "bore_frame", "bay/tunnel_bore", "bay/seismic_drill", "bay/sky_beacon", "assembly_bay", "bay_plate", "bay_girder", "bay_crane", "assembly_arm", "research_glass", "cutter_ring_7", "cutter_ring_9", "cutter_ring_15", "compressed_deepslate", "quadruple_compressed_deepslate", "pentuple_compressed_deepslate", "cobbled_deepslate_from_compressed",
                "compressed_cobblestone", "pentuple_compressed_cobblestone", "cobblestone_from_compressed", "crushing/compressed_cobblestone", "crushing/compressed_deepslate", "crushing/pentuple_compressed_cobblestone" }) {
            try (var in = SelfTest31.class.getResourceAsStream("/data/ctccore/recipe/" + part + ".json")) {
                String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("createnuclear:steel_ingot", "minecraft:iron_ingot");
                net.minecraft.world.item.crafting.Recipe.CODEC.parse(l.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                        com.google.gson.JsonParser.parseString(json)).getOrThrow(e -> new IllegalStateException("recipe of " + part + ": " + e));
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
        // 3.5.1: every block of both kinds goes into the wheels, and a ring takes either kind
        for (var b : CreateMachines.COMPRESSED) {
            check(l.getServer().getRecipeManager().byKey(CtcCore.id("crushing/" + b.getId().getPath())).isPresent(), "nothing crushes " + b.getId());
            check(l.getServer().getRecipeManager().byKey(b.getId()).isPresent(), "no recipe " + b.getId());
        }
        for (String[] ring : new String[][] { { "cutter_ring_7", "double_" }, { "cutter_ring_9", "quadruple_" }, { "cutter_ring_15", "pentuple_" } }) {
            // steel is only in the whole pack: iron stands in for it here
            try (var in = SelfTest31.class.getResourceAsStream("/data/ctccore/recipe/" + ring[0] + ".json")) {
                String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("createnuclear:steel_ingot", "minecraft:iron_ingot");
                var recipe = net.minecraft.world.item.crafting.Recipe.CODEC.parse(l.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                        com.google.gson.JsonParser.parseString(json)).getOrThrow(e -> new IllegalStateException(ring[0] + ": " + e));
                for (var b : CreateMachines.COMPRESSED) {
                    var stone = new net.minecraft.world.item.ItemStack(b.get());
                    boolean right = b.getId().getPath().startsWith(ring[1]);
                    check(recipe.getIngredients().stream().anyMatch(i -> i.test(stone)) == right, ring[0] + (right ? " does not take " : " takes ") + b.getId());
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }
        LOG.info("rings take both kinds");
        LOG.info("compressed stone ok");
        unloads();
        LOG.info("mastery ok");
        String foundry = FoundryTest.run(l, CORE.offset(-200, 0, 0));
        check(foundry == null, "foundry: " + foundry);
        LOG.info("foundry ok");
        String machines = MachinesTest.run(l, CORE.offset(-200, 0, 120));
        check(machines == null, "machines: " + machines);
        LOG.info("station and bay ok");
        String tab = StatBoard.selfTest();
        check(tab == null, "TAB board: " + tab);
        LOG.info("TAB board ok");
        String tree = GatherEvents.selfTest(l, CORE.offset(200, 60, 200));
        check(tree == null, "Terra tree: " + tree);
        LOG.info("Terra tree ok");
        String mobs = DrillMobs.selfTest(l, CORE.above(3));
        check(mobs == null, "drill mobs: " + mobs);
        String kinds = Rifts.selfTest(l, CORE);
        check(kinds == null, "anomalies: " + kinds);
        LOG.info("drill mobs and anomalies ok");
        String bore = TunnelBore.selfTest(l, CORE.offset(200, 0, 200));
        check(bore == null, "tunnel bore: " + bore);
        String schem = BoreSchematic.selfTest(l, CORE.offset(200, 20, 200));
        check(schem == null, "tunnel bore: " + schem);
        LOG.info("tunnel bore ok");
        check(Omen.selfTest() == null, "omens: " + Omen.selfTest());
        ServerLevel upper = l.getServer().getLevel(dev.stentik.ctccore.sky.SkyWorld.DIM);
        String high = dev.stentik.ctccore.sky.SkyBoss.selfTest(upper, net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(upper));
        check(high == null, "upper sky: " + high);
        LOG.info("upper sky ok");
        var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
        String endless = EndlessArena.selfTest(upper, net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(upper));
        check(endless == null, "endless crown: " + endless);
        LOG.info("endless crown ok");
        ServerLevel theEnd = l.getServer().getLevel(net.minecraft.world.level.Level.END);
        String throne = LastFight.selfTest(theEnd, net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(theEnd));
        check(throne == null, "last throne: " + throne);
        LOG.info("last throne ok");
        String planets = PlanetMobs.selfTest(l, CORE.above(3), fake);
        check(planets == null, "planet mobs: " + planets);
        String sites = PlanetSites.selfTest(l);
        check(sites == null, "planet sites: " + sites);
        for (ServerLevel w : l.getServer().getAllLevels()) {
            check(!w.dimension().location().getPath().contains("orbit") || Rifts.place(w) == null, "an orbit counts as a planet: " + w.dimension().location());
            if (PlanetSites.planet(w) == null) continue;
            String real = PlanetSites.realTest(w);
            check(real == null, "site on real ground: " + real);
        }
        String relics = PlanetRelics.selfTest();
        check(relics == null, relics);
        check(l.getServer().getRecipeManager().byKey(CtcCore.id("orrery_of_worlds")).isPresent(), "no recipe for the Orrery of Worlds");
        LOG.info("planets ok");
        if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
            var worn = CreativeWorld.curios(net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l));
            LOG.info("curios slots: {}", worn == null ? null : worn.keySet());
            check(worn != null && worn.containsKey("gadget/getStacks") && worn.get("gadget/getStacks").getSlots() == 2, "no gadget slots in Curios: " + worn);
            check(worn.containsKey("relic/getStacks") && worn.get("relic/getStacks").isItemValid(0, new net.minecraft.world.item.ItemStack(PlanetRelics.ORRERY.get())), "no relic slot in Curios: " + worn.keySet());
            var h = worn.get("gadget/getStacks");
            check(h.isItemValid(0, new net.minecraft.world.item.ItemStack(dev.stentik.ctccore.sky.SkyItems.CHRONO_KEY.get())), "a gadget does not fit into its slot");
        }
        for (String id : new String[] { "storm_lens" }) check(l.getServer().getRecipeManager().byKey(CtcCore.id(id)).isPresent(), "no recipe " + id);
        String end = EndRitual.selfTest(l, CORE.above(6));
        check(end == null, "end ritual: " + end);
        LOG.info("end ritual ok");
        key(l);
        // an anomaly with all runs won, over gold
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setChunkForced((CORE.getX() >> 4) + x, (CORE.getZ() >> 4) + z, true);
        Rifts data = Rifts.get(l);
        Rifts.Rift r = new Rifts.Rift();
        r.x = CORE.getX();
        r.y = CORE.getY();
        r.z = CORE.getZ();
        r.runs = 1;
        r.built = true;
        r.ore = Deposit.GOLD;
        data.list.add(r);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) l.setBlock(CORE.offset(x, 0, z), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(CORE, Seismic.CORE.get().defaultBlockState(), Block.UPDATE_ALL);
        l.setBlock(CORE.above(), CreateMachines.DRILL.get().defaultBlockState(), Block.UPDATE_ALL);
        // a passage through the west side of the Wall, 20 blocks over the flat ground, with a hill in the way
        WallWorks w = WallWorks.get(l.getServer());
        w.built = true;
        WallWorks.Frame f = WallWorks.frame(0);
        int o = 250;
        BlockPos from = new BlockPos(f.lineX(o) + f.nx() * 15, -40, f.lineZ(o) + f.nz() * 15);
        for (int t = -64; t <= 32; t += 8) for (int a = -16; a <= 16; a += 8) {
            BlockPos p = new BlockPos(f.lineX(o + a) + f.nx() * t, 0, f.lineZ(o + a) + f.nz() * t);
            l.setChunkForced(p.getX() >> 4, p.getZ() >> 4, true);
        }
        Object plan = WallBreach.plan(l, w, from);
        check(plan instanceof WallBreach.Breach, "no plan: " + plan);
        breach = (WallBreach.Breach) plan;
        check(breach.floor == -41 && !breach.fromWilds, "wrong plan");
        for (int t = -29; t <= -14; t++) for (int mx = 0; mx < 15; mx++) for (int y = -46; y <= -20; y++) l.setBlock(breach.at(mx, y, t), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        check(WallBreach.plan(l, w, from.offset(f.nx() * 30, 0, f.nz() * 30)) instanceof String, "planned from too far away");
        w.breaches.add(breach);
    }

    /** True when everything has been checked. */
    public static boolean tick(ServerLevel l, int t) {
        BlockPos drill = CORE.above(), side = drill.offset(0, 1, 2);
        // a slow CI machine needs a while until the far chunks tick
        if (late == 0) {
            if (l.getBlockEntity(drill) instanceof SeismicDrill.DrillBE d && d.stage == 3) late = t - 30 + 1;
            else check(t < 1200, "the drill never started to tick");
        }
        if (late == 0) return false;
        t -= late;
        if (t == 30) {
            check(l.getBlockEntity(drill) instanceof SeismicDrill.DrillBE d && d.stage == 3, "the drill did not grow to stage 3");
            check(l.getCapability(Capabilities.ItemHandler.BLOCK, drill, Direction.UP) == null, "a drill before its third win gives out items");
            String waves = ((SeismicDrill.DrillBE) l.getBlockEntity(drill)).selfTest();
            check(waves == null, "drill waves: " + waves);
            LOG.info("drill waves ok");
            Rifts.used(l, Rifts.at(l, CORE));
        }
        if (t == 5 || t == 60) {
            String turns = FoundryTest.turns(l, CORE.offset(-200, 0, 0));
            check(turns == null, "foundry shaft: " + turns);
            if (t == 60) LOG.info("foundry shaft ok");
        }
        if (t == 80) {
            check(l.getBlockEntity(drill) instanceof SeismicDrill.DrillBE d && d.stage == DeepDrill.STAGE, "no Deep Drill");
            check(l.getBlockState(side).is(Seismic.CASING.get()), "no body at " + side + ": " + l.getBlockState(side));
            var tank = l.getCapability(Capabilities.FluidHandler.BLOCK, side, Direction.NORTH);
            check(tank != null, "no tank on the body");
            FluidStack fuel = null;
            for (var fl : BuiltInRegistries.FLUID) if (BuiltInRegistries.FLUID.getKey(fl).toString().equals("createdieselgenerators:diesel")) fuel = new FluidStack(fl, 5000);
            check(fuel != null && tank.fill(fuel, FluidAction.EXECUTE) == 5000, "it does not take diesel");
            check(tank.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), FluidAction.SIMULATE) == 0, "it takes water");
        }
        if (t < 700 || !breach.finished() && t < 2400) return false;
        var items = l.getCapability(Capabilities.ItemHandler.BLOCK, side, Direction.SOUTH);
        check(items != null, "no store on the body");
        int gold = 0;
        for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).is(Items.RAW_GOLD)) gold += items.extractItem(i, 64, false).getCount();
        LOG.info("deep drill: {} raw gold in {} ticks", gold, t - 80);
        check(gold >= 6 && gold <= (t - 60) * 16 / 1200 + 2, "wrong amount of ore: " + gold);
        check(Rifts.at(l, CORE).pumping, "it does not ask for its chunk");
        // the passage
        WallWorks w = WallWorks.get(l.getServer());
        LOG.info("passage: {} of {} slices, kinds {}", breach.done, WallBreach.LENGTH, java.util.Arrays.toString(breach.kinds));
        check(breach.finished(), "the passage is not finished");
        check(breach.kinds[0] == WallBreach.BRIDGE && breach.kinds[2] == WallBreach.TUNNEL && breach.kinds[3] == WallBreach.TUNNEL && breach.kinds[5] == WallBreach.BRIDGE, "wrong kinds");
        for (int d = -WallBreach.WILDS; d <= WallBreach.BASE; d++)
            for (int mx = 2; mx <= 12; mx++) {
                for (int y = 1; y <= WallBreach.HEIGHT; y++) {
                    BlockPos p = breach.at(mx, breach.floor + y, d);
                    check(l.getBlockState(p).isAir(), "blocked at " + p + ": " + l.getBlockState(p));
                    check(!WallWorks.protectedSpot(l, p) && !WallWorks.unbreakable(l, p) && WallWorks.passage(l, p), "no building allowed at " + p);
                }
                BlockPos p = breach.at(mx, breach.floor, d);
                BlockState s = l.getBlockState(p);
                check(s.is(WallBreach.ASPHALT.get()) || s.is(WallBreach.ASPHALT_LINE.get()) || s.is(WallBreach.ASPHALT_EDGE.get()), "no asphalt at " + p + ": " + s);
                check(WallWorks.unbreakable(l, p), "asphalt can be dug at " + p);
            }
        BlockState left = l.getBlockState(breach.at(2, breach.floor, 0)), right = l.getBlockState(breach.at(12, breach.floor, 0));
        check(left.is(WallBreach.ASPHALT_EDGE.get()) && left.getValue(WallBreach.Marked.FLIP) != right.getValue(WallBreach.Marked.FLIP), "edge lines not mirrored");
        LOG.info("edge lines {} {}", left, right);
        // a powered furnace that cooks has to be lit (in the passage, it is loaded)
        BlockPos fp = breach.at(7, breach.floor + 1, 0);
        if (l.getBlockState(fp).isAir()) {
            l.setBlock(fp, Blocks.FURNACE.defaultBlockState(), Block.UPDATE_ALL);
            var be = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) l.getBlockEntity(fp);
            be.getPersistentData().putInt("ctcPower", 1);
            be.setItem(0, new net.minecraft.world.item.ItemStack(Items.RAW_IRON, 4));
            ElectricHopper.setEnergy(be, 100_000);
            net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(l, fp, l.getBlockState(fp), be);
            check(l.getBlockState(fp).getValue(net.minecraft.world.level.block.FurnaceBlock.LIT), "a furnace on FE does not light up");
            var again = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(fp, l.getBlockState(fp), be.saveWithFullMetadata(l.registryAccess()), l.registryAccess());
            check(PoweredFurnace.level(again) == 1, "a powered furnace forgets its Power Chip when the chunk is saved");
            l.removeBlock(fp, false);
        }
        flask(l, fp);
        check(WallWorks.protectedSpot(l, breach.at(30, breach.floor, -20)), "building allowed next to the passage");
        BlockPos line = new BlockPos(Wall.POINTS[1][0], 80, Wall.POINTS[1][1] - 700);
        check(WallWorks.noBuild(l, line), "building allowed in the Wall");
        for (var key : java.util.List.of(net.minecraft.world.level.Level.NETHER, net.minecraft.world.level.Level.END))
            check(!WallWorks.noBuild(l.getServer().getLevel(key), line), "the Wall forbids building in " + key.location());
        var digger = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
        digger.getPersistentData().putInt("ctcMomentum", 200);
        digger.getPersistentData().putLong("ctcMined", l.getGameTime() - 190);
        Kinetic.keep(digger);
        check(digger.getPersistentData().getLong("ctcMined") == l.getGameTime(), "placing a block does not keep the Momentum");
        digger.getPersistentData().putLong("ctcMined", l.getGameTime() - 250);
        Kinetic.keep(digger);
        check(digger.getPersistentData().getLong("ctcMined") == l.getGameTime() - 250, "Momentum never ends");
        // from Ore Rip I two blocks high, one while sneaking, never a chest
        var pick = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        pick.set(CtcCore.CHIPS.get(), java.util.List.of(ChipType.KINETIC.id));
        BlockPos dig = new BlockPos(5000, 150, 5000);   // far from the Wall and the spawn protection
        l.getChunk(dig);
        digger.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        digger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pick);
        digger.moveTo(dig.getX() + 0.5, dig.getY() - 1, dig.getZ() + 2.5, 180, 0);
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        for (int k = 0; k < 5; k++) {
            for (int y = -2; y <= 1; y++) l.setBlock(dig.above(y), stone, Block.UPDATE_ALL);
            if (k == 3) l.setBlock(dig.below(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            digger.setShiftKeyDown(k == 2);
            digger.getPersistentData().putInt("ctcMomentum", k == 0 ? 5 : 60);
            digger.getPersistentData().putLong("ctcMined", l.getGameTime());
            BlockPos at = k == 4 ? dig.below() : dig;   // k 4: at the feet, then the one above goes and the floor stays
            digger.gameMode.destroyBlock(at);
            check(l.getBlockState(at).isAir(), "the tool does not dig, case " + k);
            check(l.getBlockState(k == 4 ? dig : dig.below()).isAir() == (k == 1 || k == 4), "two blocks high is wrong, case " + k);
            check(l.getBlockState(dig.below(2)).is(net.minecraft.world.level.block.Blocks.STONE), "it digs the floor, case " + k);
        }
        for (int y = -2; y <= 1; y++) l.removeBlock(dig.above(y), false);
        digger.setShiftKeyDown(false);
        check(digger.getInventory().countItem(net.minecraft.world.item.Items.COBBLESTONE) == 2, "Ore Rip does not put its blocks into the inventory: " + digger.getInventory().countItem(net.minecraft.world.item.Items.COBBLESTONE));
        digger.getInventory().clearContent();
        // a raised Quarry (Chip Focus, Relic) counts in the Chip panel too, and while the chip is switched off
        var big = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        big.set(CtcCore.CHIPS.get(), java.util.List.of(ChipType.QUARRY.id));
        check(Chips.full(big, ChipType.QUARRY) == 1, "a plain Quarry is not level 1");
        big.set(CtcCore.RELIC_CHIPS.get(), java.util.List.of(ChipType.QUARRY.id));
        check(Chips.full(big, ChipType.QUARRY) == 2 && GatherEvents.quarryRadius(big) == 2, "a raised Quarry is not level 2");
        big.set(CtcCore.CHIPS_DISABLED.get(), java.util.List.of(ChipType.QUARRY.id));
        check(Chips.full(big, ChipType.QUARRY) == 2 && Chips.level(big, ChipType.QUARRY) == 0, "a raised Quarry changes its level while it is off");
        digger.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        LOG.info("ore rip digs two high ok");
        digger.getPersistentData().remove("ctcMomentum");
        LOG.info("building in the nether ok");
        return true;
    }

    /** 3.2: 250 mB left in a Spout go into the flask and from there into a tank; other fluids do not mix. */
    private static void flask(ServerLevel l, BlockPos pos) {
        l.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:spout")).defaultBlockState(), Block.UPDATE_ALL);
        var water = net.minecraft.world.level.material.Fluids.WATER;
        var spout = l.getCapability(Capabilities.FluidHandler.BLOCK, pos, Direction.UP);
        check(spout != null && spout.fill(new FluidStack(water, 250), FluidAction.EXECUTE) == 250, "the spout takes no water");
        var flask = new net.minecraft.world.item.ItemStack(Materials.SPOUT_FLASK.get());
        check(SpoutFlask.use(flask, l, pos, Direction.DOWN, false) == 250 && SpoutFlask.fluid(flask).getAmount() == 250, "the flask did not take the rest");
        check(spout.getFluidInTank(0).isEmpty(), "the spout is not empty");
        spout.fill(new FluidStack(net.minecraft.world.level.material.Fluids.LAVA, 500), FluidAction.EXECUTE);
        check(SpoutFlask.use(flask, l, pos, Direction.NORTH, true) == 0 && SpoutFlask.use(flask, l, pos, Direction.NORTH, false) == 0, "the flask mixes fluids");
        l.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:fluid_tank")).defaultBlockState(), Block.UPDATE_ALL);
        check(SpoutFlask.use(flask, l, pos, Direction.NORTH, false) == -250 && SpoutFlask.fluid(flask).isEmpty(), "the flask did not pour out");
        check(SpoutFlask.use(flask, l, pos, Direction.NORTH, false) == 250, "the flask takes nothing from a tank");
        l.removeBlock(pos, false);
        check(l.getServer().getRecipeManager().byKey(CtcCore.id("spout_flask")).isPresent(), "no recipe for the flask");
        LOG.info("spout flask ok");
    }

    /** The Astral Key's recipes; Create Nuclear is not on the test server, so another ore stands in for its thorium. */
    private static void key(ServerLevel l) {
        check(l.getServer().getRecipeManager().byKey(CtcCore.id("unforged_key")).isPresent(), "no recipe for the Unforged Key");
        String json;
        try (var in = SelfTest31.class.getResourceAsStream("/data/ctccore/recipe/astral_key.json")) {
            json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("createnuclear:raw_thorium", "ctccore:selenite");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        var recipe = net.minecraft.world.item.crafting.Recipe.CODEC.parse(l.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                com.google.gson.JsonParser.parseString(json)).getOrThrow();
        check(recipe instanceof com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe s && s.getSequence().size() == 6
                && s.getLoops() == 1 && s.getTransitionalItem().is(CreateMachines.INCOMPLETE_KEY.get()) && s.getIngredient().test(new net.minecraft.world.item.ItemStack(Seismic.UNFORGED_KEY.get())),
                "the Astral Key's assembly is wrong: " + recipe);
        LOG.info("astral key ok");
    }

    // ---------- pictures for the client test ----------

    private static final String[] VIEWS = { "1_deep_drill_front", "2_deep_drill_back", "3_stages", "4_beams_scanner", "5_passage_road", "6_passage_inside", "7_beacon_furnace" };

    public static String view(int n) {
        return n < VIEWS.length ? VIEWS[n] : null;
    }

    /** Sets up the scene and puts the player where it looks good. */
    public static void look(net.minecraft.server.level.ServerPlayer p, int n) {
        ServerLevel l = p.server.overworld();
        BlockPos d = CORE.above();
        if (n == 0) {
            l.setDayTime(6000);
            l.setWeatherParameters(99999, 0, false, false);
            p.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, p.server);
            p.server.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, p.server);
            p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
            for (int x = -12; x <= 60; x++) for (int z = -12; z <= 12; z++) if (l.getBlockState(CORE.offset(x, 0, z)).isAir())
                l.setBlock(CORE.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        var facing = l.getBlockState(d).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        int fx = facing.getStepX(), fz = facing.getStepZ();
        switch (n) {
            case 0 -> side(p, l, d, -fx, -fz);
            case 1 -> side(p, l, d, fx, fz);
            case 2 -> {
                Deposit[] ores = { Deposit.COPPER, Deposit.REDSTONE, Deposit.DIAMOND };
                for (int i = 0; i < 3; i++) {
                    BlockPos c = CORE.offset(18 + i * 7, 0, 0);
                    l.setBlock(c, Seismic.CORE.get().defaultBlockState().setValue(AnomalyCore.ACTIVE, false), Block.UPDATE_ALL);
                    l.setBlock(c.above(), CreateMachines.DRILL.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (l.getBlockEntity(c.above()) instanceof SeismicDrill.DrillBE be) {
                        be.stage = i + 1;
                        be.ore = ores[i];
                        be.sendData();
                    }
                }
                aim(p, l, CORE.getX() + 25.5, CORE.getY() + 6, CORE.getZ() + 15, CORE.getX() + 25.5, CORE.getY() + 4, CORE.getZ() + 0.5);
            }
            case 3 -> {
                Deposit[] ores = Deposit.values();
                for (int i = 0; i < ores.length; i++) {
                    BlockPos c = CORE.offset(16 + i * 4, 0, -10);
                    l.setBlock(c, Seismic.CORE.get().defaultBlockState(), Block.UPDATE_ALL);
                    if (l.getBlockEntity(c) instanceof AnomalyCore.BE be) be.setOre(ores[i]);
                }
                p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                var s = new net.minecraft.world.item.ItemStack(Seismic.SCANNER.get());
                new Scanner.Found(Deposit.REDSTONE, l.dimension().location().toString(), CORE.getX() + 400, CORE.getZ() - 300, Deposit.REDSTONE, 2).to(s);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
                double x = CORE.getX() + 34, y = CORE.getY() + 9, z = CORE.getZ() + 16;
                aim(p, l, x, y, z, x, y + 1, CORE.getZ() - 10);
                var from = new net.minecraft.world.phys.Vec3(x, y + 1.1, z);
                var dir = new net.minecraft.world.phys.Vec3(0.55, 0, -0.83);
                Guide.beam(p, from.add(dir.scale(1.5)), from.add(dir.scale(48)), Deposit.REDSTONE.color, 200);
            }
            case 4, 5 -> {
                p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                p.getPersistentData().putBoolean("ctcSawWall", true);
                WallBreach.Breach b = WallWorks.get(p.server).breaches.get(0);
                if (n == 4) {
                    BlockPos a = b.at(-14, b.floor + 14, WallBreach.BASE + 14), c = b.at(7, b.floor + 3, -10);
                    aim(p, l, a.getX(), a.getY(), a.getZ(), c.getX(), c.getY(), c.getZ());
                } else {
                    BlockPos a = b.at(5, b.floor + 3, -3), c = b.at(7, b.floor + 3, -50);
                    aim(p, l, a.getX() + 0.5, a.getY(), a.getZ() + 0.5, c.getX() + 0.5, c.getY(), c.getZ() + 0.5);
                }
            }
            default -> {
                BlockPos c = CORE.offset(-9, 1, 9);
                l.setBlock(c, dev.stentik.ctccore.sky.SkyItems.SKY_BEACON.get().defaultBlockState(), Block.UPDATE_ALL);
                for (int i = 0; i < 2; i++) {
                    BlockPos f = c.offset(i == 0 ? -2 : 2, 0, 0);
                    l.setBlock(f, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
                    if (!(l.getBlockEntity(f) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity be)) continue;
                    be.getPersistentData().putInt("ctcPower", i == 0 ? 1 : 4);
                    if (i == 1) {
                        be.setItem(0, new net.minecraft.world.item.ItemStack(Items.RAW_IRON, 64));
                        ElectricHopper.setEnergy(be, 1_000_000);
                    }
                }
                aim(p, l, c.getX() + 0.5, c.getY() + 0.6, c.getZ() + 3.2, c.getX() + 0.5, c.getY() + 0.7, c.getZ() + 0.5);
            }
        }
    }

    /** From the side (dx, dz) of the drill, a little around the corner, far enough to see all of it. */
    private static void side(net.minecraft.server.level.ServerPlayer p, ServerLevel l, BlockPos d, int dx, int dz) {
        aim(p, l, d.getX() + 0.5 + dx * 10 - dz * 5, d.getY() + 3, d.getZ() + 0.5 + dz * 10 + dx * 5, d.getX() + 0.5, d.getY() + 4.4, d.getZ() + 0.5);
    }

    private static void aim(net.minecraft.server.level.ServerPlayer p, ServerLevel l, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y - p.getEyeHeight(), dz = tz - z;
        p.teleportTo(l, x, y, z, (float) Math.toDegrees(Math.atan2(dz, dx)) - 90, (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
    }
}
