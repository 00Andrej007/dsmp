package ds;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class Mod implements ClientModInitializer {
    public static class Config {
        public String twitch = "", youtube = "", keyword = "!join", minPay = "10K";
        public boolean announce = true;
    }
    static Config cfg = new Config();
    static final String[] MODES = {"Giveaway", "Schnellster", "Zahl raten"};
    static int mode = 0;
    static boolean running = false;
    static final Set<String> players = new LinkedHashSet<>();
    static String winner = "", target = "", popup = "";
    static long popupUntil = 0;
    static double in = 0, out = 0;

    static final Pattern GOT = Pattern.compile("^\\+?([A-Za-z0-9_.]{3,17}) paid you \\$([\\d.,]+)([KMB]?)", Pattern.CASE_INSENSITIVE);
    static final Pattern SENT = Pattern.compile("^You paid ([A-Za-z0-9_.]{3,17}) \\$([\\d.,]+)([KMB]?)", Pattern.CASE_INSENSITIVE);
    static final Pattern CHAT = Pattern.compile("^(?:\\S+ )*?\\+?([A-Za-z0-9_.]{3,17})\\s*[:\u00bb]\\s*(.+)$");

    static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("donutstream.json"); }

    static void save() {
        try { Files.writeString(file(), new Gson().toJson(cfg)); } catch (Exception e) { e.printStackTrace(); }
    }

    @Override
    public void onInitializeClient() {
        try {
            if (Files.exists(file())) cfg = new Gson().fromJson(Files.readString(file()), Config.class);
        } catch (Exception e) { e.printStackTrace(); }

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("donutstream", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.donutstream.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_BACKSLASH, cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) if (mc.gui.screen() == null) mc.gui.setScreen(new MenuScreen());
        });

        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> { if (!overlay) line(msg.getString()); });
        ClientReceiveMessageEvents.CHAT.register((msg, signed, sender, params, time) -> {
            if (sender != null) chat(sender.name(), signed != null ? signed.signedContent() : msg.getString());
            else line(msg.getString());
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("donutstream", "popup"), (g, delta) -> {
            if (System.currentTimeMillis() > popupUntil) return;
            var font = Minecraft.getInstance().font;
            int w = Math.max(180, font.width(popup) + 30), x = (g.guiWidth() - w) / 2;
            g.fill(x, 20, x + w, 54, 0xE0141019);
            g.fill(x, 20, x + w, 22, 0xFFFF6FB5);
            g.centeredText(font, popup, x + w / 2, 34, 0xFFFFFFFF);
        });
    }

    static void show(String text) { popup = text; popupUntil = System.currentTimeMillis() + 5000; }

    static double money(String number, String unit) {
        try {
            double v = Double.parseDouble(number.replace(",", ""));
            return v * switch (unit.toUpperCase()) { case "K" -> 1e3; case "M" -> 1e6; case "B" -> 1e9; default -> 1; };
        } catch (NumberFormatException e) { return 0; }
    }

    static double minPay() {
        String s = cfg.minPay.trim();
        if (s.isEmpty()) return 0;
        String last = s.substring(s.length() - 1).toUpperCase();
        return "KMB".contains(last) ? money(s.substring(0, s.length() - 1), last) : money(s, "");
    }

    static String format(double v) {
        double a = Math.abs(v);
        if (a >= 1e9) return String.format("%.2fB", v / 1e9);
        if (a >= 1e6) return String.format("%.2fM", v / 1e6);
        if (a >= 1e3) return String.format("%.1fK", v / 1e3);
        return String.format("%.0f", v);
    }

    static void line(String raw) {
        String s = raw.replaceAll("\u00a7.", "").trim();
        Matcher m = GOT.matcher(s);
        if (m.find()) {
            double v = money(m.group(2), m.group(3));
            in += v;
            if (v >= minPay()) show("\u2b50 " + m.group(1) + " zahlt dir $" + format(v) + " \u2b50");
            return;
        }
        m = SENT.matcher(s);
        if (m.find()) { out += money(m.group(2), m.group(3)); return; }
        m = CHAT.matcher(s);
        if (m.find()) chat(m.group(1), m.group(2));
    }

    static void chat(String name, String text) {
        var me = Minecraft.getInstance().player;
        if (!running || me == null || name.equalsIgnoreCase(me.getName().getString())) return;
        if (!text.trim().equalsIgnoreCase(target)) return;
        if (mode == 0) players.add(name);
        else finish(name);
    }

    static void finish(String name) {
        winner = name;
        running = false;
        show("\ud83c\udfc6 Gewinner: " + name);
    }

    static void start() {
        players.clear();
        winner = "";
        running = true;
        target = mode == 2 ? String.valueOf(1 + new Random().nextInt(100)) : cfg.keyword.trim();
        String text = mode == 0 ? "Giveaway! Schreib " + target + " zum Mitmachen"
                : mode == 1 ? "Wer zuerst " + target + " schreibt, gewinnt!"
                : "Ratet eine Zahl von 1 bis 100!";
        if (!cfg.twitch.isBlank()) text += " | Twitch: " + cfg.twitch;
        if (!cfg.youtube.isBlank()) text += " | YT: " + cfg.youtube;
        var mc = Minecraft.getInstance();
        if (cfg.announce && mc.player != null) mc.player.connection.sendChat(text.substring(0, Math.min(256, text.length())));
    }

    static void stop() {
        if (mode == 0 && !players.isEmpty()) {
            List<String> list = new ArrayList<>(players);
            finish(list.get(new Random().nextInt(list.size())));
        } else running = false;
    }
}
