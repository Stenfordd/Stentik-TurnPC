package dev.stentik.ctccore;

import dev.stentik.ctccore.FoundryRecipes.Mold;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Pictures only (branch metro-shots): the real Foundry. */
public final class FoundryPictures {
    static final BlockPos AT = new BlockPos(7000, -60, 0);

    private static ItemStack item(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), n);
    }

    public static BlockPos at(int n) {
        return AT.offset(n * 40, 0, 0);
    }

    /** What the picture is of. */
    public static void go(ServerPlayer p, int n, String what) {
        ServerLevel l = p.serverLevel();
        BlockPos at = at(n);
        p.setGameMode(GameType.CREATIVE);
        if (!l.getBlockState(at).is(Foundry.CORE.get())) l.setBlock(at, Foundry.CORE.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
        FoundryBE be = (FoundryBE) l.getBlockEntity(at);
        for (String w : what.split(" ")) switch (w.split(":")[0]) {
            case "hint" -> be.hint();
            case "build" -> { for (int f = 1; f <= Integer.parseInt(w.split(":")[1]); f++) Foundry.build(l, at, Direction.SOUTH, f, p); be.recheck = true; be.tick(); }
            case "some" -> { for (var s : Foundry.spots(1)) if (s.y() < 2 && s.table() < 0 && s.x() < 1) l.setBlock(s.in(at, Direction.SOUTH), s.block().defaultBlockState(), 3); }
            case "molds" -> { for (Mold m : Mold.values()) be.molds.setStackInSlot(m.ordinal(), new ItemStack(Foundry.MOLDS.get(m.ordinal()).get())); }
            case "fill" -> { for (int i = 0; i < be.tanks.length; i++) be.tanks[i] = 3600 - i * 500; be.energy.set(150_000); be.items.setStackInSlot(0, new ItemStack(Items.COAL, 40));
                be.items.setStackInSlot(10, item("create:precision_mechanism", 12)); be.items.setStackInSlot(11, item("create:brass_block", 4)); be.items.setStackInSlot(12, item("createaddition:brass_rod", 8)); be.items.setStackInSlot(13, item("minecraft:gold_block", 2)); be.items.setStackInSlot(14, item("createaddition:electrum_rod", 8)); }
            case "raw" -> be.items.setStackInSlot(1, item(w.substring(4), 64));
            case "turn" -> be.turned = 1;
            case "cast" -> { String[] c = w.split(":"); be.places[Integer.parseInt(c[1])].recipe = CtcCore.id("foundry/" + c[2]); be.button(5000 + Integer.parseInt(c[1])); }
            case "pick" -> { String[] c = w.split(":"); be.places[Integer.parseInt(c[1])].recipe = CtcCore.id("foundry/" + c[2]); be.places[Integer.parseInt(c[1])].auto = c.length > 3; }
            case "take" -> { for (int i = 19; i < 22; i++) be.items.setStackInSlot(i, ItemStack.EMPTY); }
            case "shaft" -> { for (int s = -1; s <= 1; s += 2) for (int x = 3; x < 6; x++) {
                var st = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:shaft")).defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X);
                l.setBlock(be.at(s * x, 1, 0), st, 3);
                l.setBlock(be.at(s * 5, 0, 0), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3); } }
            case "hold" -> p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, w.length() > 5 ? item(w.substring(5), 1) : ItemStack.EMPTY);
            case "open" -> p.openMenu(be, at);
            default -> { }
        }
        be.changed();
        if (what.contains("hint")) {
            var all = FoundryRecipes.castings(l);
            var log = org.slf4j.LoggerFactory.getLogger("ctccore/clienttest");
            log.info("clienttest castings {} meltings {}: {}", all.size(), l.getRecipeManager().getAllRecipesFor(FoundryRecipes.MELTING.get()).size(), all.stream().map(r -> r.id().getPath().substring(8)).toList());
            java.util.List<String> no = new java.util.ArrayList<>();
            for (String id : new String[] { "foundry_casing", "foundry_glass", "foundry_core", "casting_table", "titanium_casing", "arc_core", "void_casing", "void_claw", "rift_core", "blank_mold", "foundry/mold_bow" }) if (l.getRecipeManager().byKey(CtcCore.id(id)).isEmpty()) no.add(id);
            log.info("clienttest no recipe for {}", no);
        }
    }
}
