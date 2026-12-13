package dangeralert;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.Arrays;

/** Drag anywhere to move Zundamon; the normal overlay behind this screen is the preview. */
final class MoveScreen extends GuiScreen {
    private final DangerAlert mod;
    private int lastX, lastY;

    MoveScreen(DangerAlert mod) {
        this.mod = mod;
    }

    private static final String[] NAMES = {"Auto", "한국어", "English", "日本語", "简体中文"};

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        buttonList.add(new GuiButton(0, width / 2 - 75, 34, 150, 20, label()));
    }

    private static String label() {
        int i = Math.max(0, Arrays.asList(DangerAlert.LANGUAGES).indexOf(DangerAlert.language));
        return "Language: " + NAMES[i];
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        int i = Arrays.asList(DangerAlert.LANGUAGES).indexOf(DangerAlert.language);
        DangerAlert.language = DangerAlert.LANGUAGES[(i + 1) % DangerAlert.LANGUAGES.length];
        button.displayString = label();
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        super.mouseClicked(x, y, button);
        lastX = x;
        lastY = y;
        if (button == 1) mod.offsetX = mod.offsetY = 0;
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        if (button != 0) return;
        mod.offsetX += (x - lastX) / (double) width;
        mod.offsetY += (y - lastY) / (double) height;
        lastX = x;
        lastY = y;
    }

    @Override
    public void drawScreen(int x, int y, float partial) {
        drawCenteredString(fontRendererObj, DangerAlert.tr("move.help"), width / 2, 20, 0xFFFFFF);
        super.drawScreen(x, y, partial);
    }

    @Override
    public void onGuiClosed() {
        mod.saveSettings();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
