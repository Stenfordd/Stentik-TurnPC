package dev.stentik.ctccore.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.stentik.ctccore.CogBE;
import dev.stentik.ctccore.GrandCog;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
        m.free = be.getLevel() != Minecraft.getInstance().level;
        m.camera(l.time(), l.cam().x, l.cam().y, l.cam().z);
        m.sky = be.sky;
        m.button = !be.owned[0] && !be.owned[1] ? 0 : be.works(CogBE.CHARGE) || be.works(CogBE.REPAIR) ? 2 : 1;
        m.service = Mth.lerp(partial, be.servedOld, be.served);
        m.burst = (be.burstAge + partial) / 20;
        if (l.cam().horizontalDistanceSqr() > 120 * 120) return List.of(m.far(on, power));
        m.moving(on, turn, be.charged(), power, be.gauge, l.near());
        boolean lit = on > .5;
        return List.of(WALLS.computeIfAbsent(l.skin() + lit, k -> new CogModel(l.skin()).walls(lit)), m);
    }

    /** For the picture in the Skins tab. */
    static CogModel still(String skin) {
        return WALLS.computeIfAbsent(skin + true, k -> new CogModel(skin).walls(true));
    }

    /** Goods on the belts: cobblestone goes in, what was ordered comes out. */
    @Override
    void items(CogBE be, float partial, Look l, PoseStack pose, MultiBufferSource buffers) {
        double t = l.time();
        boolean busy = be.power > 0 && !be.orders.isEmpty() && be.status.isEmpty();
        for (int q = -1; q <= 1; q += 2) {
            if (q > 0 ? !busy : be.power <= 0 || be.matter <= 0) continue;
            ItemStack s = q < 0 ? STONE : new ItemStack(be.orders.get(0).good.item());
            for (int i = 0; i < 2; i++) {
                double z = (i + t * .55) % 2 / 2;
                pose.pushPose();
                pose.translate(q * 1.7, 1.86, q < 0 ? -7.2 + z * 2.1 : -5.1 - z * 2.1);
                pose.scale(.5f, .5f, .5f);
                Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, Math.max(l.block(), 120) | l.sky() << 16, OverlayTexture.NO_OVERLAY, pose, buffers, be.getLevel(), i);
                pose.popPose();
            }
        }
    }

    private static final ItemStack STONE = new ItemStack(Items.COBBLESTONE);

    @Override
    int color(Block b) {
        return b == GrandCog.GLASS.get() || b == Blocks.BEACON ? 0x50E6F0 : b == GrandCog.RING.get() ? 0xFFB050 : 0x9A96B0;
    }

    /** What it makes in the sky is meant to be seen from everywhere. */
    @Override
    public int getViewDistance() {
        return 512;
    }

    /** With the light in the sky. */
    @Override
    public AABB getRenderBoundingBox(CogBE be) {
        return new AABB(be.getBlockPos()).inflate(32, 0, 32).expandTowards(0, 110, 0);
    }
}
