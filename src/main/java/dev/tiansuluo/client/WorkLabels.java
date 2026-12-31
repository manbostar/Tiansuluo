package dev.tiansuluo.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Keep translated labels inside their columns without changing the button hitboxes. */
final class WorkLabels {
    private WorkLabels() {}

    static void draw(GuiGraphics g, Font font, int x, int y, int width, Component text, int color) {
        int actual = font.width(text);
        if (actual <= width) {
            g.drawString(font, text, x, y, color, false);
            return;
        }
        float scale = (float) width / actual;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y + (1 - scale) * font.lineHeight * .5f, 0);
        pose.scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, false);
        pose.popPose();
    }
}
