package dangeralert;

import java.util.ArrayList;
import java.util.List;

/** Minecraft-free judgement logic, so it can be tested without the game. */
public final class Sense {
    /**
     * Is the offset (dx,dy,dz) from the eye inside the screen?
     * yaw/pitch are Minecraft degrees; fov is the vertical field of view.
     */
    public static boolean onScreen(double dx, double dy, double dz,
                                   float yaw, float pitch, float fov, double aspect) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        // Rotate the offset into camera space.
        double side = dx * Math.cos(y) + dz * Math.sin(y);
        double flat = -dx * Math.sin(y) + dz * Math.cos(y);
        double forward = flat * Math.cos(p) - dy * Math.sin(p);
        double up = flat * Math.sin(p) + dy * Math.cos(p);
        double tan = Math.tan(Math.toRadians(fov) / 2);
        return forward > 0 && Math.abs(up) <= forward * tan && Math.abs(side) <= forward * tan * aspect;
    }

    // Sound names, most urgent first.
    private static final String[] VOICES = {
            "creeper", "lava", "fall", "fire", "air", "hp", "enemy", "arrow", "durability", "effect", "hunger",
    };

    // Length in ms of sound files <name>1 and <name>2; update when a voice file changes.
    private static final String[][] LENGTHS = {
            {"enemy", "1026", "1222"},
            {"creeper", "3759", "2955"},
            {"hp", "2246", "2353"},
            {"lava", "2352", "3432"},
            {"fire", "1132", "878"},
            {"air", "2037", "1640"},
            {"fall", "1151", "2100"},
            {"hunger", "1459", "2584"},
            {"durability", "1761", "1802"},
            {"arrow", "1283", "1295"},
            {"effect", "1381", "1971"},
    };

    public static int voiceMillis(String voice, int number) {
        for (String[] v : LENGTHS) {
            if (v[0].equals(voice)) return Integer.parseInt(v[number]);
        }
        return 0;
    }

    /** 1 while the subtitle is up, falling to 0 over the last half second. */
    public static float alpha(long age, long total) {
        return Math.max(0, Math.min(1, (total - age) / 500f));
    }

    /** A warning is its sound name, optionally followed by ":argument". */
    public static String voiceFor(String warning) {
        int colon = warning.indexOf(':');
        return colon < 0 ? warning : warning.substring(0, colon);
    }

    /** Whichever of two sound names ranks higher; null loses to anything. */
    public static String moreUrgent(String a, String b) {
        for (String v : VOICES) {
            if (v.equals(a) || v.equals(b)) return v;
        }
        return null;
    }

    /** 10% or less durability left. */
    public static boolean wornOut(int damage, int maxDamage) {
        return maxDamage > 0 && maxDamage - damage <= maxDamage / 10;
    }

    public static List<String> dangers(float health, float maxHealth, int food, int air,
                                       boolean burning, boolean inLava, float fallDistance) {
        List<String> out = new ArrayList<String>();
        if (health <= maxHealth * 0.3f) out.add("hp");
        if (inLava) out.add("lava");
        else if (burning) out.add("fire");
        if (air < 80) out.add("air");
        if (fallDistance > 4) out.add("fall");
        if (food <= 6) out.add("hunger");
        return out;
    }
}
