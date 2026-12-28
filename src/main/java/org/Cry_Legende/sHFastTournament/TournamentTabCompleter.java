package org.Cry_Legende.sHFastTournament;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Propose les sous-commandes permises, puis ce que « start » et « custom » attendent. */
public class TournamentTabCompleter implements TabCompleter {

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        StringUtil.copyPartialMatches(args[args.length - 1], choices(sender, args), completions);
        Collections.sort(completions);
        return completions;
    }

    private static Collection<String> choices(CommandSender sender, String[] args) {
        List<String> allowed = TournamentCommand.allowed(sender);
        if (args.length == 1) {
            return allowed;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (!allowed.contains(sub)) {
            return List.of();
        }
        TournamentManager manager = SHFastTournament.getInstance().getTournamentManager();
        // Un tournoi désactivé ne part pas tout seul, mais se lance à la main
        if (sub.equals("start") && args.length == 2) {
            return manager.getTournaments().keySet();
        }
        if (sub.equals("start") && args.length == 3) {
            return List.of("force", "queue");
        }
        if (sub.equals("pause") && args.length == 2) {
            return List.of("0", "30", "60");
        }
        if (sub.equals("custom") && args.length == 2) {
            ActiveTournament active = manager.getActiveTournament();
            return active != null && active.kind() == Kind.CUSTOM ? List.of(active.getTournament().getObjective()) : List.of();
        }
        if (sub.equals("custom") && args.length == 3) {
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        }
        return List.of();
    }
}
