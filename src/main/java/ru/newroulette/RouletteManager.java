package ru.newroulette;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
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

        final int interval = 5; // жёстко 5 секунд
        final String currencyCmd = plugin.getConfig().getString("currency-command", "p giveall %amount%");
        final int finalAmount = amount;

        // BossBar
        BarColor color = parseColor(plugin.getConfig().getString("bossbar.color", "YELLOW"));
        BarStyle style = parseStyle(plugin.getConfig().getString("bossbar.style", "SOLID"));
        bossBar = Bukkit.createBossBar("Раздача рилликов", color, style);
        for (Player p : Bukkit.getOnlinePlayers()) bossBar.addPlayer(p);

        Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                plugin.getConfig().getString("messages.really-started", "")
                        .replace("%duration%", String.valueOf(durationSeconds))
                        .replace("%amount%", String.valueOf(amount))
                        .replace("%interval%", String.valueOf(interval))));

        // Тик каждую секунду
        reallyTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int elapsed = 0;

            @Override
            public void run() {
                if (remainingSeconds <= 0) {
                    stopReally();
                    return;
                }

                // Боссбар
                if (bossBar != null) {
                    bossBar.setTitle(color(plugin.getConfig().getString("messages.really-bossbar", "Осталось: %time%")
                            .replace("%time%", String.valueOf(remainingSeconds))));
                    bossBar.setProgress(Math.max(0.0, Math.min(1.0, remainingSeconds / (double) durationSeconds)));
                }

                // В чат — сколько осталось
                Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                        plugin.getConfig().getString("messages.really-countdown", "Осталось: %time%")
                                .replace("%time%", String.valueOf(remainingSeconds))));

                // Выдача каждые 5 секунд (на 5-й, 10-й, 15-й...)
                if (elapsed > 0 && elapsed % interval == 0) {
                    String cmd = currencyCmd.replace("%amount%", String.valueOf(finalAmount));
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }

                elapsed++;
                remainingSeconds--;
            }
        }, 0L, 20L);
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

        // Собираем подходящих игроков (у кого нет этой группы и выше)
        LuckPerms lp = LuckPermsProvider.get();
        int targetIndex = groups.indexOf(group);
        List<Player> candidates = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            User user = lp.getUserManager().getUser(p.getUniqueId());
            if (user == null) continue;
            boolean hasHigherOrEqual = false;
            for (int i = targetIndex; i < groups.size(); i++) {
                if (user.getNodes().stream().anyMatch(n -> n.getKey().equals("group." + groups.get(i)) && n.getValue())) {
                    hasHigherOrEqual = true;
                    break;
                }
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

        // Простая рулетка: каждые 2 секунды показываем случайного кандидата, через 10 сек — победитель
        final int spins = 5;
        donateTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int step = 0;

            @Override
            public void run() {
                if (step >= spins) {
                    Player winner = candidates.get(new Random().nextInt(candidates.size()));
                    Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                            plugin.getConfig().getString("messages.donate-winner", "Победитель: %player%!")
                                    .replace("%player%", winner.getName())
                                    .replace("%group%", group)));
                    donateRunning = false;
                    cancel();
                    return;
                }
                Player shown = candidates.get(new Random().nextInt(candidates.size()));
                Bukkit.broadcastMessage(color(plugin.getConfig().getString("messages.prefix", "") +
                        plugin.getConfig().getString("messages.donate-spinning", "Прокрутка... %player%")
                                .replace("%player%", shown.getName())));
                step++;
            }
        }, 0L, 40L);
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
}
