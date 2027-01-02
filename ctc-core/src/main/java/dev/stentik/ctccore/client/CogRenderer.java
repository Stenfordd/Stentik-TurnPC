package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.CogBE;
import dev.stentik.ctccore.GrandCog;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** 3.8: the Grand Cog. */
public class CogRenderer extends MachineRenderer<CogBE> {
    private static final Map<String, CogModel> WALLS = new HashMap<>();

    public CogRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    List<Mesh> meshes(CogBE be, float partial, Look l) {
        double on = Mth.lerp(partial, be.onOld, be.on), turn = Mth.lerp(partial, be.turnOld, be.turn), power = Mth.lerp(partial, be.shownOld, be.shown);
        if (FoundryRenderer.clock >= 0) { on = be.power > 0 ? 1 : 0; power = be.power; turn = l.time() * 1.4; }
        CogModel m = new CogModel(l.skin());
        m.camera(l.time(), l.cam().x, l.cam().y, l.cam().z);
        m.moving(on, turn, 0, be.charge, power, be.gauge, l.near());
        boolean lit = on > .5;
        return List.of(WALLS.computeIfAbsent(l.skin() + lit, k -> new CogModel(l.skin()).walls(lit)), m);
    }

    @Override
    int color(Block b) {
        return b == GrandCog.GLASS.get() || b == Blocks.BEACON ? 0x50E6F0 : b == GrandCog.RING.get() ? 0xFFB050 : 0x9A96B0;
    }

    /** With the beam. */
    @Override
    public AABB getRenderBoundingBox(CogBE be) {
        return super.getRenderBoundingBox(be).expandTowards(0, 40, 0);
    }
}
