package dangeralert;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Draws a line with its own font: green text, white outline, typed out, then faded. */
final class Subtitle {
    private static final int PAD = 10;
    private static final Color GREEN = new Color(0x3F9B45);
    // Jua covers Korean and English; Japanese and Chinese need their own glyphs.
    private static final Font FONT = loadFont("subtitle"), JA = loadFont("ja"), ZH = loadFont("zh");
    private static final Map<String, Subtitle> CACHE = new HashMap<String, Subtitle>();

    private final ResourceLocation texture;
    private final int width, height;
    private final int[] ends; // ends[n] = pixel width showing the first n characters

    private static Font loadFont(String name) {
        InputStream in = Subtitle.class.getResourceAsStream("/assets/dangeralert/font/" + name + ".ttf");
        try {
            if (in != null) {
                try {
                    return Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(56f);
                } finally {
                    in.close();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new Font(Font.SANS_SERIF, Font.BOLD, 56);
    }

    static Subtitle of(String text) {
        Subtitle s = CACHE.get(text);
        if (s == null) CACHE.put(text, s = new Subtitle(text));
        return s;
    }

    private Subtitle(String text) {
        String language = DangerAlert.languageCode();
        Font font = language.startsWith("ja") ? JA : language.startsWith("zh") ? ZH : FONT;
        if (font.canDisplayUpTo(text) >= 0) font = new Font(Font.SANS_SERIF, Font.BOLD, 56);
        GlyphVector glyphs = font.createGlyphVector(new FontRenderContext(null, true, true), text);
        ends = new int[text.length() + 1];
        for (int i = 1; i <= text.length(); i++) {
            ends[i] = PAD + (int) Math.ceil(glyphs.getGlyphPosition(i).getX());
        }
        width = ends[text.length()] + PAD;
        ends[text.length()] = width;
        height = 80;

        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Shape outline = glyphs.getOutline(PAD, 60);
        g.setStroke(new BasicStroke(12, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(Color.WHITE);
        g.draw(outline);
        g.setColor(GREEN);
        g.fill(outline);
        g.dispose();

        texture = Minecraft.getMinecraft().getTextureManager()
                .getDynamicTextureLocation("dangeralert_subtitle", new DynamicTexture(image));
    }

    /** centerX/bottom are in GUI pixels; the line is pushed left if it would leave the screen. */
    void draw(int centerX, int bottom, int textHeight, int screenWidth, int chars, float alpha) {
        if (chars <= 0 || alpha <= 0) return;
        // Long lines shrink to fit the screen.
        textHeight = Math.min(textHeight, (screenWidth - 4) * height / width);
        int w = width * textHeight / height;
        int shown = ends[Math.min(chars, ends.length - 1)];
        int x = Math.max(2, Math.min(centerX - w / 2, screenWidth - w - 2));

        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glColor4f(1, 1, 1, alpha);
        // Cropping the finished line from the right is what makes it look typed.
        Gui.func_146110_a(x, bottom - textHeight, 0, 0, shown * textHeight / height, textHeight, w, textHeight);
        GL11.glColor4f(1, 1, 1, 1);
    }
}
