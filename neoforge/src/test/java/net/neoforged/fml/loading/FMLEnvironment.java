package net.neoforged.fml.loading;
// Only the offline placement regression uses this loader shim.
public final class FMLEnvironment {
    public static boolean isProduction() { return false; }
    public static net.neoforged.api.distmarker.Dist getDist() { return net.neoforged.api.distmarker.Dist.DEDICATED_SERVER; }
}
