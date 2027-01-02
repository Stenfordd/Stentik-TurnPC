package dev.stentik.ctccore;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public class ClientSetup {
    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static class ModBus {
        @SubscribeEvent
        public static void screens(RegisterMenuScreensEvent event) {
            event.register(CtcCore.STATION_MENU.get(), StationScreen::new);
            event.register(Foundry.MENU.get(), dev.stentik.ctccore.client.FoundryScreen::new);
            event.register(Bay.MENU.get(), dev.stentik.ctccore.client.BayScreen::new);
            event.register(GrandCog.MENU.get(), dev.stentik.ctccore.client.CogScreen::new);
            event.register(CtcCore.CHIP_TOOL_MENU.get(), dev.stentik.ctccore.client.ChipToolScreen::new);
        }

        @SubscribeEvent
        public static void layers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(dev.stentik.ctccore.client.VoidHeraldRenderer.LAYER, dev.stentik.ctccore.client.VoidHeraldModel::createBodyLayer);
            event.registerLayerDefinition(dev.stentik.ctccore.client.PowerLayers.JETPACK, dev.stentik.ctccore.client.PowerLayers::jetpackLayer);
            for (String tier : dev.stentik.ctccore.client.ArmorModels.TIERS)
                for (int layer = 1; layer <= 2; layer++) {
                    final int l = layer;
                    event.registerLayerDefinition(dev.stentik.ctccore.client.ArmorModels.layer(tier, l), () -> dev.stentik.ctccore.client.ArmorModels.create(tier, l));
                }
        }

        /** 2.3.4: glowing charged titanium and the jetpack on the back (a worn backpack hides while the jetpack shows). */
        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
        @SuppressWarnings({ "unchecked", "rawtypes" })
        public static void playerLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
            for (var skin : event.getSkins()) {
                var r = event.getSkin(skin);
                if (!(r instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr)) continue;
                try {
                    var f = net.minecraft.client.renderer.entity.LivingEntityRenderer.class.getDeclaredField("layers");
                    f.setAccessible(true);
                    var layers = (java.util.List) f.get(pr);
                    for (int i = 0; i < layers.size(); i++)
                        if (layers.get(i).getClass().getName().startsWith("net.p3pp3rf1y.sophisticatedbackpacks"))
                            layers.set(i, new dev.stentik.ctccore.client.PowerLayers.HiddenUnderJetpack(pr, (net.minecraft.client.renderer.entity.layers.RenderLayer) layers.get(i)));
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
                pr.addLayer(new dev.stentik.ctccore.client.PowerLayers(pr, event.getEntityModels()));
            }
        }

        /** 2.3.4: a thin blue energy bar above the durability bar on anything that holds FE. */
        /** 3.2: the fluid in a Spout Flask has its own colour. */
        @SubscribeEvent
        public static void flaskColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
            event.register(new net.neoforged.neoforge.client.model.DynamicFluidContainerModel.Colors(), Materials.SPOUT_FLASK.get());
        }

        @SubscribeEvent
        public static void decorations(net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent event) {
            net.neoforged.neoforge.client.IItemDecorator bar = (g, font, stack, x, y) -> {
                int cap = Energy.capacity(stack);
                if (cap <= 0) return false;
                int w = Math.round(13f * Energy.stored(stack) / cap);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(x + 2, y + 11, x + 15, y + 13, 0xFF000000);
                if (w > 0) g.fill(x + 2, y + 11, x + 2 + w, y + 12, 0xFF3AB8FF);
                g.pose().popPose();
                return true;
            };
            for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                var probe = new net.minecraft.world.item.ItemStack(item);
                if (Gear.of(probe) != Gear.NONE || Energy.titanium(probe) || Energy.tungstenArmor(probe)) event.register(item, bar);
            }
        }

        @SubscribeEvent
        public static void renderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(CtcCore.VOID_HERALD.get(), dev.stentik.ctccore.client.GeoMobRenderer::herald);
            dev.stentik.ctccore.client.HeraldRenderers.register(event);
            for (var en : GeoMobs.TYPES.entrySet()) {
                CtcGeoMob.Kind kind = en.getKey();
                event.registerEntityRenderer(en.getValue().get(), ctx -> dev.stentik.ctccore.client.GeoMobRenderer.mob(ctx, kind));
            }
            event.registerBlockEntityRenderer(Foundry.BE.get(), dev.stentik.ctccore.client.FoundryRenderer::new);
            event.registerBlockEntityRenderer(CtcCore.STATION_BE.get(), dev.stentik.ctccore.client.StationRenderer::new);
            event.registerBlockEntityRenderer(Bay.BE.get(), dev.stentik.ctccore.client.BayRenderer::new);
            event.registerBlockEntityRenderer(GrandCog.BE.get(), dev.stentik.ctccore.client.CogRenderer::new);
            event.registerBlockEntityRenderer(Seismic.CORE_BE.get(), dev.stentik.ctccore.client.AnomalyBeamRenderer::new);
            event.registerBlockEntityRenderer(dev.stentik.ctccore.sky.SkyItems.SKY_BEACON_BE.get(), dev.stentik.ctccore.client.SkyBeaconRenderer::new);
            event.registerBlockEntityRenderer(Seismic.TROPHY_BE.get(), dev.stentik.ctccore.client.TrophyRenderer::new);
            event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.FURNACE, dev.stentik.ctccore.client.PowerFurnaceRenderer::new);
            event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.SMOKER, dev.stentik.ctccore.client.PowerFurnaceRenderer::new);
            event.registerBlockEntityRenderer(net.minecraft.world.level.block.entity.BlockEntityType.BLAST_FURNACE, dev.stentik.ctccore.client.PowerFurnaceRenderer::new);
            event.registerEntityRenderer(CtcCore.THROWN_AXE.get(), dev.stentik.ctccore.client.AxeRenderer::new);
            if (Seismic.CREATE) drillRenderer(event);
        }

        /** Phase 3: the drill's GeckoLib model (kept apart: the drill is a Create block). */
        private static void drillRenderer(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(CreateMachines.DRILL_BE.get(), dev.stentik.ctccore.client.DrillRenderer::new);
            event.registerEntityRenderer(CreateMachines.BORE_HEAD.get(), dev.stentik.ctccore.client.BoreHeadRenderer::new);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.stentik.ctccore.client.BoreGhost::world);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(dev.stentik.ctccore.client.BoreGhost::left);
        }

        private static final java.util.Map<String, net.minecraft.client.model.HumanoidModel<?>> ARMOR_MODELS = new java.util.HashMap<>();

        /** 2.0: steel, titanium, tungsten and VoidSteel armor render with their 3D parts (client/ArmorModels). */
        @SubscribeEvent
        public static void extensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            for (String tier : dev.stentik.ctccore.client.ArmorModels.TIERS) {
                var items = Armors.SETS.get(tier);
                if (items == null || (Armors.GEO && Armors.GEO_SETS.contains(tier))) continue;   // 2.8: GeckoLib draws these
                event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                    @Override
                    public net.minecraft.client.model.HumanoidModel<?> getHumanoidArmorModel(net.minecraft.world.entity.LivingEntity entity,
                            net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.EquipmentSlot slot,
                            net.minecraft.client.model.HumanoidModel<?> original) {
                        int layer = slot == net.minecraft.world.entity.EquipmentSlot.LEGS ? 2 : 1;
                        return ARMOR_MODELS.computeIfAbsent(tier + layer, k -> new net.minecraft.client.model.HumanoidModel<>(
                                net.minecraft.client.Minecraft.getInstance().getEntityModels().bakeLayer(dev.stentik.ctccore.client.ArmorModels.layer(tier, layer))));
                    }
                }, items[0].get(), items[1].get(), items[2].get(), items[3].get());
            }
        }

        /** 2.9: the drill and trophy parts (drawn by their block entity renderers). */
        @SubscribeEvent
        public static void models(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
            for (String id : dev.stentik.ctccore.client.Parts.all()) event.register(dev.stentik.ctccore.client.Parts.loc(id));
        }

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                // 2.3.4: charged gear can show another model ("ctccore:charged" in item model overrides)
                net.minecraft.client.renderer.item.ItemProperties.registerGeneric(CtcCore.id("charged"),
                        (stack, level, entity, seed) -> Energy.charged(stack) ? 1.0f : 0.0f);
                // 2.7: a mastered tool (Tool Mastery 10) can show another model ("ctccore:mastery" 1.0 = level 10)
                net.minecraft.client.renderer.item.ItemProperties.registerGeneric(CtcCore.id("mastery"),
                        (stack, level, entity, seed) -> Mastery.level(stack) / (float) Mastery.MAX);
                // 2.9: the Rift Trophy's icon by place ("ctccore:place" 0.0 wilds ... 0.5 end)
                net.minecraft.client.renderer.item.ItemProperties.register(Seismic.TROPHY.get(), CtcCore.id("place"),
                        (stack, level, entity, seed) -> java.util.List.of(dev.stentik.ctccore.client.Parts.PLACES).indexOf(
                                stack.getOrDefault(RiftTrophy.PLACE.get(), "wilds")) / 10.0f);
                // 3.2: the Astral Key in the making
                if (ModList.get().isLoaded("create")) net.minecraft.client.renderer.item.ItemProperties.register(CreateMachines.INCOMPLETE_KEY.get(), CtcCore.id("parts"),
                        (stack, level, entity, seed) -> CreateMachines.keyParts(stack));
                if (ModList.get().isLoaded("create")) net.minecraft.client.renderer.item.ItemProperties.register(CreateMachines.INCOMPLETE_BORE.get(), CtcCore.id("parts"),
                        (stack, level, entity, seed) -> CreateMachines.keyParts(stack));
                for (var bow : new net.minecraft.world.item.Item[] { Ranged.TITANIUM_BOW.get(), Ranged.VOIDSTEEL_BOW.get() }) {
                    net.minecraft.client.renderer.item.ItemProperties.register(bow, net.minecraft.resources.ResourceLocation.withDefaultNamespace("pull"),
                            (stack, level, entity, seed) -> entity == null || entity.getUseItem() != stack ? 0.0f
                                    : (stack.getUseDuration(entity) - entity.getUseItemRemainingTicks()) / 20.0f
                                            * (bow == Ranged.TITANIUM_BOW.get() ? Ranged.TitaniumBow.SPEED : 1.0f));
                    net.minecraft.client.renderer.item.ItemProperties.register(bow, net.minecraft.resources.ResourceLocation.withDefaultNamespace("pulling"),
                            (stack, level, entity, seed) -> entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0f : 0.0f);
                }
            });
            // Ponder comes with Create; without it the pack still works, just without the scenes
            if (ModList.get().isLoaded("ponder")) event.enqueueWork(dev.stentik.ctccore.ponder.CtcPonderPlugin::register);
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
    public static class GameBus {
        /** 2.8.2: the compact view, one line of short badges; broken gear always says so in full. */
        private static void compact(ItemStack st, List<Component> lines) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
            net.minecraft.network.chat.MutableComponent b = Component.empty();
            String shape = switch (id) {
                case "ctccore:steel_pickaxe", "ctccore:steel_shovel" -> "1x2";
                case "ctccore:steel_axe" -> "Fells 2";
                case "ctccore:tungsten_pickaxe" -> "Drill";
                default -> null;
            };
            if (shape != null) badge(b, shape + (Chips22.digToggle(st) ? (GatherEvents.off(st) ? " OFF" : " ON") : ""),
                    Chips22.digToggle(st) && GatherEvents.off(st) ? ChatFormatting.RED : ChatFormatting.GOLD);
            boolean gathering = false;
            for (ChipType t : ChipType.of(st)) if (t.switchable(Gear.of(st))) gathering = true;
            if (gathering) badge(b, GatherEvents.off(st) ? "Gathering OFF" : "Gathering ON", GatherEvents.off(st) ? ChatFormatting.RED : ChatFormatting.GREEN);
            String bonus = Armors.bonusKey(st);
            if (bonus != null) badge(b, "Set: " + Component.translatable(bonus).getString(), ChatFormatting.GOLD);
            if (VoidsteelGear.hasBuiltins(st)) badge(b, "Voidsteel", ChatFormatting.LIGHT_PURPLE);
            if (!b.getSiblings().isEmpty()) lines.add(b);
            if (Energy.capacity(st) > 0) lines.add(Energy.line(st));
            if ((st.is(Chips22.STEEL) || st.is(Chips22.STURDY)) && Chips22.broken(st))
                lines.add(Component.translatable(st.is(Chips22.STEEL) ? "ctccore.gear.steel_broken" : "ctccore.gear.sturdy_broken").withStyle(ChatFormatting.RED));
        }

        private static void badge(net.minecraft.network.chat.MutableComponent b, String text, ChatFormatting color) {
            if (!b.getSiblings().isEmpty()) b.append(Component.literal("  \u00B7  ").withStyle(ChatFormatting.DARK_GRAY));
            b.append(Component.literal(text).withStyle(color));
        }

        /** Gear shows its chips and what they do in it. */
        /** 2.2: what the special gear does (steel set, tungsten, voidsteel, named weapons). */
        private static void gearInfo(ItemStack st, List<Component> lines) {
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
            String key = switch (id) {
                case "ctccore:steel_pickaxe", "ctccore:steel_shovel" -> "dig2";
                case "ctccore:steel_axe" -> "chop2";
                case "ctccore:tungsten_pickaxe" -> "drill";
                case "ctc:steel_saber" -> "saber";
                case "ctc:voidsteel_sword" -> "abyssal";
                case "ctc:witherite_cleaver" -> "cleaver";
                case "ctc:martian_glaive" -> "glaive";
                case "ctccore:titanium_bow" -> "titanium_bow";
                case "ctccore:voidsteel_bow" -> "voidsteel_bow";
                default -> id.startsWith("ctccore:voidsteel_") && (st.is(net.minecraft.tags.ItemTags.PICKAXES) || st.is(net.minecraft.tags.ItemTags.AXES)
                        || st.is(net.minecraft.tags.ItemTags.SHOVELS) || st.is(net.minecraft.tags.ItemTags.HOES)) ? "reach" : null;
            };
            if (key != null) lines.add(Component.translatable("ctccore.gear." + key).withStyle(ChatFormatting.GOLD));
            if (Glow.glowingMetal(st)) lines.add(Component.translatable("ctccore.gear.glow").withStyle(ChatFormatting.YELLOW));
            if (id.equals("ctccore:electric_hopper")) lines.add(Component.translatable("ctccore.electric_hopper.tip").withStyle(ChatFormatting.GOLD));
            if (id.equals("ctccore:floodlight")) lines.add(Component.translatable("ctccore.floodlight.tip").withStyle(ChatFormatting.GOLD));
            if (id.equals("ctccore:power_chip")) lines.add(Component.translatable("ctccore.power_chip.tip").withStyle(ChatFormatting.GOLD));
            if (Energy.capacity(st) > 0) {
                lines.add(Energy.line(st));
                if (Energy.powerArmor(st))
                {
                    lines.add(Component.translatable("ctccore.gear.power_armor").withStyle(ChatFormatting.AQUA));
                    lines.add(Component.translatable(Energy.tungstenArmor(st) ? "ctccore.gear.power_armor_set2" : "ctccore.gear.power_armor_set").withStyle(ChatFormatting.AQUA));
                }
                else if (id.equals("ctc:titanium_blade")) lines.add(Component.translatable("ctccore.gear.titanium_blade").withStyle(ChatFormatting.AQUA));
                else if (Gear.of(st) == Gear.TOOL) lines.add(Component.translatable("ctccore.gear.overclock").withStyle(ChatFormatting.AQUA));
                else if (Gear.of(st) == Gear.WEAPON) lines.add(Component.translatable("ctccore.gear.charged_weapon").withStyle(ChatFormatting.AQUA));
            }
            if (Chips22.digToggle(st)) lines.add(GatherEvents.off(st)
                    ? Component.translatable("ctccore.gear.dig_off").withStyle(ChatFormatting.RED)
                    : Component.translatable("ctccore.gear.dig_on").withStyle(ChatFormatting.GREEN));
            if (st.is(Chips22.STEEL)) {
                if (st.getItem() instanceof net.minecraft.world.item.ArmorItem) lines.add(Component.translatable("ctccore.gear.steel_set").withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("ctccore.gear.steel").withStyle(ChatFormatting.GRAY));
                lines.add(Chips22.broken(st) ? Component.translatable("ctccore.gear.steel_broken").withStyle(ChatFormatting.RED)
                        : Component.translatable("ctccore.gear.steel_repair").withStyle(ChatFormatting.DARK_GRAY));
            } else if (st.is(Chips22.STURDY)) {
                lines.add(Component.translatable("ctccore.gear.sturdy").withStyle(ChatFormatting.GRAY));
                lines.add(Chips22.broken(st) ? Component.translatable("ctccore.gear.sturdy_broken").withStyle(ChatFormatting.RED)
                        : Component.translatable("ctccore.gear.sturdy_repair").withStyle(ChatFormatting.DARK_GRAY));
            }
        }

        @SubscribeEvent
        public static void tooltip(ItemTooltipEvent event) {
            int socket = Materials.socketTier(event.getItemStack());
            if (socket > 0) {   // 3.6
                event.getToolTip().add(Component.translatable("ctccore.socket.tip." + socket).withStyle(ChatFormatting.AQUA));
                event.getToolTip().add(Component.translatable("ctccore.socket.how", String.format(java.util.Locale.ROOT, "%,d", ResearchStationBlockEntity.SOCKET_ENERGY[socket])).withStyle(ChatFormatting.GRAY));
            }
            if (LeadLining.is(event.getItemStack())) event.getToolTip().add(Component.translatable("item.ctccore.lead_lining.desc").withStyle(ChatFormatting.GRAY));
            if (LeadLining.lined(event.getItemStack()) && !event.getToolTip().isEmpty())   // 2.9.2, in both tooltip modes
                event.getToolTip().add(1, Component.translatable("ctccore.lead_lined").withStyle(s -> s.withColor(0x8A8AB8)));
            List<ChipType> chips = ChipType.of(event.getItemStack());
            String path = VoidsteelGear.path(event.getItemStack());
            if (Gear.of(event.getItemStack()) != Gear.NONE && !dev.stentik.ctccore.client.CompactTips.detailed()) {
                compact(event.getItemStack(), event.getToolTip());   // 2.8.2: badges; the chips are an icon row (CompactTips)
                return;
            }
            gearInfo(event.getItemStack(), event.getToolTip());
            if (path.startsWith("cracked_voidsteel_")) {
                event.getToolTip().add(Component.translatable("ctccore.cracked.tip").withStyle(ChatFormatting.GRAY));
                event.getToolTip().add(Component.translatable("ctccore.cracked.needs." + path.substring(18)).withStyle(ChatFormatting.DARK_PURPLE));
            }
            if (VoidsteelGear.hasBuiltins(event.getItemStack())) {
                event.getToolTip().add(Component.translatable("ctccore.builtin." + path).withStyle(ChatFormatting.LIGHT_PURPLE));
                event.getToolTip().add(VoidsteelGear.modeLine(event.getItemStack()));
            }
            Gear gear = Gear.of(event.getItemStack());
            if (gear == Gear.NONE) return;
            List<Component> lines = event.getToolTip();
            Voidforge.tooltip(event.getItemStack(), lines);
            boolean gathering = false;
            for (ChipType t : ChipType.of(event.getItemStack())) if (t.switchable(gear)) gathering = true;
            if (gathering) lines.add(GatherEvents.off(event.getItemStack())
                    ? Component.translatable("ctccore.chips.off").withStyle(ChatFormatting.RED)
                    : Component.translatable("ctccore.chips.on").withStyle(ChatFormatting.GREEN));
            String bonus = Armors.bonusKey(event.getItemStack());
            if (bonus != null) lines.add(Component.translatable("ctccore.armor.set", Component.translatable(bonus)).withStyle(ChatFormatting.GOLD));
            ItemStack st = event.getItemStack();
            // compact chip block: a header with the free slots, then each chip with its level and, under it, what it does here
            lines.add(Component.translatable("ctccore.chips", chips.size(), Gear.slots(st)).withStyle(ChatFormatting.DARK_AQUA)
                    .append(Component.literal("  \u00B7  ").withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.translatable("ctccore.upgrades", Chips.amps(st).size(), Gear.upgradeSlots(st)).withStyle(ChatFormatting.DARK_AQUA)));
            for (ChipType chip : chips) {   // 2.8.2: switched-off chips are listed too, marked (off)
                boolean on = ChipType.has(st, chip);
                int lv = on ? Chips.level(st, chip) : Chips.rawLevel(st, chip);
                String lvl = chip.leveled() ? " " + Chips.ROMAN[Math.max(0, Math.min(lv, Chips.ROMAN.length - 1))] : "";
                lines.add(Component.literal(" \u25C6 ").withStyle(s -> s.withColor(chip.color))
                        .append(Component.translatable("ctccore.chipname." + chip.id).append(lvl).withStyle(s -> s.withColor(chip.color).withBold(true)))
                        .append(on ? Component.empty() : Component.literal("  (off)").withStyle(ChatFormatting.RED)));
                lines.add(Component.literal("    ").append(Component.translatable(Chips.effectKey(chip, st))).withStyle(ChatFormatting.GRAY));
                String extra = Chips.extraKey(chip, st);
                if (extra != null) lines.add(Component.literal("    ").append(Component.translatable(extra)).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
