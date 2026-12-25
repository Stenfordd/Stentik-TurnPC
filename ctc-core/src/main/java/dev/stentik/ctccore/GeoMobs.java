package dev.stentik.ctccore;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 2.8 Phase 2 mobs (GeckoLib): registrations, spawn eggs, the Flare mark, and the planet outposts swapping their old
 * stand-in boss for the new one. Without GeckoLib (CI) nothing here is registered.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class GeoMobs {
    public static final Map<CtcGeoMob.Kind, Supplier<EntityType<CtcGeoMob>>> TYPES = new EnumMap<>(CtcGeoMob.Kind.class);
    private static final int[][] EGG = { { 0x5C4A3A, 0x3CE06A }, { 0x4A4E57, 0xD9A440 }, { 0x2B2F3A, 0x3AD6FF }, { 0xC9D4E0, 0x5A8CFF },
            { 0x8A3A24, 0xFF8A3D }, { 0x2A2A22, 0xB6FF3A }, { 0x3A2A14, 0xFFD23A } };

    private GeoMobs() {
    }

    static void init(IEventBus modBus) {
        if (!Armors.GEO) return;
        LastFight.init(modBus);
        for (CtcGeoMob.Kind k : CtcGeoMob.Kind.values()) {
            Supplier<EntityType<CtcGeoMob>> type = CtcCore.ENTITY_TYPES.register(k.id, () -> EntityType.Builder
                    .<CtcGeoMob>of((t, l) -> new CtcGeoMob(t, l, k), MobCategory.MONSTER).sized(k.width, k.height).clientTrackingRange(10).build(k.id));
            TYPES.put(k, type);
            DeferredItem<Item> egg = CtcCore.ITEMS.register(k.id + "_spawn_egg",
                    () -> new DeferredSpawnEggItem(type::get, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));   // Phase 3: Gemini's own egg textures, untinted
            Materials.ALL.add(egg);
        }
        Materials.ALL.add(CtcCore.ITEMS.register("void_herald_spawn_egg", () -> new DeferredSpawnEggItem(CtcCore.VOID_HERALD, 0xFFFFFF, 0xFFFFFF, new Item.Properties())));
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            for (var en : TYPES.entrySet()) e.put(en.getValue().get(), en.getKey().attributes().build());
        });
    }

    public static boolean available() {
        return !TYPES.isEmpty();
    }

    public static CtcGeoMob create(CtcGeoMob.Kind kind, ServerLevel level) {
        var t = TYPES.get(kind);
        return t == null ? null : t.get().create(level);
    }

    /** Solar Herald's Flare mark: +15% damage taken while it lasts. */
    @SubscribeEvent
    public static void flare(LivingIncomingDamageEvent event) {
        long until = event.getEntity().getPersistentData().getLong("ctcFlareMark");
        if (until > 0 && event.getEntity().level().getGameTime() < until) event.setAmount(event.getAmount() * 1.15f);
    }

    /** The planet outposts still hold their old stand-in boss (tagged ctc_boss_&lt;planet&gt;): swap it for the new one. */
    @SubscribeEvent
    public static void outpostBoss(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (!available() || !(event.getLevel() instanceof ServerLevel level) || e instanceof CtcGeoMob) return;
        CtcGeoMob.Kind kind = null;
        for (String tag : e.getTags())
            switch (tag) {
                case "ctc_boss_moon" -> kind = CtcGeoMob.Kind.LUNAR_SENTINEL;
                case "ctc_boss_mars" -> kind = CtcGeoMob.Kind.MARTIAN_WARDEN;
                case "ctc_boss_venus" -> kind = CtcGeoMob.Kind.VENUSIAN_ORACLE;
                case "ctc_boss_mercury" -> kind = CtcGeoMob.Kind.SOLAR_HERALD;
                default -> { }
            }
        if (kind == null) return;
        CtcGeoMob boss = create(kind, level);
        if (boss == null) return;
        boss.moveTo(e.getX(), e.getY(), e.getZ(), e.getYRot(), 0);
        for (String tag : e.getTags()) boss.addTag(tag);
        boss.setPersistenceRequired();
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.STRUCTURE, null);
        event.setCanceled(true);
        level.getServer().execute(() -> level.addFreshEntity(boss));
    }

    /** Phase 3: the Venusian Oracle's acid totems and the Solar Herald's clones drop nothing. */
    @SubscribeEvent
    public static void noTotemLoot(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) {
        if (event.getEntity().getTags().contains(CtcGeoMob.TOTEM) || event.getEntity().getTags().contains(CtcGeoMob.CLONE)) event.getDrops().clear();
    }

    @SubscribeEvent
    public static void noTotemXp(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent event) {
        if (event.getEntity().getTags().contains(CtcGeoMob.TOTEM) || event.getEntity().getTags().contains(CtcGeoMob.CLONE)) event.setCanceled(true);
    }
}
