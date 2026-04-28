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
import ru.rizonchik.refontsocial.storage.model.PlayerRep;
import ru.rizonchik.refontsocial.storage.model.VoteLogEntry;
import ru.rizonchik.refontsocial.util.Colors;
import ru.rizonchik.refontsocial.util.ItemUtil;
import ru.rizonchik.refontsocial.util.NumberUtil;
import ru.rizonchik.refontsocial.util.YamlUtil;

import java.text.SimpleDateFormat;
import java.util.*;

public final class ProfileGui extends AbstractGui {

    private final RefontSocial plugin;
    private final ReputationService service;
    private final UUID target;
    private final String targetName;

    public ProfileGui(RefontSocial plugin, ReputationService service, UUID target, String targetName) {
        this.plugin = plugin;
        this.service = service;
        this.target = target;
        this.targetName = (targetName != null ? targetName : Colors.guiText(plugin, "text.playerFallback", "Player"));
    }

    @Override
    public void open(Player viewer) {
        String title = Colors.color(plugin.getConfig().getString("gui.profile.title", "Profile"));
        int size = plugin.getConfig().getInt("gui.profile.size", 54);
        if (size < 9) size = 54;
        if (size % 9 != 0) size = 54;

        inventory = Bukkit.createInventory(null, size, title);

        ItemStack filler = ItemUtil.fromGui(plugin, "filler");
        for (int i = 0; i < inventory.getSize(); i++) inventory.setItem(i, filler);

        ItemStack loading = new ItemStack(Material.PAPER);
        ItemMeta lm = loading.getItemMeta();
        if (lm != null) {
            lm.setDisplayName(Colors.guiText(plugin, "text.loadingProfile", "&fLoading profile..."));
            loading.setItemMeta(lm);
        }
        inventory.setItem(22, loading);

        inventory.setItem(inventory.getSize() - 9, ItemUtil.fromGui(plugin, "back"));

        viewer.openInventory(inventory);

        final Player viewerFinal = viewer;
        final boolean includeVoter = service.shouldShowVoterName(viewerFinal);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            PlayerRep rep = service.getOrCreate(target, targetName);
            int rank = service.getRankCached(target);
            String rankStr = (rank > 0)
                    ? String.valueOf(rank)
                    : plugin.getConfig().getString("placeholders.notFound", "not found");

            int tagLimit = plugin.getConfig().getInt("profile.topTags.limit", 3);
            if (tagLimit < 1) tagLimit = 3;

            Map<String, Integer> topTags = plugin.getStorage().getTopTags(target, tagLimit);

            boolean historyEnabled = plugin.getConfig().getBoolean("profile.history.enabled", true);
            int limit = plugin.getConfig().getInt("profile.history.limit", 10);
            if (limit < 1) limit = 10;

            List<VoteLogEntry> history = historyEnabled
                    ? plugin.getStorage().getRecentVotes(target, limit, includeVoter)
                    : Collections.emptyList();

            final int limitFinal = limit;
            final boolean includeVoterFinal = includeVoter;
            final boolean historyEnabledFinal = historyEnabled;
            final PlayerRep repFinal = rep;
            final String rankStrFinal = rankStr;
            final Map<String, Integer> topTagsFinal = topTags;
            final List<VoteLogEntry> historyFinal = history;

            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!viewerFinal.isOnline()) return;
                if (viewerFinal.getOpenInventory() == null) return;
                if (viewerFinal.getOpenInventory().getTopInventory() == null) return;
                if (!viewerFinal.getOpenInventory().getTopInventory().equals(inventory)) return;

                int contentSlots = Math.min(45, Math.max(0, inventory.getSize() - 9));
                for (int i = 0; i < contentSlots; i++) inventory.setItem(i, null);

                String score = NumberUtil.formatScore(plugin, repFinal.getScore());
                String likes = String.valueOf(repFinal.getLikes());
                String dislikes = String.valueOf(repFinal.getDislikes());
                String votes = String.valueOf(repFinal.getVotes());

                ItemStack head = ItemUtil.fromGui(plugin, "profile_info",
                        "%target%", targetName,
                        "%score%", score,
                        "%rank%", rankStrFinal,
                        "%likes%", likes,
                        "%dislikes%", dislikes,
                        "%votes%", votes
                );
                if (head == null || head.getType() == Material.AIR) {
                    head = new ItemStack(Material.PLAYER_HEAD);
                }

                ItemMeta itemMeta = head.getItemMeta();
                if (itemMeta != null) {
                    itemMeta.setLore(profileInfoLore(topTagsFinal, score, rankStrFinal, likes, dislikes, votes));
                    if (itemMeta instanceof SkullMeta) {
                        SkullMeta sm = (SkullMeta) itemMeta;
                    try {
                        OfflinePlayer off = Bukkit.getOfflinePlayer(target);
                        sm.setOwningPlayer(off);
                    } catch (Throwable ignored) {
                    }
                    }
                    head.setItemMeta(itemMeta);
                }

