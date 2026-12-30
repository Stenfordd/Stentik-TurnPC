package dev.stentik.ctccore;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Pictures only: the Research Station and the Assembly Bay in the game. what: words with a space between them. */
public final class MachinePictures {
    private MachinePictures() {
    }

    /** Middle on the ground of machine n; the front looks south (+z). */
    public static BlockPos at(int n) {
        return new BlockPos(6400 + n * 26, -60, 0);
    }

    private static ItemStack item(String id) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id)));
    }

    public static void go(ServerPlayer p, int n, String what) {
        ServerLevel l = p.serverLevel();
        BlockPos m = at(n);
        boolean bay = n >= 4;
        int r = bay ? 4 : 2;
        for (int x = -11; x <= 11; x++) for (int z = -10; z <= 12; z++) if (!l.getBlockState(m.offset(x, -1, z)).is(Blocks.SMOOTH_STONE)) l.setBlock(m.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
        BlockPos core = m.offset(0, 0, r);
        if (!(l.getBlockEntity(core) instanceof Machines.Big)) l.setBlock(core, (bay ? Bay.CORE.get() : CtcCore.STATION.get()).defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), 3);
        Machines.Big be = (Machines.Big) l.getBlockEntity(core);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        for (String w : what.split(" ")) {
            String[] a = w.split("=");
            switch (a[0]) {
                case "hint" -> be.hint();
                case "build" -> Machines.build(be, p);
                case "skin" -> be.skin(Integer.parseInt(a[1]));
                case "gear" -> { var s = (ResearchStationBlockEntity) be; s.energy.set(400_000); s.items.setStackInSlot(0, item(a[1])); }
                case "chip" -> ((ResearchStationBlockEntity) be).items.setStackInSlot(1, item(a[1]));
                case "start" -> ((ResearchStationBlockEntity) be).start();
                case "make" -> {
                    BayBE b = (BayBE) be;
                    b.energy.set(500_000);
                    b.recipe = CtcCore.id("bay/" + a[1]);
                    BayRecipe rec = BayRecipe.of(l, b.recipe);
                    int slot = 0;
                    if (a.length < 3) for (var q : rec.parts()) b.items.setStackInSlot(slot++, q.ingredient().getItems()[0].copyWithCount(q.count()));
                    else b.items.setStackInSlot(0, rec.parts().get(1).ingredient().getItems()[0].copyWithCount(1));
                    b.changed();
                }
                case "go" -> ((BayBE) be).button(100);
                case "progress" -> { ((BayBE) be).progress = (int) (Double.parseDouble(a[1]) * BayRecipe.of(l, ((BayBE) be).building).time()); be.changed(); }
                case "out" -> { ((BayBE) be).building = null; ((BayBE) be).items.setStackInSlot(BayBE.OUT, item(a[1])); }
                case "paid" -> { var st = MachineSkins.Store.of(p.server); st.paid[1] = 64; st.paid[4] = 64; st.paid[3] = 21; }
                case "survival" -> { p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); p.getInventory().add(new ItemStack(net.minecraft.world.item.Items.OXIDIZED_COPPER, 40)); }
                case "open" -> p.openMenu(be, be.getBlockPos());
                case "blocks" -> {
                    int i = 0;
                    for (var b : new net.minecraft.world.level.block.Block[] { CtcCore.STATION.get(), CtcCore.CASING.get(), CtcCore.RESEARCH_GLASS.get(), Bay.CORE.get(), Bay.PLATE.get(), Bay.GIRDER.get(), Bay.CRANE.get(), Bay.ARM.get() }) {
                        var st = b.defaultBlockState();
                        if (st.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) st = st.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
                        l.setBlock(m.offset(-7 + 2 * i, 0, 9), st, 2);
                        p.getInventory().setItem(i, new ItemStack(b));
                        i++;
                    }
                }
                default -> { }
            }
        }
    }
}
