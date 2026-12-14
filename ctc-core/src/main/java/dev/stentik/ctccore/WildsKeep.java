package dev.stentik.ctccore;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * 2.8.1: dying in the Wilds (the Overworld outside the Wall) keeps the inventory and the XP, like keepInventory.
 * The inventory is put aside on death (in the player's own saved data, so a crash before respawning loses nothing),
 * anything other mods still drop (Curios slots) is caught too, and all of it comes back on respawn.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
final class WildsKeep {
    private static final String KEY = "ctcWildsKeep";

    private WildsKeep() {
    }

    static boolean applies(ServerPlayer p) {
        Level l = p.level();
        return l.dimension() == Level.OVERWORLD && !Wall.inside(p.getX(), p.getZ())
                && !l.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY) && !p.isSpectator();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void death(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !applies(p)) return;
        CompoundTag keep = new CompoundTag();
        keep.put("inv", p.getInventory().save(new ListTag()));
        keep.put("extra", new ListTag());
        keep.putInt("lvl", p.experienceLevel);
        keep.putFloat("prog", p.experienceProgress);
        keep.putInt("total", p.totalExperience);
        p.getPersistentData().put(KEY, keep);
        p.getInventory().clearContent();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void drops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getPersistentData().contains(KEY)) return;
        ListTag extra = p.getPersistentData().getCompound(KEY).getList("extra", Tag.TAG_COMPOUND);
        for (ItemEntity e : event.getDrops())
            if (!e.getItem().isEmpty()) extra.add(e.getItem().save(p.registryAccess()));
        event.getDrops().clear();
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void xp(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.getPersistentData().contains(KEY)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void respawn(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getOriginal() instanceof ServerPlayer old) || !(event.getEntity() instanceof ServerPlayer now)) return;
        CompoundTag keep = old.getPersistentData().getCompound(KEY);
        if (keep.isEmpty()) return;
        old.getPersistentData().remove(KEY);
        now.getPersistentData().remove(KEY);
        now.getInventory().load(keep.getList("inv", Tag.TAG_COMPOUND));
        for (Tag t : keep.getList("extra", Tag.TAG_COMPOUND)) {
            ItemStack s = ItemStack.parseOptional(now.registryAccess(), (CompoundTag) t);
            if (!s.isEmpty() && !now.getInventory().add(s)) now.drop(s, false);
        }
        now.experienceLevel = keep.getInt("lvl");
        now.experienceProgress = keep.getFloat("prog");
        now.totalExperience = keep.getInt("total");
        now.displayClientMessage(net.minecraft.network.chat.Component.literal("The Wilds let you keep your gear.")
                .withStyle(net.minecraft.ChatFormatting.GRAY), true);
    }
}
