package dev.stentik.ctccore;

/** 3.8 the shaft of the Grand Cog without a word of Create in it: how much SU there is and how much the Cog takes. */
public interface CogShaft {
    /** All the network makes, in SU. */
    double made();

    /** What everything else on it uses. */
    double others();

    boolean over();

    float rpm();

    void take(double su);
}
