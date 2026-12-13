package dangeralert;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSound;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.IMob;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Random;

@Mod(modid = "dangeralert", name = "Zunda Alert", version = "1.0", acceptableRemoteVersions = "*")
public class DangerAlert {
    private static final double RANGE = 32;
    private static final List<String> URGENT = Arrays.asList("creeper", "lava", "fall", "fire", "air", "hp");
    // Which textures exist for each mood, e.g. enemy3.png.
    private static final int[] ENEMY = {3, 4}, DANGER = {1, 2, 3, 4, 5}, HUNGRY = {1, 2, 4, 5, 6};

    private List<String> dangers = new ArrayList<String>();
    private List<String> enemies = new ArrayList<String>();
    private final Map<String, Long> lastSeen = new LinkedHashMap<String, Long>();
    private int ticks;
    private ISound current;
    private String speaking;
    private long voiceUntil;
    private String pose;
    private long poseUntil;
    private String line;
    private long lineStart;
    private long nextBlink;
    private final Random random = new Random();
    private final Map<String, Integer> variant = new HashMap<String, Integer>();
    private final Map<String, Long> moodShown = new HashMap<String, Long>();

    /** Distance from the bottom-right default, as a fraction of the screen. */
    double offsetX, offsetY;
    private Configuration config;
    private final KeyBinding moveKey = new KeyBinding("dangeralert.key.move", Keyboard.KEY_F9, "Zunda Alert");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        offsetX = position("offsetX").getDouble(0);
        offsetY = position("offsetY").getDouble(0);
        language = languageProperty().getString();
    }

    private Property position(String name) {
        return config.get(Configuration.CATEGORY_GENERAL, name, 0.0);
    }

    private Property languageProperty() {
        return config.get(Configuration.CATEGORY_GENERAL, "language", "auto", "auto, ko_KR, en_US, ja_JP or zh_CN");
    }

    void saveSettings() {
        languageProperty().set(language);
        position("offsetX").set(offsetX);
        position("offsetY").set(offsetY);
        config.save();
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        if (moveKey.isPressed()) Minecraft.getMinecraft().displayGuiScreen(new MoveScreen(this));
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!event.getSide().isClient()) return;
        ClientRegistry.registerKeyBinding(moveKey);
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityClientPlayerMP player = mc.thePlayer;
        if (event.phase != TickEvent.Phase.END) return;
        if (player == null || mc.theWorld == null || player.isDead || player.capabilities.isCreativeMode) {
            dangers.clear();
            enemies.clear();
            lastSeen.clear();
            line = null;
            poseUntil = 0;
            return;
        }
        if (++ticks % 5 != 0) return; // 4 times a second

        dangers = Sense.dangers(player.getHealth(), player.getMaxHealth(),
                player.getFoodStats().getFoodLevel(), player.getAir(),
                player.isBurning(), player.handleLavaMovement(), player.fallDistance);

        addGearWarnings(player);

        // Enemy name -> {count, nearest distance}
        Map<String, int[]> seen = new LinkedHashMap<String, int[]>();
        double aspect = (double) mc.displayWidth / mc.displayHeight;
        // Fair play: in multiplayer, report only the player's own state.
        boolean alone = mc.isSingleplayer() && !mc.getIntegratedServer().getPublic();
        List<?> entities = alone ? mc.theWorld.loadedEntityList : new ArrayList<Object>();
        for (Object o : entities) {
            Entity e = (Entity) o;
            if (!(e instanceof IMob) || e.isDead || ((EntityLivingBase) e).getHealth() <= 0) continue;
            double dist = player.getDistanceToEntity(e);
            if (dist > RANGE) continue;

            // A creeper about to explode is dangerous even behind the player.
            if (e instanceof EntityCreeper && ((EntityCreeper) e).getCreeperState() > 0 && dist < 8
                    && !dangers.contains("creeper")) {
                dangers.add("creeper");
            }

            // The client player's posY is already at eye height in 1.7.10.
            // shortcut: checks the mob's centre from the first-person camera only; test the bounding box if edge or third-person cases matter.
            if (e.isInvisible() || !Sense.onScreen(e.posX - player.posX, e.posY + e.height / 2 - player.posY,
                    e.posZ - player.posZ, player.rotationYaw, player.rotationPitch,
                    mc.gameSettings.fovSetting, aspect)
                    || !player.canEntityBeSeen(e)) continue;

            int[] info = seen.get(e.getCommandSenderName());
            if (info == null) seen.put(e.getCommandSenderName(), info = new int[] {0, (int) dist});
            info[0]++;
            info[1] = Math.min(info[1], (int) dist);
        }

        enemies = new ArrayList<String>();
        for (Map.Entry<String, int[]> entry : seen.entrySet()) {
            enemies.add(tr("hud.enemy", entry.getKey(), entry.getValue()[0], entry.getValue()[1]));
        }

        String voice = null;
        for (String d : dangers) {
            if (!report(player, d, EnumChatFormatting.RED + tr("chat.danger") + " " + warning(d))) continue;
            String kind = Sense.voiceFor(d);
            voice = Sense.moreUrgent(voice, kind);
        }
        for (String name : seen.keySet()) {
            if (report(player, name, EnumChatFormatting.YELLOW + tr("chat.enemy", name))) voice = Sense.moreUrgent(voice, "enemy");
        }
        if (voice != null) speak(mc, voice);
    }

    /** PvP helpers: only things the player could check in their own inventory. */
    private void addGearWarnings(EntityClientPlayerMP player) {
        for (ItemStack armor : player.inventory.armorInventory) addIfWornOut(armor);
        ItemStack held = player.getHeldItem();
        addIfWornOut(held);

        if (held != null && held.getItem() == Items.bow) {
            int arrows = 0;
            for (ItemStack s : player.inventory.mainInventory) {
                if (s != null && s.getItem() == Items.arrow) arrows += s.stackSize;
            }
            if (arrows <= 5) dangers.add("arrow");
        }

        for (Object o : player.getActivePotionEffects()) {
            PotionEffect effect = (PotionEffect) o;
            int id = effect.getPotionID();
            if (effect.getDuration() <= 200 // 10 seconds
                    && (id == Potion.moveSpeed.id || id == Potion.damageBoost.id || id == Potion.fireResistance.id
                    || id == Potion.regeneration.id || id == Potion.resistance.id)) {
                dangers.add("effect:" + StatCollector.translateToLocal(effect.getEffectName()));
            }
        }
    }

    private void addIfWornOut(ItemStack stack) {
        if (stack != null && stack.isItemStackDamageable()
                && Sense.wornOut(stack.getItemDamage(), stack.getMaxDamage())) {
            dangers.add("durability:" + stack.getDisplayName());
        }
    }

    /** Chat once when something appears; again only after it was gone for 5 seconds. */
    private boolean report(EntityClientPlayerMP player, String key, String message) {
        long now = System.currentTimeMillis();
        Long last = lastSeen.put(key, now);
        if (last != null && now - last <= 5000) return false;
        player.addChatMessage(new ChatComponentText(message));
        return true;
    }

    /** One line at a time; only a more urgent one may cut in. */
    private void speak(Minecraft mc, String voice) {
        long now = System.currentTimeMillis();
        // shortcut: lines arriving while one plays are dropped; queue them if missed lines matter.
        if (now < voiceUntil && (voice.equals(speaking) || !voice.equals(Sense.moreUrgent(speaking, voice)))) return;
        if (current != null) mc.getSoundHandler().stopSound(current);
        int number = 1 + random.nextInt(2);
        current = new Voice(new ResourceLocation("dangeralert", voice + number));
        line = tr("line." + voice + number);
        int length = Sense.voiceMillis(voice, number);
        pose = "hunger".equals(voice) ? "hungry" : URGENT.contains(voice) ? "danger" : "enemy";
        // Back to idle 40 ticks (2s) after the voice ends.
        poseUntil = now + length + 2000;
        lineStart = now;
        mc.getSoundHandler().playSound(current);
        speaking = voice;
        voiceUntil = now + length;
    }

    /** Full volume and no distance fading, so it stays audible while the player moves. */
    private static class Voice extends PositionedSound {
        Voice(ResourceLocation sound) {
            super(sound);
            field_147666_i = ISound.AttenuationType.NONE;
        }
    }

    /** Zundamon stands bottom-right; the pose follows what there is to report. */
    private void drawZundamon(Minecraft mc, RenderGameOverlayEvent event) {
        String mood = System.currentTimeMillis() < poseUntil ? pose : "idle";

        int h = event.resolution.getScaledHeight() * 4 / 5;
        int w = h * 270 / 412;
        mc.getTextureManager().bindTexture(new ResourceLocation("dangeralert", "textures/" + (mood.equals("idle") ? idleFrame() : mood + pick(mood)) + ".png"));
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        int screenW = event.resolution.getScaledWidth(), screenH = event.resolution.getScaledHeight();
        // By default the lower body stays off screen. Clamped so it can't get lost outside.
        int x = screenW - w + (int) Math.round(offsetX * screenW);
        int y = screenH - h * 11 / 20 + (int) Math.round(offsetY * screenH);
        x = Math.max(-w / 2, Math.min(x, screenW - w / 2));
        y = Math.max(0, Math.min(y, screenH - h / 10));
        if (mc.currentScreen instanceof MoveScreen) {
            // Drop the overshoot, so dragging back responds immediately.
            offsetX = (x - (screenW - w)) / (double) screenW;
            offsetY = (y - (screenH - h * 11 / 20)) / (double) screenH;
        }
        Gui.func_146110_a(x, y, 0, 0, w, h, w, h);
        drawLine(event, x + w / 2, y + h / 20);
    }

    /** Eyes shut for one tick (50ms) every 2 to 6 seconds. */
    private String idleFrame() {
        long now = System.currentTimeMillis();
        if (now >= nextBlink + 50) nextBlink = now + 2000 + random.nextInt(4000);
        return now >= nextBlink ? "idle_blink" : "idle";
    }

    private void drawLine(RenderGameOverlayEvent event, int centerX, int headY) {
        if (line == null) return;
        long age = System.currentTimeMillis() - lineStart;
        // Fades out together with the pose.
        long total = poseUntil - lineStart;
        if (age >= total) {
            line = null;
            return;
        }
        int screenW = event.resolution.getScaledWidth(), screenH = event.resolution.getScaledHeight();
        // Just above the head, which starts a little below the top of the sprite.
        int textH = Math.max(12, screenH / 20);
        Subtitle.of(line).draw(centerX, Math.max(textH, headY), textH,
                screenW, (int) (age / 60) + 1, Sense.alpha(age, total));
    }

    /** A texture number for the mood, re-rolled (never the same twice) after it has been gone for 5 seconds. */
    private int pick(String mood) {
        int[] numbers = mood.equals("enemy") ? ENEMY : mood.equals("danger") ? DANGER : HUNGRY;
        long now = System.currentTimeMillis();
        Long last = moodShown.put(mood, now);
        if (last == null || now - last > 5000) {
            Integer old = variant.get(mood);
            variant.put(mood, old == null ? random.nextInt(numbers.length)
                    : (old + 1 + random.nextInt(numbers.length - 1)) % numbers.length);
        }
        return numbers[variant.get(mood)];
    }

    static final String[] LANGUAGES = {"auto", "ko_KR", "en_US", "ja_JP", "zh_CN"};
    /** The mod's own language; "auto" follows the game. */
    static String language = "auto";
    private static final Map<String, Properties> TEXTS = new HashMap<String, Properties>();

    static String languageCode() {
        return language.equals("auto")
                ? Minecraft.getMinecraft().getLanguageManager().getCurrentLanguage().getLanguageCode() : language;
    }

    /** en_US is the fallback for languages the mod does not have. */
    static String tr(String key, Object... args) {
        String full = "dangeralert." + key;
        String text = texts(languageCode()).getProperty(full);
        if (text == null) text = texts("en_US").getProperty(full, full);
        return String.format(text, args);
    }

    // Read the files directly: the game only offers its own selected language.
    private static Properties texts(String code) {
        Properties p = TEXTS.get(code);
        if (p != null) return p;
        TEXTS.put(code, p = new Properties());
        InputStream in = DangerAlert.class.getResourceAsStream("/assets/dangeralert/lang/" + code + ".lang");
        if (in == null) return p;
        try {
            try {
                p.load(new InputStreamReader(in, "UTF-8"));
            } finally {
                in.close();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        return p;
    }

    private static String warning(String code) {
        String kind = Sense.voiceFor(code);
        return tr("warn." + kind, code.substring(Math.min(code.length(), kind.length() + 1)));
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT || mc.gameSettings.showDebugInfo) return;
        int y = 4;
        for (String d : dangers) {
            mc.fontRenderer.drawStringWithShadow(warning(d), 4, y, 0xFF5555);
            y += 10;
        }
        drawZundamon(mc, event);
        for (String e : enemies) {
            mc.fontRenderer.drawStringWithShadow(e, 4, y, 0xFFFF55);
            y += 10;
        }
    }
}