                inventory.setItem(13, head);

                if (historyEnabledFinal) {
                    ItemStack book = ItemUtil.fromGui(plugin, "profile_history", "%limit%", String.valueOf(limitFinal));
                    if (book == null || book.getType() == Material.AIR) {
                        book = new ItemStack(Material.BOOK);
                    }
                    ItemMeta bm = book.getItemMeta();
                    if (bm != null) {
                        bm.setLore(historyLore(historyFinal, limitFinal, includeVoterFinal));
                        book.setItemMeta(bm);
                    }

                    inventory.setItem(31, book);
                }
            });
        });
    }

    @Override
    public void onClick(Player player, int rawSlot, ItemStack clicked) {
        if (rawSlot == inventory.getSize() - 9) {
            player.closeInventory();
        }
    }

    private List<String> profileInfoLore(Map<String, Integer> topTags, String score, String rank, String likes, String dislikes, String votes) {
        List<String> out = new ArrayList<>();
        List<String> raw = YamlUtil.gui(plugin).getStringList("items.profile_info.lore");
        if (raw == null || raw.isEmpty()) {
            raw = Collections.singletonList("%tags%");
        }

        for (String line : raw) {
            if (line.contains("%tags%")) {
                out.addAll(tagLines(topTags));
                continue;
            }
            out.add(Colors.color(Colors.applyCommon(plugin, line)
                    .replace("%target%", targetName)
                    .replace("%score%", score)
                    .replace("%rank%", rank)
                    .replace("%likes%", likes)
                    .replace("%dislikes%", dislikes)
                    .replace("%votes%", votes)));
        }
        return out;
    }

    private List<String> tagLines(Map<String, Integer> topTags) {
        List<String> lines = new ArrayList<>();
        if (topTags.isEmpty()) {
            lines.add(Colors.guiText(plugin, "text.tags.empty", "&8- &7empty"));
            return lines;
        }

        String template = YamlUtil.gui(plugin).getString("text.tags.entry", "&8- &f%tag% &8x&7%count%");
        for (Map.Entry<String, Integer> e : topTags.entrySet()) {
            lines.add(Colors.color(Colors.applyCommon(plugin, template)
                    .replace("%tag%", service.getReasonTagDisplay(e.getKey()))
                    .replace("%count%", String.valueOf(e.getValue()))));
        }
        return lines;
    }

    private List<String> historyLore(List<VoteLogEntry> history, int limit, boolean includeVoter) {
        List<String> out = new ArrayList<>();
        List<String> raw = YamlUtil.gui(plugin).getStringList("items.profile_history.lore");
        if (raw == null || raw.isEmpty()) {
            raw = Collections.singletonList("%entries%");
        }

        for (String line : raw) {
            if (line.contains("%entries%")) {
                out.addAll(historyEntryLines(history, includeVoter));
                continue;
            }
            out.add(Colors.color(Colors.applyCommon(plugin, line).replace("%limit%", String.valueOf(limit))));
        }
        return out;
    }

    private List<String> historyEntryLines(List<VoteLogEntry> history, boolean includeVoter) {
        List<String> lines = new ArrayList<>();
        if (history.isEmpty()) {
            lines.add(Colors.guiText(plugin, "text.history.empty", "&8- &7empty"));
            return lines;
        }

        String dateFormat = YamlUtil.gui(plugin).getString("text.history.dateFormat", "dd.MM HH:mm");
        SimpleDateFormat df = new SimpleDateFormat(dateFormat);
        String withVoter = YamlUtil.gui(plugin).getString("text.history.entryWithVoter", "&8- &7%time% %sign% &f%voter% &8- &f%reason%");
        String anonymous = YamlUtil.gui(plugin).getString("text.history.entryAnonymous", "&8- &7%time% %sign% &8- &f%reason%");
        String likeSign = Colors.guiText(plugin, "text.history.likeSign", "&a+&7");
        String dislikeSign = Colors.guiText(plugin, "text.history.dislikeSign", "&c-&7");
        String noReason = Colors.guiText(plugin, "text.history.noReason", "no reason");

        for (VoteLogEntry e : history) {
            String reason = e.getReason();
            if (reason != null && !reason.trim().isEmpty()) {
                reason = service.getReasonTagDisplay(reason);
            } else {
                reason = noReason;
            }

            String template = includeVoter && e.getVoterName() != null && !e.getVoterName().trim().isEmpty()
                    ? withVoter
                    : anonymous;

            lines.add(Colors.color(Colors.applyCommon(plugin, template)
                    .replace("%time%", df.format(new Date(e.getTimeMillis())))
                    .replace("%sign%", e.getValue() == 1 ? likeSign : dislikeSign)
                    .replace("%voter%", e.getVoterName() != null ? e.getVoterName() : "")
                    .replace("%reason%", reason)));
        }
        return lines;
    }
}
