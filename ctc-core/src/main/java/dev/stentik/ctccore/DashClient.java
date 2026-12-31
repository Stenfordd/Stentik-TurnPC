package dev.stentik.ctccore;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Watches the jump key: pressed again while in the air (and released since leaving the ground) = dash. */
@EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public class DashClient {
    private static boolean released;
    private static int used;
    private static long lastDash = -10_000;
    private static int lastCd = 1;
    private static long kick = -100;   // 3.6.1: when the view last opened up for a dash

    /** 2.9.1: how far the Kinetic boots' dash has charged again (0..1), for the bar in place of the XP bar. */
    public static float charge() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 1;
        return Math.min(1f, (p.level().getGameTime() - lastDash) / (float) lastCd);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.screen != null) return;
        boolean down = mc.options.keyJump.isDown();
        if (player.onGround() || player.isInWater() || player.getAbilities().flying || player.isPassenger() || player.isFallFlying()) {
            released = false;
            used = 0;
            return;
        }
        if (!down) {
            released = true;
            return;
        }
        int lvl = Chips.worn(player, net.minecraft.world.entity.EquipmentSlot.FEET, ChipType.KINETIC);
        if (released && used < (lvl >= 3 ? 2 : 1) && lvl > 0) {
            long now = player.level().getGameTime();
            if (used == 0 && now - lastDash >= lastCd) {   // a fresh dash starts the charge bar
                lastDash = now;
                lastCd = Combos.dashCooldown(player, DashPayload.cooldown(lvl));
            }
            used++;
            released = false;   // the second dash needs another press
            PacketDistributor.sendToServer(DashPayload.INSTANCE);
            kick = now;
        }
    }

    /** 3.6.1: the view opens for a moment, as far as the player allows it (FOV Effects in the options). */
    @SubscribeEvent
    public static void fov(net.neoforged.neoforge.client.event.ComputeFovModifierEvent event) {
        long n = event.getPlayer().level().getGameTime() - kick;
        if (n < 0 || n > 8) return;
        float k = 0.14f * (1 - n / 9f) * Minecraft.getInstance().options.fovEffectScale().get().floatValue();
        event.setNewFovModifier(event.getNewFovModifier() * (1 + k));
    }
}
