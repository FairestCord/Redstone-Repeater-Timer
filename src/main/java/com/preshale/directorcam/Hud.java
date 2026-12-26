package com.preshale.directorcam;

import com.preshale.directorcam.replay.Editor;
import com.preshale.directorcam.replay.Recorder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

/** Recording light and the editor's timeline bar. Hidden with F1 like the rest of the HUD. */
public final class Hud {
    private Hud() {}

    public static String clock(double seconds) {
        int m = (int) (seconds / 60);
        double s = seconds - m * 60;
        return String.format(Locale.ROOT, "%d:%05.2f", m, s);
    }

    public static void render(GuiGraphics g, float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (Recorder.isRecording()) {
            boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
            g.fill(6, 6, 14, 14, blink ? 0xFFFF2020 : 0xFF801010);
            g.drawString(mc.font, "REC " + clock(Recorder.ticks() / 20.0), 18, 6, 0xFFFF5050);
        }
        if (Editor.isOpen()) drawTimeline(g, mc, partial);
    }

    private static void drawTimeline(GuiGraphics g, Minecraft mc, float partial) {
        int w = g.guiWidth();
        int barW = Math.min(420, w - 40);
        int x0 = (w - barW) / 2, y0 = 8;
        double len = Math.max(0.05, Editor.lengthSeconds());
        double t = Editor.seconds(partial);

        g.fill(x0 - 4, y0 - 4, x0 + barW + 4, y0 + 26, 0xA0000000);
        g.fill(x0, y0, x0 + barW, y0 + 6, 0xFF404048);
        int px = x0 + (int) (barW * Math.min(1, t / len));
        g.fill(x0, y0, px, y0 + 6, 0xFFE0A020);

        if (Editor.track() != null) {
            for (Editor.CamEvent e : Editor.track().events) {
                int ex = x0 + (int) (barW * Math.min(1, e.time / len));
                int c = switch (e.type) {
                    case "shot" -> 0xFFFFE060;
                    case "move" -> 0xFF40E0FF;
                    case "crash" -> 0xFFFF4040;
                    default -> 0xFFFFFFFF;
                };
                g.fill(ex, y0 - 2, ex + 1, y0 + 8, c);
            }
        }
        g.fill(px - 1, y0 - 3, px + 1, y0 + 9, 0xFFFFFFFF);

        String state = Editor.isPlaying() ? "Playing" : "Paused";
        String cam = Editor.track() != null && Editor.track().cameraTrack ? "Camera track ON" : "Free camera";
        g.drawString(mc.font, clock(t) + " / " + clock(len) + "   " + state + " " + Editor.fmtSpeed() + "   " + cam,
                x0, y0 + 12, 0xFFFFFFFF);
    }
}
