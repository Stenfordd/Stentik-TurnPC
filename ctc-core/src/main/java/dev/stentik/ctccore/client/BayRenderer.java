package dev.stentik.ctccore.client;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.Bay;
import dev.stentik.ctccore.BayBE;
import dev.stentik.ctccore.BayRecipe;
import dev.stentik.ctccore.CtcCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.Block;

/** 3.7: the Assembly Bay and the machine that grows on it. */
public class BayRenderer extends MachineRenderer<BayBE> {
    static final Map<String, BayModel> WALLS = new HashMap<>();
    private static final Map<String, List<BayModel.Part>> PARTS = new HashMap<>();

    public BayRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    static List<BayModel.Part> parts(String id) {
        return PARTS.computeIfAbsent(id, k -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(CtcCore.id("machine/" + k + ".txt"))) {
                return BayModel.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (java.io.IOException | RuntimeException e) {
                org.slf4j.LoggerFactory.getLogger("ctccore").warn("no pieces for {}", k, e);
                return List.of();
            }
        });
    }

    @Override
    List<Mesh> meshes(BayBE be, float partial, Look l) {
        BayRecipe r = be.shown();
        double done = be.building != null && r != null ? Math.min(1, (be.progress + (be.hungry ? 0 : partial)) / r.time()) : !be.items.getStackInSlot(BayBE.OUT).isEmpty() ? 2 : -1;
        BayModel m = new BayModel(l.skin());
        m.camera(l.time(), l.cam().x, l.cam().y, l.cam().z);
        m.moving(r == null ? List.of() : parts(r.blueprint()), done, l.near());
        return List.of(WALLS.computeIfAbsent(l.skin(), k -> new BayModel(k).walls()), m);
    }

    @Override
    int color(Block b) {
        return b == Bay.PLATE.get() ? 0xFFB050 : b == Bay.ARM.get() ? 0xFF783C : b == Bay.CRANE.get() ? 0xFFE650 : 0x6EAAE6;
    }
}
