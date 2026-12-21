package dev.stentik.ctccore.drive;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.serialization.MapCodec;

import dev.stentik.ctccore.CtcCore;
import dev.stentik.ctccore.Materials;
import dev.stentik.ctccore.Routes;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 3.1 Dimensional Drive: put it on a Create Aeronautics ship. Right-click picks the destination, sneak + right-click arms
 * it. Once the ship is high enough it jumps to the planet with everything and everybody on board.
 */
public class DriveBlock extends BaseEntityBlock {
    public static final MapCodec<DriveBlock> CODEC = simpleCodec(DriveBlock::new);
    static final boolean SABLE = ModList.get().isLoaded("sable");

    public static final DeferredBlock<DriveBlock> DRIVE = CtcCore.BLOCKS.register("dimensional_drive",
            () -> new DriveBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4f, 12f).sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 12 : 0)));
    public static final DeferredItem<BlockItem> ITEM = CtcCore.ITEMS.register("dimensional_drive",
            () -> new BlockItem(DRIVE.get(), new Item.Properties().rarity(Rarity.RARE)));
    public static final Supplier<BlockEntityType<BE>> TYPE = CtcCore.BLOCK_ENTITIES.register("dimensional_drive",
            () -> BlockEntityType.Builder.of(BE::new, DRIVE.get()).build(null));

    public static void init() {
        Materials.ALL.add(ITEM);
    }

    public DriveBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(BlockStateProperties.LIT);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.ctccore.dimensional_drive.desc").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BE(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || !SABLE ? null : createTickerHelper(type, TYPE.get(), BE::tick);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof BE be) || !(player instanceof ServerPlayer p)) return InteractionResult.PASS;
        if (p.isShiftKeyDown()) {
            if (be.armed) {
                be.arm(false);
                say(p, "ctccore.drive.off", ChatFormatting.YELLOW);
            } else {
                Component no = be.problem();
                if (no != null) p.displayClientMessage(no, true);
                else {
                    be.arm(true);
                    int need = Destinations.altitude(level.dimension());
                    p.displayClientMessage((need == Integer.MIN_VALUE ? Component.translatable("ctccore.drive.armed_now", Destinations.name(be.to))
                            : Component.translatable("ctccore.drive.armed", Destinations.name(be.to), need)).withStyle(ChatFormatting.GREEN), true);
                }
            }
        } else {
            be.arm(false);
            be.to = Destinations.next(be.to, level.dimension());
            be.setChanged();
            Component line = Component.translatable("ctccore.drive.picked", Destinations.name(be.to));
            if (!Destinations.open(p.server, be.to)) line = line.copy().append(" ").append(Component.translatable("ctccore.drive.locked").withStyle(ChatFormatting.RED));
            p.displayClientMessage(line, true);
        }
        level.playSound(null, pos, be.armed ? SoundEvents.BEACON_ACTIVATE : SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.2f);
        return InteractionResult.CONSUME;
    }

    private static void say(ServerPlayer p, String key, ChatFormatting color) {
        p.displayClientMessage(Component.translatable(key).withStyle(color), true);
    }

    public static class BE extends BlockEntity {
        ResourceKey<Level> to = Destinations.ORBIT;
        boolean armed;
        private int wait;

        public BE(BlockPos pos, BlockState state) {
            super(TYPE.get(), pos, state);
        }

        void arm(boolean on) {
            armed = on;
            wait = 0;
            setChanged();
            if (level != null && getBlockState().getValue(BlockStateProperties.LIT) != on)
                level.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, on), 3);
        }

        /** Why the Drive can't be armed, or null. */
        Component problem() {
            ServerLevel l = (ServerLevel) level;
            if (!SABLE) return red("ctccore.drive.no_ship");
            var ship = Ships.at(l, worldPosition);
            if (ship == null) return red("ctccore.drive.no_ship");
            if (!Destinations.ALL.contains(l.dimension())) return red("ctccore.drive.not_here");
            if (to == l.dimension()) return red("ctccore.drive.already");
            if (l.getServer().getLevel(to) == null) return red("ctccore.drive.missing");
            if (!Destinations.open(l.getServer(), to)) return Component.literal(Routes.missing(to.location())).withStyle(ChatFormatting.RED);
            if (Ships.connected(ship)) return red("ctccore.drive.connected");
            if (Destinations.needsNavigator(to)) {
                Block nav = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("northstar", "interplanetary_navigator"));
                if (!Ships.has(ship, nav)) return red("ctccore.drive.navigator");
            }
            return null;
        }

        private static Component red(String key) {
            return Component.translatable(key).withStyle(ChatFormatting.RED);
        }

        static void tick(Level level, BlockPos pos, BlockState state, BE be) {
            if (!be.armed || level.getGameTime() % 10 != 0) return;
            var ship = Ships.at((ServerLevel) level, pos);
            if (ship == null) {
                be.arm(false);
                return;
            }
            List<ServerPlayer> crew = Ships.crew(ship);
            if (crew.isEmpty()) return;   // never jumps without anybody on board
            int need = Destinations.altitude(level.dimension());
            double y = Ships.altitude(ship);
            if (y < need) {
                for (ServerPlayer p : crew)
                    p.displayClientMessage(Component.translatable("ctccore.drive.climb", Destinations.name(be.to), (int) y, need).withStyle(ChatFormatting.AQUA), true);
                be.wait = 0;
                return;
            }
            int left = 3 - be.wait++ / 2;
            if (left > 0) {
                for (ServerPlayer p : crew) {
                    p.displayClientMessage(Component.translatable("ctccore.drive.count", Destinations.name(be.to), left).withStyle(ChatFormatting.GOLD), true);
                    if (be.wait % 2 == 1) p.playNotifySound(SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 1f, 1f + (3 - left) * 0.2f);
                }
                return;
            }
            Component no = be.problem();
            ServerLevel to = level.getServer().getLevel(be.to);
            be.arm(false);   // saved with the ship: it arrives switched off
            if (no != null) {
                for (ServerPlayer p : crew) p.displayClientMessage(no, false);
                return;
            }
            ResourceKey<Level> dim = be.to;
            Ships.later(() -> {
                if (ship.isRemoved()) return;
                boolean ok = Ships.transfer(ship, to) != null;
                for (ServerPlayer p : crew) {
                    if (ok) {
                        p.displayClientMessage(Component.translatable("ctccore.drive.arrived", Destinations.name(dim)).withStyle(ChatFormatting.GREEN), true);
                        p.playNotifySound(SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.4f, 1.3f);
                    } else p.displayClientMessage(red("ctccore.drive.failed"), false);
                }
            });
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.saveAdditional(tag, lookup);
            tag.putString("to", to.location().toString());
            tag.putBoolean("armed", armed);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
            super.loadAdditional(tag, lookup);
            to = Destinations.byName(tag.getString("to"));
            armed = tag.getBoolean("armed");
        }
    }

    @EventBusSubscriber(modid = CtcCore.MODID, bus = EventBusSubscriber.Bus.GAME)
    static final class Events {
        @SubscribeEvent
        static void tick(ServerTickEvent.Post event) {
            if (SABLE) Ships.tick(event.getServer());
        }

        @SubscribeEvent
        static void stopped(ServerStoppedEvent event) {
            if (SABLE) Ships.clear();
        }

        /** /ctcship backups, /ctcship restore name: bring a ship back from before a jump (op). */
        @SubscribeEvent
        static void commands(RegisterCommandsEvent event) {
            if (!SABLE) return;
            event.getDispatcher().register(Commands.literal("ctcship").requires(c -> c.hasPermission(2))
                    .then(Commands.literal("backups").executes(c -> {
                        List<String> all = Ships.backups(c.getSource().getServer());
                        c.getSource().sendSuccess(() -> Component.literal(all.isEmpty() ? "No ship backups yet." : String.join("\n", all)), false);
                        return all.size();
                    }))
                    .then(Commands.literal("restore").then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(Ships.backups(c.getSource().getServer()), b))
                            .executes(c -> {
                                boolean ok = Ships.restore(c.getSource().getLevel(), com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name"), c.getSource().getPosition());
                                if (ok) c.getSource().sendSuccess(() -> Component.literal("The ship is back, high above you."), true);
                                else c.getSource().sendFailure(Component.literal("That backup could not be restored."));
                                return ok ? 1 : 0;
                            }))));
        }
    }
}
