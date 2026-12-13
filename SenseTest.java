import dangeralert.Sense;

public class SenseTest {
    public static void main(String[] args) {
        // yaw 0 looks toward +Z
        check(see(0, 0, 10, 0, 0), "ahead");
        check(!see(0, 0, -10, 0, 0), "behind");
        check(!see(20, 0, 10, 0, 0), "far to the side");
        check(see(10, 0, 10, 0, 0), "inside wide horizontal view");
        check(!see(0, 10, 10, 0, 0), "above the view");
        check(see(-10, 0, 0, 90, 0), "yaw 90 looks toward -X");
        check(see(0, -10, 0.1, 0, 90), "pitch 90 looks down");
        check(Sense.dangers(20, 20, 20, 300, false, false, 0).isEmpty(), "safe");
        check(Sense.dangers(6, 20, 6, 0, true, true, 10).size() == 5, "everything");
        check(!Sense.wornOut(0, 100), "new item");
        check(Sense.wornOut(90, 100), "10% left");
        check(!Sense.wornOut(89, 100), "11% left");
        for (String d : Sense.dangers(6, 20, 6, 0, false, true, 10)) check(Sense.voiceFor(d) != null, d);
        check("effect".equals(Sense.voiceFor("effect:Speed")), "argument stripped");
        check("lava".equals(Sense.moreUrgent("hp", "lava")), "lava beats hp");
        check("hunger".equals(Sense.moreUrgent(null, "hunger")), "null loses");
        java.util.Set<Object> keys = null;
        for (String lang : "en_US ko_KR ja_JP zh_CN".split(" ")) {
            java.util.Properties p = new java.util.Properties();
            try (java.io.Reader r = new java.io.InputStreamReader(new java.io.FileInputStream(
                    "src/main/resources/assets/dangeralert/lang/" + lang + ".lang"), "UTF-8")) {
                p.load(r);
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
            if (keys == null) keys = p.keySet();
            check(p.size() == 37 && p.keySet().equals(keys), lang);
        }
        check(Sense.alpha(0, 3000) == 1 && Sense.alpha(2750, 3000) == 0.5f && Sense.alpha(3000, 3000) == 0, "fade");
        System.out.println("OK");
    }

    static boolean see(double x, double y, double z, float yaw, float pitch) {
        return Sense.onScreen(x, y, z, yaw, pitch, 70, 16.0 / 9);
    }

    static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }
}
