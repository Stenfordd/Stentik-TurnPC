package dev.stentik.ctccore;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

/** 3.3: parts for the Seismic Drill, made with the Seismic Cores of the minibosses. Two of them fit into one drill. */
public enum DrillModule {
    PLATING("drill_plating", "Drill Plating", "The drill takes a third less damage."),
    SHOCK("shock_coil", "Shock Coil", "Every 6 seconds it shocks and slows up to 4 mobs next to the drill."),
    REPAIR("repair_arm", "Repair Arm", "Repairs the drill by 1% every 5 seconds during the defence."),
    SPLITTER("core_splitter", "Core Splitter", "A quarter more ore in the Supply Crate.");

    public static final int SLOTS = 2;
    private static final Map<DrillModule, DeferredItem<Item>> ITEMS = new EnumMap<>(DrillModule.class);
    public static DeferredItem<Item> CORE;
    public final String id, label, text;

    DrillModule(String id, String label, String text) {
        this.id = id;
        this.label = label;
        this.text = text;
    }

    static void init() {
        CORE = item("seismic_core", Rarity.RARE, 64, "From the bonus enemy after the drill's third wave. Made into parts for the Seismic Drill.", null);
        for (DrillModule m : values()) ITEMS.put(m, item(m.id, Rarity.UNCOMMON, 16, m.text, "Right-click a Seismic Drill to put it in (2 fit). Sneak + right-click with an empty hand takes them out."));
    }

    private static DeferredItem<Item> item(String id, Rarity rarity, int stack, String text, String more) {
        DeferredItem<Item> i = CtcCore.ITEMS.register(id, () -> new Item(new Item.Properties().rarity(rarity).stacksTo(stack)) {
            @Override
            public void appendHoverText(ItemStack s, TooltipContext ctx, List<Component> lines, TooltipFlag f) {
                lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
                if (more != null) lines.add(Component.literal(more).withStyle(ChatFormatting.DARK_GRAY));
            }
        });
        Materials.ALL.add(i);
        return i;
    }

    public Item item() {
        return ITEMS.get(this).get();
    }

    static DrillModule of(ItemStack s) {
        for (DrillModule m : values()) if (s.is(m.item())) return m;
        return null;
    }

    static DrillModule byName(String n) {
        for (DrillModule m : values()) if (m.name().equals(n)) return m;
        return null;
    }
}
