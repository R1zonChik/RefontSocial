package ru.rizonchik.refontsocial.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.rizonchik.refontsocial.RefontSocial;
import ru.rizonchik.refontsocial.service.ReputationService;
import ru.rizonchik.refontsocial.storage.model.PlayerRep;
import ru.rizonchik.refontsocial.util.Colors;
import ru.rizonchik.refontsocial.util.ItemUtil;
import ru.rizonchik.refontsocial.util.NumberUtil;

import java.util.UUID;

public final class RateGui extends AbstractGui {

    private final RefontSocial plugin;
    private final ReputationService service;
    private final UUID target;
    private final String targetName;

    public RateGui(RefontSocial plugin, ReputationService service, UUID target, String targetName) {
        this.plugin = plugin;
        this.service = service;
        this.target = target;
        this.targetName = targetName != null ? targetName : Colors.guiText(plugin, "text.playerFallback", "Player");
    }

    @Override
    public void open(Player player) {
        String title = Colors.color(plugin.getConfig().getString("gui.rate.title", "Rate"));
        int size = plugin.getConfig().getInt("gui.rate.size", 27);
        if (size < 9) size = 27;
        if (size % 9 != 0) size = 27;

        inventory = Bukkit.createInventory(null, size, title);

        ItemStack loading = new ItemStack(Material.PAPER);
        ItemMeta meta = loading.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Colors.guiText(plugin, "text.loading", "&fLoading..."));
            loading.setItemMeta(meta);
        }

        inventory.setItem(13, loading);

        player.openInventory(inventory);

        final Player viewer = player;

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            PlayerRep rep = service.getOrCreate(target, targetName);
            String score = NumberUtil.formatScore(plugin, rep.getScore());
            String likes = String.valueOf(rep.getLikes());
            String dislikes = String.valueOf(rep.getDislikes());
            String votes = String.valueOf(rep.getVotes());

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewer.isOnline()) return;
                if (viewer.getOpenInventory() == null) return;
                if (viewer.getOpenInventory().getTopInventory() == null) return;
                if (!viewer.getOpenInventory().getTopInventory().equals(inventory)) return;

                ItemStack like = ItemUtil.fromGui(plugin, "like",
                        "%score%", score);
                ItemStack dislike = ItemUtil.fromGui(plugin, "dislike",
                        "%score%", score);
                ItemStack info = ItemUtil.fromGui(plugin, "info",
                        "%target%", targetName,
                        "%score%", score,
                        "%likes%", likes,
                        "%dislikes%", dislikes,
                        "%votes%", votes
                );

                inventory.setItem(11, like);
                inventory.setItem(15, dislike);
                inventory.setItem(13, info);
            });
        });
    }

    @Override
    public void onClick(Player player, int rawSlot, ItemStack clicked) {
        if (clicked == null) return;
        Material type = clicked.getType();

        if (rawSlot == 11 && type != Material.AIR) {
            player.closeInventory();
            service.vote(player, target, targetName, true);
            return;
        }

        if (rawSlot == 15 && type != Material.AIR) {
            player.closeInventory();
            service.vote(player, target, targetName, false);
        }
    }
}
