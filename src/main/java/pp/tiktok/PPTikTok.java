package pp.tiktok;

import io.github.jwdeveloper.tiktok.TikTokLive;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Menjalankan /function pp_tiktok:... di world single player
 * setiap ada gift / like / follow dari TikTok Live.
 * Username TikTok dibaca dari config/pp_tiktok.txt (satu baris, tanpa @).
 */
public class PPTikTok implements ModInitializer {

    // nama gift TikTok (lowercase) -> function. Yang tidak terdaftar -> gift/default
    private static final Map<String, String> GIFTS = Map.ofEntries(
        Map.entry("rose", "gift/rose"),
        Map.entry("i love you", "gift/love"),
        Map.entry("aku cinta kamu", "gift/love"),
        Map.entry("finger heart", "gift/finger_heart"),
        Map.entry("tangan bentuk hati", "gift/finger_heart"),
        Map.entry("flower bouquet", "gift/bouquet"),
        Map.entry("bouquet", "gift/bouquet"),
        Map.entry("buket bunga", "gift/bouquet"),
        Map.entry("travel together", "gift/travel"),
        Map.entry("travel bareng", "gift/travel"),
        Map.entry("galaxy", "gift/galaxy"),
        Map.entry("galaksi", "gift/galaxy"),
        Map.entry("doughnut", "gift/donut"),
        Map.entry("donat", "gift/donut"),
        Map.entry("heart me", "gift/heart_me"),
        Map.entry("sayangi aku", "gift/heart_me"),
        Map.entry("love me", "gift/heart_me")
    );

    private static volatile MinecraftServer server;
    private static volatile Runnable stopper;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            Thread t = new Thread(PPTikTok::connect, "pp-tiktok-connect");
            t.setDaemon(true);
            t.start();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            server = null;
            Runnable st = stopper;
            stopper = null;
            if (st != null) {
                try { st.run(); } catch (Exception ignored) { }
            }
        });
    }

    private static void run(String fn) {
        MinecraftServer s = server;
        if (s == null) return;
        s.execute(() -> s.getCommands().performPrefixedCommand(
            s.createCommandSourceStack().withSuppressedOutput(), "function pp_tiktok:" + fn));
    }

    private static void connect() {
        try {
            Path cfg = Path.of("config", "pp_tiktok.txt");
            if (!Files.exists(cfg)) {
                Files.createDirectories(cfg.getParent());
                Files.writeString(cfg, "onlyycot\n");
            }
            String user = Files.readString(cfg).trim().replace("@", "");
            System.out.println("[PPTikTok] connecting to @" + user);
            var client = TikTokLive.newClient(user)
                .onConnected((live, e) -> System.out.println("[PPTikTok] CONNECTED ke live @" + user))
                .onGift((live, e) -> {
                    String name = e.getGift().getName().toLowerCase().trim();
                    String fn = GIFTS.get(name);
                    // onGift dipanggil sekali per gift (atau saat combo selesai) -> ulangi sesuai jumlah combo
                    int times = Math.max(1, Math.min(e.getCombo(), 20));
                    System.out.println("[PPTikTok] gift: " + name + " x" + times + " -> " + (fn == null ? "default" : fn));
                    for (int i = 0; i < times; i++) run(fn == null ? "gift/default" : fn);
                })
                .onLike((live, e) -> run("like"))
                .onFollow((live, e) -> run("follow"))
                .onError((live, e) -> System.out.println("[PPTikTok] error: " + e.getException()))
                .buildAndConnect();
            stopper = client::disconnect;
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }
}
