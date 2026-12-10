package dev.alienshift.client;

import dev.alienshift.Config;
import dev.alienshift.form.ShiftForm;
import dev.alienshift.form.ShiftForms;
import dev.alienshift.server.ShiftServer;
import dev.alienshift.shift.ShiftColors;
import dev.alienshift.shift.ShiftPhase;
import dev.alienshift.shift.ShiftState;
import dev.alienshift.shift.ShiftTimings;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import dev.alienshift.shift.BurstProfile;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Screen flash layer and the device panel (form, timer, warning, recharge). */
public final class ShiftHud {
    private static final int PANEL_X = 6;
    private static final int PANEL_Y = 6;
    private static final int BAR_W = 90;

    /**
     * Local player's burst as seen from inside it: in first person the glow rises from the body at the
     * bottom of the screen; in any view the screen floods with colour after the burst.
     */
    public static void renderFlash(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) return;
        ShiftState s = ShiftServer.state(player);
        if (s.phase() == ShiftPhase.IDLE) return;
        ShiftTimings t = Config.timings();
        float partial = delta.getGameTimeDeltaPartialTick(false);
        int w = g.guiWidth(), h = g.guiHeight();
        g.flush();
        Matrix4f m = g.pose().last().pose();
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, -1, 0);

        boolean firstPerson = mc.options.getCameraType().isFirstPerson();
        float glow = ShiftFx.deviceGlow(s, t, partial);
        if (firstPerson && glow > 0) {
            // the device on the right wrist, just off the bottom-right of the view
            GlowRenderer.drawSpot(m, new Vector3f(w * 0.78f, h * 0.92f, 0), right, up, h * 0.22f, ShiftFx.deviceColor(s), glow);
        }

        BurstProfile.Frame f = ShiftFx.frame(s, t, partial);
        if (f == BurstProfile.Frame.NONE) return;
        int color = ShiftColors.burst(s);
        if (firstPerson) {
            GlowRenderer.drawFirstPersonBody(m, w, h, f, color);
        }
        if (f.fill() > 0.001f) {
            g.fill(0, 0, w, h, (Math.round(Math.min(1f, f.fill()) * 255) << 24) | color);
        }
    }

    public static void renderPanel(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui) return;
        ShiftState s = ShiftServer.state(player);
        boolean device = ShiftServer.hasDevice(player);
        if (!device && s.phase() == ShiftPhase.IDLE) return;

        ShiftTimings t = Config.timings();
        Font font = mc.font;
        ShiftForm selected = ShiftForms.byIndex(s.selected());
        ShiftForm active = ShiftServer.form(s).orElse(selected);

        int x = PANEL_X + 14;
        int y = PANEL_Y;
        boolean lit = ShiftFx.warningLit(s, t);
        int dial = switch (s.phase()) {
            case IDLE -> s.rechargeTicksLeft() > 0 ? ShiftColors.ALARM : ShiftColors.ENERGY;
            case TRANSFORMING -> ShiftColors.WHITE;
            case TRANSFORMED -> s.isWarning(t) ? (lit ? ShiftColors.ALARM : 0x3A3A3A) : active.color();
            case REVERTING -> s.timedOut() ? ShiftColors.ALARM : ShiftColors.ENERGY;
        };
        drawDial(g, PANEL_X, y, dial);

        switch (s.phase()) {
            case IDLE -> {
                if (s.rechargeTicksLeft() > 0) {
                    int sec = (s.rechargeTicksLeft() + 19) / 20;
                    g.drawString(font, Component.translatable("hud.alienshift.recharging", sec), x, y, ShiftColors.ALARM | 0xFF000000, true);
                    int total = Math.max(1, s.timedOut() ? t.rechargeTicks() : t.manualRechargeTicks());
                    bar(g, x, y + 11, 1f - (float) s.rechargeTicksLeft() / total, ShiftColors.ALARM);
                } else {
                    Component name = Component.literal("< ").append(selected.displayName()).append(" >");
                    g.drawString(font, name, x, y, selected.color() | 0xFF000000, true);
                    g.drawString(font, Component.translatable("hud.alienshift.ready"), x, y + 10, 0xFFAAAAAA, true);
                }
            }
            case TRANSFORMING -> {
                g.drawString(font, active.displayName(), x, y, active.color() | 0xFF000000, true);
                bar(g, x, y + 11, s.phaseTick() / (float) t.transformTicks(), ShiftColors.WHITE);
            }
            case TRANSFORMED -> {
                int sec = (s.formTicksLeft() + 19) / 20;
                Component line = active.displayName().copy().append("  " + sec / 60 + ":" + String.format("%02d", sec % 60));
                int color = s.isWarning(t) ? (lit ? ShiftColors.ALARM : ShiftColors.WHITE) : active.color();
                g.drawString(font, line, x, y, color | 0xFF000000, true);
                bar(g, x, y + 11, s.formTicksLeft() / (float) t.formDurationTicks(), color);
                if (active == ShiftForms.QUICKSHIFT) {
                    Component ability = s.abilityCooldown() > 0
                            ? Component.translatable("hud.alienshift.ability_cooldown", (s.abilityCooldown() + 19) / 20)
                            : Component.translatable("hud.alienshift.ability_ready");
                    g.drawString(font, ability, x, y + 17, s.abilityCooldown() > 0 ? 0xFF888888 : 0xFF000000 | active.color(), true);
                    Component ultimate = s.ultimateActive()
                            ? Component.translatable("hud.alienshift.ultimate_active", (s.ultimateTicks() + 19) / 20)
                            : s.ultimateCooldown() > 0
                            ? Component.translatable("hud.alienshift.ultimate_cooldown", (s.ultimateCooldown() + 19) / 20)
                            : Component.translatable("hud.alienshift.ultimate_ready");
                    int ultColor = s.ultimateActive() ? ((s.ultimateTicks() / 5) % 2 == 0 ? ShiftColors.WHITE : active.color())
                            : s.ultimateCooldown() > 0 ? 0x888888 : active.color();
                    g.drawString(font, ultimate, x, y + 27, 0xFF000000 | ultColor, true);
                }
            }
            case REVERTING -> g.drawString(font, active.displayName(), x, y, ShiftColors.ALARM | 0xFF000000, true);
        }
    }

    private static void drawDial(GuiGraphics g, int x, int y, int rgb) {
        g.fill(x, y + 1, x + 10, y + 9, 0xFF1A1A22);
        g.fill(x + 1, y, x + 9, y + 10, 0xFF1A1A22);
        g.fill(x + 2, y + 2, x + 8, y + 8, 0xFF000000 | rgb);
        g.fill(x + 4, y + 3, x + 6, y + 7, 0xFF1A1A22);
    }

    private static void bar(GuiGraphics g, int x, int y, float fraction, int rgb) {
        fraction = Math.max(0f, Math.min(1f, fraction));
        g.fill(x - 1, y - 1, x + BAR_W + 1, y + 4, 0xC0000000);
        g.fill(x, y, x + Math.round(BAR_W * fraction), y + 3, 0xFF000000 | rgb);
    }

    private ShiftHud() {}
}
