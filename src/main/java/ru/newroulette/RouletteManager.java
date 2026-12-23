package ru.newroulette;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class RouletteManager {

    private final NewRoulettePlugin plugin;
    private boolean reallyRunning = false;
    private BukkitTask reallyTask;
    private BossBar bossBar;
    private int remainingSeconds;

    // Donate
    private boolean donateRunning = false;
    private BukkitTask donateTask;

    public RouletteManager(NewRoulettePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isReallyRunning() { return reallyRunning; }
    public boolean isDonateRunning() { return donateRunning; }

    // ---------- REALLY ----------
    public boolean startReally(int durationSeconds, int amount) {
        if (reallyRunning) return false;

        reallyRunning = true;
        remainingSeconds = durationSeconds;

        final int interval = 5;
        final String currencyCmd = plugin.getConfig().getString("currency-command", "p giveall %amount%");
        final int finalAmount = amount;

        BarColor color = parseColor(plugin.getConfig().getString("bossbar.color", "YELLOW"));
        BarStyle style = parseStyle(plugin.getConfig().getString("bossbar.style", "SOLID"));
        bossBar = Bukkit.createBossBar("Раздача рилликов", color, style);
        for (Player p : Bukkit.getOnlinePlayers()) bossBar.addPlayer(p);

        Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                plugin.getConfig().getString("messages.really-started", "")
                        .replace("%duration%", String.valueOf(durationSeconds))
                        .replace("%amount%", String.valueOf(amount))
                        .replace("%interval%", String.valueOf(interval))));

        reallyTask = new BukkitRunnable() {
            int elapsed = 0;

            @Override
            public void run() {
                if (remainingSeconds <= 0) {
                    stopReally();
                    return;
                }

                // Боссбар — каждую секунду
                if (bossBar != null) {
                    bossBar.setTitle(color(plugin.getConfig().getString("messages.really-bossbar", "Осталось: %time%")
                            .replace("%time%", String.valueOf(remainingSeconds))));
                    bossBar.setProgress(Math.max(0.0, Math.min(1.0, remainingSeconds / (double) durationSeconds)));
                }

                // В чат — только на старте, каждые 10 секунд и на последних 5 секундах
                boolean announce = (elapsed == 0)
                        || (remainingSeconds % 10 == 0)
                        || (remainingSeconds <= 5);
                if (announce) {
                    Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                            plugin.getConfig().getString("messages.really-countdown", "Осталось: %time%")
                                    .replace("%time%", String.valueOf(remainingSeconds))));
                }

                // Выдача каждые 5 секунд (на 5-й, 10-й, 15-й...)
                if (elapsed > 0 && elapsed % interval == 0) {
                    String cmd = currencyCmd.replace("%amount%", String.valueOf(finalAmount));
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }

                elapsed++;
                remainingSeconds--;
            }
        }.runTaskTimer(plugin, 0L, 20L);
        return true;
    }

    public void stopReally() {
        if (!reallyRunning) return;
        reallyRunning = false;
        if (reallyTask != null) { reallyTask.cancel(); reallyTask = null; }
        if (bossBar != null) { bossBar.removeAll(); bossBar = null; }
        Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                plugin.getConfig().getString("messages.really-stopped", "Раздача остановлена!")));
    }

    // ---------- DONATE ----------
    public boolean startDonate(String group) {
        if (donateRunning) return false;
        if (!Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                    plugin.getConfig().getString("messages.donate-no-luckperms", "LuckPerms не найден!")));
            return false;
        }

        List<String> groups = plugin.getConfig().getStringList("donate-groups");
        if (!groups.contains(group)) {
            Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                    plugin.getConfig().getString("messages.donate-invalid-group", "Группа не найдена!")
                            .replace("%group%", group)));
            return false;
        }

        LuckPerms lp = LuckPermsProvider.get();
        int targetIndex = groups.indexOf(group);
        List<Player> candidates = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            User user = lp.getUserManager().getUser(p.getUniqueId());
            if (user == null) continue;
            boolean hasHigherOrEqual = false;
            for (int i = targetIndex; i < groups.size(); i++) {
                String groupKey = "group." + groups.get(i);
                for (var node : user.getNodes()) {
                    if (node.getKey().equals(groupKey) && node.getValue()) {
                        hasHigherOrEqual = true;
                        break;
                    }
                }
                if (hasHigherOrEqual) break;
            }
            if (!hasHigherOrEqual) candidates.add(p);
        }

        if (candidates.isEmpty()) {
            Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                    plugin.getConfig().getString("messages.donate-no-players", "Нет подходящих игроков!")));
            return false;
        }

        donateRunning = true;
        Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                plugin.getConfig().getString("messages.donate-started", "Рулетка на донат запущена!")
                        .replace("%group%", group)));

        final int spins = 5;
        donateTask = new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                if (step >= spins) {
                    Player winner = candidates.get(new Random().nextInt(candidates.size()));

                    // Объявление в чат
                    Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                            plugin.getConfig().getString("messages.donate-winner", "Победитель: %player%!")
                                    .replace("%player%", winner.getName())
                                    .replace("%group%", group)));

                    // Титры победителя всем
                    String winTitle = color(plugin.getConfig().getString("messages.donate-title-win", "&aПобедитель!"));
                    String winSub = color(plugin.getConfig().getString("messages.donate-subtitle-win", "&6%player% &fполучил &e%group%")
                            .replace("%player%", winner.getName())
                            .replace("%group%", group));
                    Sound winSound = parseSound(plugin.getConfig().getString("sounds.win", "ENTITY_PLAYER_LEVELUP"), Sound.ENTITY_PLAYER_LEVELUP);
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        online.sendTitle(winTitle, winSub, 10, 60, 20);
                        online.playSound(online.getLocation(), winSound, 1f, 1f);
                    }

                    donateRunning = false;
                    cancel();
                    return;
                }

                // Случайный участник для показа
                Player shown = candidates.get(new Random().nextInt(candidates.size()));

                // Сообщение в чат
                Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                        plugin.getConfig().getString("messages.donate-spinning", "Прокрутка... %player%")
                                .replace("%player%", shown.getName())));

                // Титры всем: заголовок + ник
                String spinTitle = color(plugin.getConfig().getString("messages.donate-title-spin", "&6Рулетка"));
                String spinSub = color(plugin.getConfig().getString("messages.donate-subtitle-spin", "&e%player%")
                        .replace("%player%", shown.getName()));
                Sound spinSound = parseSound(plugin.getConfig().getString("sounds.spin", "BLOCK_NOTE_BLOCK_PLING"), Sound.BLOCK_NOTE_BLOCK_PLING);
                for (Player online : Bukkit.getOnlinePlayers()) {
                    online.sendTitle(spinTitle, spinSub, 0, 30, 10);
                    online.playSound(online.getLocation(), spinSound, 1f, 1f);
                }

                step++;
            }
        }.runTaskTimer(plugin, 0L, 20L); // каждую секунду
        return true;
    }

    public void stopAll() {
        if (reallyRunning) stopReally();
        if (donateRunning) {
            donateRunning = false;
            if (donateTask != null) { donateTask.cancel(); donateTask = null; }
        }
    }

    // ---------- utils ----------
    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    private BarColor parseColor(String s) {
        try { return BarColor.valueOf(s); } catch (Exception e) { return BarColor.YELLOW; }
    }

    private BarStyle parseStyle(String s) {
        try { return BarStyle.valueOf(s); } catch (Exception e) { return BarStyle.SOLID; }
    }

    private Sound parseSound(String s, Sound fallback) {
        try { return Sound.valueOf(s); } catch (Exception e) { return fallback; }
    }
}
