package ru.rizonchik.refontsocial.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import ru.rizonchik.refontsocial.RefontSocial;
import ru.rizonchik.refontsocial.service.ReputationService;
import ru.rizonchik.refontsocial.storage.TopCategory;
import ru.rizonchik.refontsocial.storage.model.PlayerRep;
import ru.rizonchik.refontsocial.util.Colors;
import ru.rizonchik.refontsocial.util.ItemUtil;
import ru.rizonchik.refontsocial.util.NumberUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CategoryTopGui extends AbstractGui {

    private final RefontSocial plugin;
    private final ReputationService service;
    private final TopCategory category;
    private final int page;
    private final Map<Integer, UUID> slotTargets = new HashMap<>();
    private final Map<Integer, String> slotNames = new HashMap<>();

    public CategoryTopGui(RefontSocial plugin, ReputationService service, TopCategory category, int page) {
        this.plugin = plugin;
        this.service = service;
        this.category = category;
        this.page = page;
    }

    @Override
    public void open(Player player) {
        String titleTpl = plugin.getConfig().getString("gui.categoryTop.title", "Top: %category%");
        String title = Colors.color(titleTpl.replace("%category%", categoryText(category)));

        int size = plugin.getConfig().getInt("gui.categoryTop.size", 54);
        if (size < 9) size = 54;
        if (size % 9 != 0) size = 54;

        inventory = Bukkit.createInventory(null, size, title);

        ItemStack filler = ItemUtil.fromGui(plugin, "filler");
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, filler);

        ItemStack loading = new ItemStack(Material.PAPER);
        ItemMeta meta = loading.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Colors.guiText(plugin, "text.loading", "&fLoading..."));
            loading.setItemMeta(meta);
        }
        inventory.setItem(22, loading);

        inventory.setItem(inventory.getSize() - 9, ItemUtil.fromGui(plugin, "back"));
        inventory.setItem(inventory.getSize() - 1, ItemUtil.fromGui(plugin, "next"));

        player.openInventory(inventory);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            int pageSize = plugin.getConfig().getInt("gui.categoryTop.pageSize", 45);
            if (pageSize < 1) pageSize = 45;
            int contentSlots = Math.min(pageSize, Math.max(0, inventory.getSize() - 9));

            int offset = (page - 1) * contentSlots;
            List<PlayerRep> top = service.getTopCached(category, contentSlots, offset);
            List<String> names = new ArrayList<>(top.size());

            for (PlayerRep rep : top) {
                String name = rep.getName();
                if (name == null || name.trim().isEmpty()) {
                    name = service.getNameCached(rep.getUuid());
                }
                if (name == null || name.trim().isEmpty()) {
                    name = rep.getUuid().toString().substring(0, 8);
                }
                names.add(name);
            }

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                if (player.getOpenInventory() == null) return;
                if (player.getOpenInventory().getTopInventory() == null) return;
                if (!player.getOpenInventory().getTopInventory().equals(inventory)) return;

                for (int i = 0; i < contentSlots; i++) inventory.setItem(i, null);
                slotTargets.clear();
                slotNames.clear();

                for (int i = 0; i < top.size() && i < contentSlots; i++) {
                    PlayerRep rep = top.get(i);

                    String name = names.size() > i ? names.get(i) : rep.getUuid().toString().substring(0, 8);
                    String place = String.valueOf(offset + i + 1);
                    String score = NumberUtil.formatScore(plugin, rep.getScore());
                    String likes = String.valueOf(rep.getLikes());
                    String dislikes = String.valueOf(rep.getDislikes());
                    String votes = String.valueOf(rep.getVotes());

                    ItemStack head = ItemUtil.fromGui(plugin, "category_top_entry",
                            "%place%", place,
                            "%target%", name,
                            "%score%", score,
                            "%likes%", likes,
                            "%dislikes%", dislikes,
                            "%votes%", votes,
                            "%category%", categoryText(category)
                    );
                    if (head == null || head.getType() == Material.AIR) {
                        head = new ItemStack(Material.PLAYER_HEAD);
                    }

                    ItemMeta itemMeta = head.getItemMeta();
                    if (itemMeta instanceof SkullMeta) {
                        SkullMeta sm = (SkullMeta) itemMeta;
                        try {
                            OfflinePlayer off = Bukkit.getOfflinePlayer(rep.getUuid());
                            sm.setOwningPlayer(off);
                        } catch (Throwable ignored) {
                        }
                        head.setItemMeta(sm);
                    }
                    inventory.setItem(i, head);
                    slotTargets.put(i, rep.getUuid());
                    slotNames.put(i, name);
                }
            });
        });
    }

    @Override
    public void onClick(Player player, int rawSlot, ItemStack clicked) {
        if (rawSlot == inventory.getSize() - 9) {
            player.closeInventory();
            return;
        }

        if (rawSlot == inventory.getSize() - 1) {
            plugin.getGuiService().openCategoryTop(player, category, page + 1);
            return;
        }

        int pageSize = plugin.getConfig().getInt("gui.categoryTop.pageSize", 45);
        if (pageSize < 1) pageSize = 45;
        int contentSlots = Math.min(pageSize, Math.max(0, inventory.getSize() - 9));

        if (rawSlot < 0 || rawSlot >= contentSlots) return;
        if (!slotTargets.containsKey(rawSlot)) return;

        UUID target = slotTargets.get(rawSlot);
        String name = slotNames.get(rawSlot);

        player.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> plugin.getGuiService().openProfile(player, target, name));
    }

    private String categoryText(TopCategory c) {
        if (c == TopCategory.LIKES) return Colors.guiText(plugin, "text.categories.likes", "Likes");
        if (c == TopCategory.DISLIKES) return Colors.guiText(plugin, "text.categories.dislikes", "Dislikes");
        if (c == TopCategory.VOTES) return Colors.guiText(plugin, "text.categories.votes", "Votes");
        return Colors.guiText(plugin, "text.categories.score", "Score");
    }
}
