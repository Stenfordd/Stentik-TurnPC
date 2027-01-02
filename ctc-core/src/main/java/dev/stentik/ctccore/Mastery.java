package dev.stentik.ctccore;

import java.util.ArrayList;
import java.util.List;

import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 2.7 Tool Mastery. Every pickaxe, shovel, axe and hoe gains Mastery XP from the blocks it mines properly. 10 levels,
 * one point per level for the perk tree. Levels 1 to 5 can be mined anywhere; for levels 6 to 10 only XP mined off-world
 * (the End, the Moon, Mars, Venus, Mercury) counts, the Nether counts as home. Level 3 = Fail-Safe (the tool never breaks),
 * level 5 = Chip Focus (one chip of the tool +1 level). Everything is stored on the tool and moves with Chip Transfer.
 */
@EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class Mastery {
    public static final int[] XP = { 100, 300, 700, 1_500, 3_000, 6_000, 10_000, 15_000, 22_000, 30_000 };
    public static final int MAX = 10, HOME_CAP = 3_000, FAIL_SAFE = 3, FOCUS = 5;
    /** Name colours per level band (Lv1-2 grey ... Lv10 gold). */
    public static final int[] COLORS = { 0xFFFFFF, 0xB8B8B8, 0xB8B8B8, 0x7FE07F, 0x7FE07F, 0x6FB8FF, 0x6FB8FF, 0xC77DFF, 0xC77DFF, 0xC77DFF, 0xFFC94A };
    public static final int ABILITY_PICK_CD = 1_200, ABILITY_DIG_CD = 1_800;

    /** The perk tree. Choice perks share a group: only one of them can be bought. */
    public enum Perk {
        EFFICIENT("efficient", 3, 1, null),
        STEADY("steady", 2, 1, null),
        ALL_TERRAIN("all_terrain", 1, 3, null),
        LONG_REACH("long_reach", 2, 3, null),
        NIGHT_SHIFT("night_shift", 1, 3, null),
        SOFT_TOUCH("soft_touch", 2, 5, null),
        PROSPECTOR("prospector", 3, 5, null),
        DEEP_MINER("deep_miner", 2, 5, null),
        PICKOBULUS("pickobulus", 1, 7, "ability"),
        EXCAVATOR("excavator", 1, 7, "ability"),
        HEAT_SHIELD("heat_shield", 1, 8, null),
        SELF_REPAIR("self_repair", 2, 8, null),
        EXTRA_SOCKET("extra_socket", 1, 10, "capstone"),
        EXTRA_AMP("extra_amp", 1, 10, "capstone");

        public final String id;
        public final int max, unlock;
        public final String group;

        Perk(String id, int max, int unlock, String group) {
            this.id = id;
            this.max = max;
            this.unlock = unlock;
            this.group = group;
        }

        public static Perk byId(String id) {
            for (Perk p : values()) if (p.id.equals(id)) return p;
            return null;
        }
    }

    private Mastery() {
    }

    // ================================================================== reading the tool

    /** Pickaxes, shovels, axes and hoes (also modded ones that are tagged as such). 3.9: an axe is a weapon for its chips, but it learns from wood as well, next to its Weapon Mastery. */
    public static boolean tool(ItemStack s) {
        return !s.isEmpty() && (Gear.of(s) == Gear.TOOL || s.getItem() instanceof net.minecraft.world.item.AxeItem) && (s.is(ItemTags.PICKAXES) || s.is(ItemTags.SHOVELS) || s.is(ItemTags.AXES) || s.is(ItemTags.HOES));
    }

    public static int home(ItemStack s) {
        return s.getOrDefault(CtcCore.MASTERY_HOME.get(), 0);
    }

    public static int far(ItemStack s) {
        return s.getOrDefault(CtcCore.MASTERY_FAR.get(), 0);
    }

    /** XP that counts: home XP up to the level 5 mark, off-world XP without a limit. */
    public static int xp(ItemStack s) {
        return Math.min(home(s), HOME_CAP) + far(s);
    }

    public static int level(ItemStack s) {
        if (s.isEmpty() || !s.has(CtcCore.MASTERY_HOME.get()) && !s.has(CtcCore.MASTERY_FAR.get())) return 0;
        int x = xp(s), l = 0;
        while (l < MAX && x >= XP[l]) l++;
        return l;
    }

    /** XP needed for the next level (0 at level 10). */
    public static int next(ItemStack s) {
        int l = level(s);
        return l >= MAX ? 0 : XP[l];
    }

    public static List<String> data(ItemStack s) {
        return s.getOrDefault(CtcCore.MASTERY.get(), List.of());
    }

    public static int rank(ItemStack s, Perk p) {
        for (String e : data(s)) {
            if (e.startsWith(p.id + ":")) {
                try {
                    return Math.min(p.max, Integer.parseInt(e.substring(p.id.length() + 1)));
                } catch (NumberFormatException ex) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /** Perks count only while the tool still has the level for them (the XP never goes down, so this is just a guard). */
    public static int perk(ItemStack s, Perk p) {
        if (!tool(s)) return 0;
        int r = rank(s, p);
        return r > 0 && level(s) >= p.unlock ? r : 0;
    }

    public static int spent(ItemStack s) {
        int n = 0;
        for (Perk p : Perk.values()) n += rank(s, p);
        return n;
    }

    public static int points(ItemStack s) {
        return Math.max(0, level(s) - spent(s));
    }

    public static boolean flag(ItemStack s, String f) {
        return data(s).contains("!" + f);
    }

    public static ChipType focus(ItemStack s) {
        for (String e : data(s)) if (e.startsWith("@focus:")) return ChipType.byId(e.substring(7));
        return null;
    }

    /** Level 3: the tool stops at 1 durability instead of breaking and works again after a repair. */
    public static boolean failSafe(ItemStack s) {
        return tool(s) && level(s) >= FAIL_SAFE;
    }

    /** Level 5: the focused chip works one level higher (Quarry never past 7x7). */
    public static int focusBonus(ItemStack s, ChipType t) {
        int own = t != null && t.leveled() && tool(s) && level(s) >= FOCUS && focus(s) == t ? 1 : 0;
        return t != null && CombatMastery.gear(s) ? Math.max(own, CombatMastery.focusBonus(s, t)) : own;   // 3.3: weapons and armor too
    }

    public static int extraSockets(ItemStack s) {
        return perk(s, Perk.EXTRA_SOCKET);
    }

    public static int extraAmps(ItemStack s) {
        return perk(s, Perk.EXTRA_AMP);
    }

    private static void write(ItemStack s, List<String> d) {
        if (d.isEmpty()) s.remove(CtcCore.MASTERY.get());
        else s.set(CtcCore.MASTERY.get(), List.copyOf(d));
    }

    // ================================================================== gaining XP

    /** The Overworld, the Nether and the creative world are home; everything else (End, planets) is off-world. */
    public static boolean offWorld(Level level) {
        var d = level.dimension();
        return d != Level.OVERWORLD && d != Level.NETHER && d != CreativeWorld.DIM;
    }

    /** 1 for stone and dirt, 2 for harder stone (deepslate, tuff, basalt, planet rock), 5 for ores. */
    public static int worth(BlockState state, float hardness) {
        if (state.is(Tags.Blocks.ORES)) return 5;
        return hardness >= 2.5f ? 2 : 1;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void mined(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        ItemStack tool = p.getMainHandItem();
        BlockState state = event.getState();
        if (!tool(tool) || !tool.isCorrectToolForDrops(state)) return;
        float hardness = state.getDestroySpeed(event.getLevel(), event.getPos());
        if (hardness <= 0.2f) return;   // grass, torches, crops: nothing to learn
        if (p.level().dimension() == CreativeWorld.DIM) return;
        int before = level(tool);
        int gain = worth(state, hardness);
        // blocks that come along (Quarry, veins, trees, abilities) teach a quarter as much
        if (GatherEvents.busy() && p.getRandom().nextInt(4) != 0) return;
        // 2.7.2 Overflow: +1 % Mastery XP per rank of "Wisdom" (the rest of a point rolls by chance)
        int wis = over(tool, Overflow.WISDOM);
        if (wis > 0) {
            float g = gain * (1 + 0.01f * wis);
            gain = (int) g + (p.getRandom().nextFloat() < g - (int) g ? 1 : 0);
        }
        if (offWorld(p.level())) {
            tool.set(CtcCore.MASTERY_FAR.get(), far(tool) + gain * 2);
            if (before >= FOCUS) addShards(tool, gain * 2);
        } else {
            int h = home(tool);
            if (h < HOME_CAP) tool.set(CtcCore.MASTERY_HOME.get(), Math.min(HOME_CAP, h + gain));
            else if (before >= FOCUS) addShards(tool, gain);   // 2.7.2: past level 5 home XP becomes Mastery Shards
        }
        int after = level(tool);
        if (after > before) levelUp(p, tool, after);
    }

    private static void levelUp(ServerPlayer p, ItemStack tool, int lvl) {
        if (lvl >= 5) tool.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);   // the tool starts to shimmer
        p.level().playSound(null, p.blockPosition(), lvl >= MAX ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.7f, 1.2f);
        Component name = tool.getHoverName().copy().withStyle(st -> st.withColor(COLORS[lvl]));
        p.sendSystemMessage(Component.translatable("ctccore.mastery.level_up", name, lvl).withStyle(ChatFormatting.GOLD));
        String extra = switch (lvl) {
            case 1 -> "ctccore.mastery.unlock.tree";
            case FAIL_SAFE -> "ctccore.mastery.unlock.fail_safe";
            case FOCUS -> "ctccore.mastery.unlock.focus";
            case 7 -> "ctccore.mastery.unlock.ability";
            case MAX -> "ctccore.mastery.unlock.capstone";
            default -> null;
        };
        if (extra != null) p.sendSystemMessage(Component.translatable(extra).withStyle(ChatFormatting.YELLOW));
    }

    // ================================================================== perks: mining speed

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void speed(PlayerEvent.BreakSpeed event) {
        Player p = event.getEntity();
        ItemStack tool = p.getMainHandItem();
        if (!tool(tool) || level(tool) <= 0) return;
        BlockState state = event.getState();
        float speed = event.getNewSpeed();
        int r;
        if ((r = perk(tool, Perk.EFFICIENT)) > 0) speed *= 1 + 0.10f * r;
        if ((r = over(tool, Overflow.SPEED)) > 0) speed *= 1 + 0.01f * r;   // 2.7.2 Overflow
        if (perk(tool, Perk.ALL_TERRAIN) > 0) {
            if (!p.onGround()) speed *= 5;
            if (p.isEyeInFluid(FluidTags.WATER)) {
                double sub = p.getAttributeValue(Attributes.SUBMERGED_MINING_SPEED);
                if (sub > 0 && sub < 1) speed /= (float) sub;
            }
        }
        if (perk(tool, Perk.NIGHT_SHIFT) > 0 && (p.level().isNight() || p.level().getMaxLocalRawBrightness(p.blockPosition()) <= 3)) speed *= 1.3f;
        if ((r = perk(tool, Perk.DEEP_MINER)) > 0 && (p.getY() < 0 || offWorld(p.level()))) speed *= 1 + 0.15f * r;
        if ((r = perk(tool, Perk.SOFT_TOUCH)) > 0) {
            if (state.is(BlockTags.SAND) || state.is(Tags.Blocks.GRAVELS) || state.is(BlockTags.DIRT) || soft(state)) speed = Math.max(speed, 1000f);
            else if (r >= 2 && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && event.getPosition().isPresent() && !state.is(Tags.Blocks.ORES)) {
                float h = state.getDestroySpeed(p.level(), event.getPosition().get());
                if (h > 1.5f && h <= 5f) speed *= h / 1.5f;   // deepslate, tuff, basalt, planet rock mine like stone
            }
        }
        event.setNewSpeed(speed);
    }

    static boolean soft(BlockState s) {
        String path = BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return path.contains("regolith") || path.endsWith("_sand") || path.contains("dust");
    }

    /** Long Reach: +1 block per rank. */
    @SubscribeEvent
    public static void attributes(ItemAttributeModifierEvent event) {
        ItemStack s = event.getItemStack();
        int r = perk(s, Perk.LONG_REACH);
        if (r > 0) event.addModifier(Attributes.BLOCK_INTERACTION_RANGE,
                new AttributeModifier(CtcCore.id("mastery_reach"), r, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
    }

    // ================================================================== perks: while mining

    @SubscribeEvent
    public static void broken(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        ItemStack tool = p.getMainHandItem();
        if (!tool(tool) || level(tool) <= 0) return;
        BlockPos pos = event.getPos();
        if (perk(tool, Perk.HEAT_SHIELD) > 0 && !flag(tool, "heat_off")) {
            int changed = 0;
            for (BlockPos q : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
                if (q.equals(pos)) continue;
                BlockState s = level.getBlockState(q);
                if (s.getBlock() instanceof LiquidBlock && s.getFluidState().is(FluidTags.LAVA)) {
                    level.setBlockAndUpdate(q, s.getFluidState().isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
                    changed++;
                }
            }
            if (changed > 0) {
                level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.2f);
                ChipEvents.effect(p, MobEffects.FIRE_RESISTANCE, 100, 0);
            }
        }
        if (level(tool) >= MAX && p.getRandom().nextInt(3) == 0)   // a mastered tool throws sparks
            level.sendParticles(ParticleTypes.WAX_OFF, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.2);
    }

    // ================================================================== 2.8.2 Prospector

    /** The ores Prospector can find, as nugget and ingot ids. */
    public enum ProspectOre {
        IRON("iron", "minecraft:iron_nugget", "minecraft:iron_ingot", 0xD8D8D8),
        COPPER("copper", "create:copper_nugget", "minecraft:copper_ingot", 0xE07A4A),
        ZINC("zinc", "create:zinc_nugget", "create:zinc_ingot", 0xB8D0C0),
        LEAD("lead", "createnuclear:lead_nugget", "createnuclear:lead_ingot", 0x8A8AB8),
        GOLD("gold", "minecraft:gold_nugget", "minecraft:gold_ingot", 0xFFD84A);

        public final String id, nugget, ingot;
        public final int color;

        ProspectOre(String id, String nugget, String ingot, int color) {
            this.id = id;
            this.nugget = nugget;
            this.ingot = ingot;
            this.color = color;
        }

        public static ProspectOre byId(String id) {
            for (ProspectOre o : values()) if (o.id.equals(id)) return o;
            return null;
        }

        public Item nuggetItem() {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(nugget));
        }

        public Item ingotItem() {
            return BuiltInRegistries.ITEM.get(ResourceLocation.parse(ingot));
        }
    }

    private static final ProspectOre[] HOME_ORES = { ProspectOre.IRON, ProspectOre.COPPER, ProspectOre.ZINC, ProspectOre.LEAD };
    private static final ProspectOre[] NETHER_ORES = { ProspectOre.GOLD };
    private static final ProspectOre[] FAR_ORES = ProspectOre.values();

    /** What Prospector finds in this world: the Overworld the four base ores, the Nether gold, the End and the planets all five. */
    public static ProspectOre[] prospectOres(Level level) {
        if (level.dimension() == Level.NETHER) return NETHER_ORES;
        return offWorld(level) ? FAR_ORES : HOME_ORES;
    }

    /** The ore picked in the Chip panel (null = Auto). */
    public static ProspectOre prospectChoice(ItemStack s) {
        for (String e : data(s)) if (e.startsWith("@ore:")) return ProspectOre.byId(e.substring(5));
        return null;
    }

    public static Component setProspect(ItemStack tool, int ordinal) {
        if (!tool(tool) || rank(tool, Perk.PROSPECTOR) <= 0) return null;
        List<String> d = new ArrayList<>(data(tool));
        d.removeIf(e -> e.startsWith("@ore:"));
        ProspectOre o = ordinal >= 0 && ordinal < ProspectOre.values().length ? ProspectOre.values()[ordinal] : null;
        if (o != null) d.add("@ore:" + o.id);
        write(tool, d);
        return Component.translatable("ctccore.prospect.set", o == null ? Component.translatable("ctccore.prospect.auto")
                : Component.translatable("ctccore.prospect.ore." + o.id)).withStyle(ChatFormatting.GOLD);
    }

    /** The plain rock Prospector works in: stone, deepslate, netherrack, end stone and the planets' stone. */
    static boolean plainRock(BlockState s) {
        if (s.is(Blocks.STONE) || s.is(Blocks.DEEPSLATE) || s.is(Blocks.NETHERRACK) || s.is(Blocks.END_STONE)) return true;
        var id = BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return id.getNamespace().equals("northstar") && (id.getPath().endsWith("_stone") && !id.getPath().contains("brick"));
    }

    /** Prospector: 1/2/3 % for a find in plain rock (not from Quarry or vein blocks, never with Silk Touch). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void prospect(BlockDropsEvent event) {
        ItemStack tool = event.getTool();
        int r = perk(tool, Perk.PROSPECTOR);
        if (r <= 0 || !(event.getBreaker() instanceof Player)) return;
        if (!plainRock(event.getState())) return;
        // 2.9: the extra blocks of a Quarry roll too, at 1/9 (3x3), 1/25 (5x5) or 1/49 (7x7) of the chance
        float chance = 0.01f * r;
        if (GatherEvents.busy()) {
            int side = 2 * GatherEvents.quarryRadius(tool) + 1;
            chance /= side * side;
        }
        var silk = event.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
        if (tool.getEnchantmentLevel(silk) > 0) return;
        ServerLevel level = event.getLevel();
        if (level.getRandom().nextFloat() >= chance) return;
        ProspectOre[] here = prospectOres(level);
        ProspectOre pick = prospectChoice(tool);
        if (pick == null || !java.util.Arrays.asList(here).contains(pick)) pick = here[level.getRandom().nextInt(here.length)];
        Item nug = pick.nuggetItem(), ing = pick.ingotItem();
        if (nug == Items.AIR) return;
        int tier = prospectorTier(tool);
        boolean ingot = ing != Items.AIR && level.getRandom().nextFloat() < PROSPECTOR_INGOT[tier];
        int count = ingot ? 1 : prospectorCount(tier, level.getRandom());
        BlockPos pos = event.getPos();
        event.getDrops().add(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(ingot ? ing : nug, count)));
        level.sendParticles(ingot ? ParticleTypes.WAX_ON : ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                ingot ? 10 : 4, 0.25, 0.25, 0.25, 0);
        if (ingot) level.playSound(null, pos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.5f);
        int found = tool.getOrDefault(CtcCore.PROSPECTOR_NUGGETS.get(), 0) + (ingot ? 9 : count);
        tool.set(CtcCore.PROSPECTOR_NUGGETS.get(), found);
        // 2.9.2: the game hands drop events a copy of the tool, so the count has to go on the one in the hand
        if (event.getBreaker() instanceof Player holder) {
            ItemStack held = holder.getMainHandItem();
            if (held != tool && ItemStack.isSameItem(held, tool)) held.set(CtcCore.PROSPECTOR_NUGGETS.get(), found);
        }
        int now = prospectorTier(tool);
        if (now > tier && event.getBreaker() instanceof ServerPlayer sp) {
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.2f);
            level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.15);
            sp.displayClientMessage(Component.literal("★ Prospector Tier " + ROMAN[now] + ": " + prospectorPerk(now))
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** Nuggets found (an ingot counts 9) to reach each Prospector tier (index = tier). */
    public static final int[] PROSPECTOR_TIERS = { 0, 0, 64, 192, 448, 960, 1_600, 2_600, 4_000, 6_000 };
    /** Chance that a find is a whole ingot instead of nuggets, per tier. */
    public static final float[] PROSPECTOR_INGOT = { 0, 0, 0, 0, 0, 0.05f, 0.10f, 0.15f, 0.25f, 0.40f };
    public static final String[] ROMAN = { "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX" };

    public static int prospectorTier(ItemStack tool) {
        int n = tool.getOrDefault(CtcCore.PROSPECTOR_NUGGETS.get(), 0), t = 1;
        while (t < 9 && n >= PROSPECTOR_TIERS[t + 1]) t++;
        return t;
    }

    /** Nuggets per find at each tier. */
    static int prospectorCount(int tier, net.minecraft.util.RandomSource r) {
        return switch (tier) {
            case 2 -> r.nextInt(4) == 0 ? 2 : 1;
            case 3 -> r.nextInt(2) == 0 ? 2 : 1;
            case 4 -> r.nextInt(4) == 0 ? 3 : 2;
            case 5 -> 2 + r.nextInt(2);
            case 6 -> 3;
            case 7 -> 3 + r.nextInt(2);
            case 8 -> 4;
            case 9 -> 4 + r.nextInt(2);
            default -> 1;
        };
    }

    /** What a tier gives, in words (tooltips, H and the level-up line). */
    public static String prospectorPerk(int tier) {
        return switch (tier) {
            case 2 -> "1 nugget, 25% for 2";
            case 3 -> "1 nugget, 50% for 2";
            case 4 -> "2 nuggets, 25% for 3";
            case 5 -> "2-3 nuggets, 5% for an ingot";
            case 6 -> "3 nuggets, 10% for an ingot";
            case 7 -> "3-4 nuggets, 15% for an ingot";
            case 8 -> "4 nuggets, 25% for an ingot";
            case 9 -> "4-5 nuggets, 40% for an ingot";
            default -> "1 nugget";
        };
    }

    /** Self Repair: the tool mends itself anywhere in the inventory (1 point every 2 s, rank 2 every 1 s). */
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (p.level().isClientSide || p.tickCount % 20 != 0) return;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isDamaged()) continue;
            int r = perk(s, Perk.SELF_REPAIR);
            if (r >= 2 || r == 1 && p.tickCount % 40 == 0) s.setDamageValue(Math.max(0, s.getDamageValue() - 1));
        }
    }

    /** Steady Hands: each point of wear has a 25 % (50 %) chance to be skipped. Called from ItemStackMixin. */
    public static int wear(ItemStack s, int amount, net.minecraft.util.RandomSource random) {
        int r = perk(s, Perk.STEADY), o = Math.min(50, over(s, Overflow.DURABILITY));   // 2.7.2: Overflow Durability -1 % per rank
        if (r <= 0 && o <= 0 || amount <= 0) return amount;
        float keep = (1 - 0.25f * r) * (1 - 0.01f * o);
        int out = 0;
        for (int i = 0; i < amount; i++) if (random.nextFloat() < keep) out++;
        return out;
    }

    // ================================================================== 2.7.2 Overflow: the endless tree after level 5

    /** Endless small upgrades bought with Mastery Shards (XP mined after level 5). Rank cost: 500 + 250 x rank. */
    public enum Overflow {
        SPEED("speed"), DURABILITY("durability"), FORTUNE("fortune"), WISDOM("wisdom");

        public final String id;

        Overflow(String id) {
            this.id = id;
        }
    }

    public static int shards(ItemStack s) {
        return s.getOrDefault(CtcCore.MASTERY_SHARDS.get(), 0);
    }

    static void addShards(ItemStack s, int n) {
        if (n > 0) s.set(CtcCore.MASTERY_SHARDS.get(), shards(s) + n);
    }

    public static int overRank(ItemStack s, Overflow o) {
        for (String e : data(s)) {
            if (e.startsWith("~" + o.id + ":")) {
                try {
                    return Integer.parseInt(e.substring(o.id.length() + 2));
                } catch (NumberFormatException ex) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /** Overflow rank that works (the tool must still be a Mastery tool). */
    public static int over(ItemStack s, Overflow o) {
        return tool(s) ? overRank(s, o) : 0;
    }

    /** All Overflow ranks together, shown as the star next to the level. */
    public static int stars(ItemStack s) {
        int n = 0;
        for (Overflow o : Overflow.values()) n += overRank(s, o);
        return n;
    }

    public static int overCost(int rank) {
        return 500 + 250 * rank;
    }

    public static Component buyOver(ItemStack tool, Overflow o) {
        if (!tool(tool) || o == null) return null;
        if (level(tool) < FOCUS) return Component.translatable("ctccore.mastery.locked", FOCUS).withStyle(ChatFormatting.RED);
        int r = overRank(tool, o);
        if (o == Overflow.DURABILITY && r >= 50) return null;
        if (o == Overflow.FORTUNE && r >= FORTUNE_MAX) return null;
        int cost = overCost(r);
        if (shards(tool) < cost) return Component.translatable("ctccore.mastery.no_shards", cost).withStyle(ChatFormatting.RED);
        tool.set(CtcCore.MASTERY_SHARDS.get(), shards(tool) - cost);
        List<String> d = new ArrayList<>(data(tool));
        d.removeIf(e -> e.startsWith("~" + o.id + ":"));
        d.add("~" + o.id + ":" + (r + 1));
        write(tool, d);
        return Component.translatable("ctccore.mastery.bought", Component.translatable("ctccore.overflow." + o.id), r + 1).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    /** 2.9.2 Fortune: +2 % per rank (up to 25 ranks = 50 %) that an ore's drop doubles, Fortune enchant included. */
    public static final int FORTUNE_MAX = 25;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fortune(BlockDropsEvent event) {
        int r = Math.min(FORTUNE_MAX, over(event.getTool(), Overflow.FORTUNE));
        if (r <= 0 || !event.getState().is(Tags.Blocks.ORES)) return;
        if (event.getLevel().getRandom().nextFloat() >= 0.02f * r) return;
        boolean any = false;
        for (ItemEntity d : event.getDrops()) {
            ItemStack s = d.getItem();
            if (s.is(Tags.Items.RAW_MATERIALS) || s.is(Tags.Items.GEMS) || s.is(Tags.Items.INGOTS) || s.is(Tags.Items.DUSTS)) {
                s.grow(s.getCount());
                any = true;
            }
        }
        if (any) {
            BlockPos pos = event.getPos();
            event.getLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        }
    }

    // ================================================================== Chip panel actions

    /** Buy one rank of a perk. */
    public static Component buy(ItemStack tool, Perk p) {
        if (!tool(tool) || p == null) return null;
        int lvl = level(tool), r = rank(tool, p);
        if (lvl < p.unlock) return Component.translatable("ctccore.mastery.locked", p.unlock).withStyle(ChatFormatting.RED);
        if (r >= p.max) return null;
        if (points(tool) <= 0) return Component.translatable("ctccore.mastery.no_points").withStyle(ChatFormatting.RED);
        if (p.group != null) for (Perk o : Perk.values())
            if (o != p && p.group.equals(o.group) && rank(tool, o) > 0)
                return Component.translatable("ctccore.mastery.choice_taken", Component.translatable("ctccore.perk." + o.id)).withStyle(ChatFormatting.RED);
        List<String> d = new ArrayList<>(data(tool));
        d.removeIf(e -> e.startsWith(p.id + ":"));
        d.add(p.id + ":" + (r + 1));
        write(tool, d);
        return Component.translatable("ctccore.mastery.bought", Component.translatable("ctccore.perk." + p.id), r + 1).withStyle(ChatFormatting.GREEN);
    }

    /** Take all points back for 10 levels of vanilla XP. Not while the capstone's extra slot is in use. */
    public static Component respec(ServerPlayer p, ItemStack tool) {
        if (!tool(tool) || spent(tool) == 0) return null;
        if (rank(tool, Perk.EXTRA_SOCKET) > 0 && ChipType.of(tool).size() > Gear.slots(tool) - 1
                || rank(tool, Perk.EXTRA_AMP) > 0 && Chips.amps(tool).size() > Gear.upgradeSlots(tool) - 1)
            return Component.translatable("ctccore.mastery.respec_slot").withStyle(ChatFormatting.RED);
        if (!p.isCreative()) {
            if (p.experienceLevel < 10) return Component.translatable("ctccore.mastery.respec_cost").withStyle(ChatFormatting.RED);
            p.giveExperienceLevels(-10);
        }
        List<String> d = new ArrayList<>(data(tool));
        d.removeIf(e -> !e.startsWith("!") && !e.startsWith("@") && !e.startsWith("~"));   // Overflow ranks stay
        write(tool, d);
        return Component.translatable("ctccore.mastery.respec_done").withStyle(ChatFormatting.GOLD);
    }

    public static Component toggle(ItemStack tool, String f) {
        if (!tool(tool)) return null;
        List<String> d = new ArrayList<>(data(tool));
        boolean off = !d.remove("!" + f);
        if (off) d.add("!" + f);
        write(tool, d);
        return Component.translatable("ctccore.mastery.flag." + f + (off ? ".on" : ".off")).withStyle(off ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
    }

    public static Component setFocus(ItemStack tool, int ordinal) {
        if (!tool(tool) || level(tool) < FOCUS) return null;
        List<String> d = new ArrayList<>(data(tool));
        d.removeIf(e -> e.startsWith("@focus:"));
        ChipType t = ordinal >= 0 && ordinal < ChipType.values().length ? ChipType.values()[ordinal] : null;
        if (t != null && (!t.leveled() || !ChipType.implanted(tool, t))) return null;
        if (t != null) d.add("@focus:" + t.id);
        write(tool, d);
        return t == null ? Component.translatable("ctccore.mastery.focus_none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("ctccore.mastery.focus_set", Component.translatable("item.ctccore." + t.id + "_chip")).withStyle(ChatFormatting.AQUA);
    }

    // ================================================================== active ability (key G)

    /** both = the key was held: the two worn gadgets together. */
    public record Ability(boolean both) implements CustomPacketPayload {
        public static final Type<Ability> TYPE = new Type<>(CtcCore.id("mastery_ability"));
        public static final StreamCodec<ByteBuf, Ability> CODEC = StreamCodec.composite(net.minecraft.network.codec.ByteBufCodecs.BOOL, Ability::both, Ability::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void handleAbility(Ability a, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            if (a.both()) dev.stentik.ctccore.sky.GadgetDuo.use(p);
            else ability(p);
        });
    }

    /** A charged battery (Energy Chip or titanium) cuts the cooldown by a quarter. */
    public static int cooldown(ItemStack tool, int base) {
        return Energy.charged(tool) ? base * 3 / 4 : base;
    }

    static void ability(ServerPlayer p) {
        ItemStack tool = p.getMainHandItem();
        boolean pick = perk(tool, Perk.PICKOBULUS) > 0, dig = perk(tool, Perk.EXCAVATOR) > 0;
        // 3.3: one key for all: the tool's ability, else the weapon's Phantom Cleave, else the worn gadget (sneaking: always the gadget)
        if (p.isShiftKeyDown() && dev.stentik.ctccore.sky.HighGadget.useWorn(p)) return;
        if (!pick && !dig) {
            if (CombatMastery.cleave(p) || dev.stentik.ctccore.sky.HighGadget.useWorn(p)) return;
            Momentum.text(p, Component.translatable("ctccore.mastery.no_ability").getString(), 0xAAAAAA);
            return;
        }
        var data = p.getPersistentData();
        long now = p.level().getGameTime(), ready = data.getLong("ctcAbilityReady");
        if (now < ready) {
            Momentum.text(p, Component.translatable("ctccore.mastery.cooldown", (ready - now + 19) / 20).getString(), 0xC0C0C0);
            return;
        }
        if (Chips22.broken(tool) && Chips22.sturdy(tool)) return;
        boolean done = pick ? pickobulus(p, tool) : MiningClone.spawn(p, tool);
        if (done) data.putLong("ctcAbilityReady", now + cooldown(tool, pick ? ABILITY_PICK_CD : ABILITY_DIG_CD));
    }

    /** Pickobulus: every natural ore within 4 blocks breaks at once (up to 40), with the tool's chips. */
    static boolean pickobulus(ServerPlayer p, ItemStack tool) {
        List<BlockPos> ores = new ArrayList<>();
        BlockPos c = p.blockPosition().above();
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-4, -4, -4), c.offset(4, 4, 4))) {
            if (q.distSqr(c) > 20.25) continue;
            BlockState s = p.level().getBlockState(q);
            if (s.is(Tags.Blocks.ORES) && p.level().getBlockEntity(q) == null && tool.isCorrectToolForDrops(s)) ores.add(q.immutable());
            if (ores.size() >= 40) break;
        }
        if (ores.isEmpty()) {
            Momentum.text(p, Component.translatable("ctccore.mastery.no_ores").getString(), 0xAAAAAA);
            return false;
        }
        GatherEvents.breakAs(p, tool, ores);
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.7f);
        if (p.level() instanceof ServerLevel s) s.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 40, 2.5, 2, 2.5, 0.05);
        return true;
    }
}
