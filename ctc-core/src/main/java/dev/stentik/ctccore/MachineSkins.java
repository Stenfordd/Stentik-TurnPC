package dev.stentik.ctccore;

import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

/** 3.7 the looks of the big machines. 64 blocks open one for everybody on the server and for every machine; each machine then wears what it likes. */
public final class MachineSkins {
    public static final int NEED = 64, BUTTON = 9000;

    public enum Skin {
        BRASS(null), CALCITE(() -> Items.CALCITE), DEEPSLATE(() -> Items.POLISHED_DEEPSLATE), VERDIGRIS(() -> Items.OXIDIZED_COPPER), ROYAL(() -> Items.POLISHED_BLACKSTONE),
        AMETHYST(() -> Items.AMETHYST_BLOCK), OCEAN(() -> Items.PRISMARINE), BRICKWORKS(() -> Items.BRICKS), DARK_OAK(() -> Items.DARK_OAK_PLANKS), CRIMSON(() -> Items.NETHER_BRICKS),
        /** 3.8 only for the Grand Cog, which is weathered as it is built. */
        POLISHED(null);

        /** The block that opens it, null = always there. */
        public final Supplier<Item> price;

        Skin(Supplier<Item> price) {
            this.price = price;
        }

        /** Its folder in textures/machine/skin, empty for the first one. */
        public String folder() {
            return this == BRASS ? "" : name().toLowerCase(java.util.Locale.ROOT);
        }

        public Component title() {
            return Component.translatable("ctccore.skin." + name().toLowerCase(java.util.Locale.ROOT));
        }

        public static Skin of(int i) {
            return i < 0 || i >= values().length ? BRASS : values()[i];
        }
    }

    /** A machine that can wear them. */
    public interface Skinned {
        int skin();

        void skin(int i);

        default boolean wears(Skin s) {
            return s != Skin.POLISHED;
        }
    }

    /** How many blocks were given for each. */
    static final class Store extends SavedData {
        final int[] paid = new int[Skin.values().length];

        static Store of(MinecraftServer s) {
            return s.overworld().getDataStorage().computeIfAbsent(new Factory<>(Store::new, Store::load), "ctc_machine_skins");
        }

        static Store load(CompoundTag t, HolderLookup.Provider p) {
            Store s = new Store();
            for (Skin k : Skin.values()) s.paid[k.ordinal()] = t.getInt(k.name());   // by name, so new ones can come in between
            return s;
        }

        @Override
        public CompoundTag save(CompoundTag t, HolderLookup.Provider p) {
            for (Skin k : Skin.values()) t.putInt(k.name(), paid[k.ordinal()]);
            return t;
        }
    }

    private MachineSkins() {
    }

    /** For a menu: what was paid, sent to the screen by itself. */
    static ContainerData track(Player p) {
        if (!(p instanceof ServerPlayer sp)) return new SimpleContainerData(Skin.values().length);
        Store store = Store.of(sp.server);
        return new ContainerData() {
            @Override
            public int get(int i) {
                return store.paid[i];
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return store.paid.length;
            }
        };
    }

    public static boolean open(ContainerData paid, Skin s) {
        return s.price == null || paid.get(s.ordinal()) >= NEED;
    }

    /** A click in the Skins tab: wear it, or give blocks for it. */
    static boolean button(Player p, Skinned machine, int id) {
        int i = id - BUTTON;
        if (i < 0 || i >= Skin.values().length || !(p instanceof ServerPlayer sp)) return false;
        Skin s = Skin.values()[i];
        if (!machine.wears(s)) return false;
        Store store = Store.of(sp.server);
        if (s.price != null && store.paid[i] < NEED) {
            int left = p.getAbilities().instabuild ? 0 : NEED - store.paid[i], before = left;
            for (int k = 0; k < p.getInventory().getContainerSize() && left > 0; k++) {
                ItemStack in = p.getInventory().getItem(k);
                if (!in.is(s.price.get())) continue;
                int n = Math.min(left, in.getCount());
                in.shrink(n);
                left -= n;
            }
            if (left == before && left > 0) return false;
            store.paid[i] = NEED - left;
            store.setDirty();
            p.level().playSound(null, p.blockPosition(), SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
            if (left > 0) return true;
            p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.7f, 1.4f);
            sp.server.getPlayerList().broadcastSystemMessage(Component.translatable("ctccore.skin.unlocked", p.getDisplayName(), s.title().copy().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.YELLOW), false);
        }
        machine.skin(i);
        return true;
    }
}
