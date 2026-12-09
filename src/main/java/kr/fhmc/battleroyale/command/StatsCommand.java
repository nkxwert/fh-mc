package kr.fhmc.battleroyale.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.menu.StatsMenu;
import kr.fhmc.battleroyale.stats.PlayerStats;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import static kr.fhmc.battleroyale.util.Messages.ph;

/** 전적 명령어: /전적 [이름] (별칭 /stats). 누구나 쓸 수 있습니다. */
public final class StatsCommand {

    private final BattleRoyalePlugin plugin;
    private final MenuManager menus;

    public StatsCommand(BattleRoyalePlugin plugin, MenuManager menus) {
        this.plugin = plugin;
        this.menus = menus;
    }

    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build(), "배틀로얄 전적 보기", List.of("stats")));
    }

    private LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("전적")
                .executes(ctx -> {
                    CommandSender sender = ctx.getSource().getSender();
                    if (!(sender instanceof Player player)) {
                        Messages.send(sender, "<red>콘솔에서는 /전적 <이름> 으로 쓰세요.");
                        return Command.SINGLE_SUCCESS;
                    }
                    StatsMenu.open(menus, player, player.getUniqueId(), player.getName(), 0);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.argument("이름", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            String typed = builder.getRemainingLowerCase();
                            for (Player p : Bukkit.getOnlinePlayers()) {
                                if (p.getName().toLowerCase(Locale.ROOT).startsWith(typed)) {
                                    builder.suggest(p.getName());
                                }
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            lookup(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "이름"));
                            return Command.SINGLE_SUCCESS;
                        }))
                .build();
    }

    /** 접속 중이면 바로, 아니면 DB에서 이름으로 찾습니다. */
    private void lookup(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            show(sender, online.getUniqueId(), online.getName());
            return;
        }
        menus.game().stats().query(db -> db.playerByName(name), (Optional<PlayerStats> found) -> {
            if (found.isEmpty()) {
                Messages.send(sender, "<red><name>님의 전적이 없습니다.", ph("name", name));
                return;
            }
            show(sender, found.get().id(), found.get().name());
        }, e -> Messages.send(sender, "<red>전적을 불러오지 못했습니다."));
    }

    private void show(CommandSender sender, java.util.UUID id, String name) {
        if (sender instanceof Player player) {
            StatsMenu.open(menus, player, id, name, 0);
            return;
        }
        // 콘솔: 글로 요약
        menus.game().stats().query(db -> db.player(id), (Optional<PlayerStats> s) -> {
            PlayerStats st = s.orElse(PlayerStats.empty(id, name));
            Messages.send(sender, "<gold><name></gold> 전적: <white><games></white>판 <white><wins></white>승 · <white><kills></white>킬 <white><deaths></white>데스 · K/D <white><kd></white> · 최다 킬 <white><best></white>",
                    ph("name", st.name()), ph("games", st.games()), ph("wins", st.wins()), ph("kills", st.kills()),
                    ph("deaths", st.deaths()), ph("kd", String.format(Locale.ROOT, "%.2f", st.kd())), ph("best", st.bestKills()));
        }, e -> Messages.send(sender, "<red>전적을 불러오지 못했습니다."));
    }
}
