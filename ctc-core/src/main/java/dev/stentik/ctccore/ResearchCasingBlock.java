package dev.stentik.ctccore;

/** The walls of the Research Station; every one of them passes power and items on to it. */
public class ResearchCasingBlock extends Machines.Part {
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty FORMED = Machines.FORMED;

    public ResearchCasingBlock(Properties properties) {
        super(properties);
    }
}
