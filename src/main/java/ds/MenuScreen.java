package ds;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private int x, y;

    public MenuScreen() { super(Component.literal("Donut Stream")); }

    @Override
    protected void init() {
        x = width / 2 - 150;
        y = Math.max(4, height / 2 - 115);
        field(48, "Twitch", Mod.cfg.twitch, v -> Mod.cfg.twitch = v);
        field(72, "YouTube", Mod.cfg.youtube, v -> Mod.cfg.youtube = v);
        field(96, "Chat-Befehl", Mod.cfg.keyword, v -> Mod.cfg.keyword = v);
        field(120, "Animation ab", Mod.cfg.minPay, v -> Mod.cfg.minPay = v);
        button(10, 146, 135, "Spiel: " + Mod.MODES[Mod.mode], () -> { Mod.mode = (Mod.mode + 1) % 3; Mod.running = false; });
        button(155, 146, 135, "Ank\u00fcndigen: " + (Mod.cfg.announce ? "An" : "Aus"), () -> Mod.cfg.announce = !Mod.cfg.announce);
        button(10, 170, 135, "\u25b6 Start", () -> { if (!Mod.cfg.keyword.isBlank() || Mod.mode == 2) Mod.start(); });
        button(155, 170, 135, "\u25a0 Stopp / Ziehen", Mod::stop);
        button(155, 194, 135, "Profit zur\u00fccksetzen", () -> { Mod.in = 0; Mod.out = 0; });
    }

    private void field(int dy, String label, String value, Consumer<String> set) {
        EditBox box = new EditBox(font, x + 100, y + dy, 190, 18, Component.literal(label));
        box.setMaxLength(40);
        box.setValue(value);
        box.setResponder(set);
        addRenderableWidget(box);
    }

    private void button(int dx, int dy, int w, String label, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> { action.run(); rebuildWidgets(); })
                .bounds(x + dx, y + dy, w, 20).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractBackground(g, mx, my, a);
        g.fill(x, y, x + 300, y + 232, 0xF0141019);
        g.fill(x, y, x + 300, y + 3, 0xFFFF6FB5);
        g.fill(x, y + 24, x + 300, y + 25, 0x60FF6FB5);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float a) {
        super.extractRenderState(g, mx, my, a);
        g.centeredText(font, "\u2726 DONUT STREAM \u2726", x + 150, y + 11, 0xFFFF6FB5);
        g.text(font, "Profit: $" + Mod.format(Mod.in - Mod.out), x + 10, y + 32, Mod.in >= Mod.out ? 0xFF6CFF8E : 0xFFFF6C6C, true);
        g.text(font, "+" + Mod.format(Mod.in) + "  -" + Mod.format(Mod.out), x + 170, y + 32, 0xFFAAAAAA, true);
        String[] labels = {"Twitch", "YouTube", "Chat-Befehl", "Animation ab"};
        for (int i = 0; i < labels.length; i++) g.text(font, labels[i], x + 10, y + 53 + i * 24, 0xFFFFFFFF, true);
        g.text(font, Mod.running ? "L\u00e4uft..." : "Gestoppt", x + 10, y + 200, 0xFFFFD166, true);
        String info = !Mod.winner.isEmpty() ? "Gewinner: " + Mod.winner : "Teilnehmer: " + Mod.players.size();
        g.text(font, info, x + 10, y + 216, 0xFFFFFFFF, true);
    }

    @Override
    public void removed() { Mod.save(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
