package kr.fhmc.battleroyale.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.Participant;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * 게임 중 채팅 범위.
 * - 팀전 + 팀 채팅 켜짐: 생존 참가자의 채팅은 팀원에게만 갑니다. 맨 앞에 !를 붙이면 전체 채팅.
 * - 관전자(탈락자 포함)의 채팅은 다른 관전자에게만 보입니다(생존자에게 정보가 새지 않도록).
 */
public final class ChatListener implements Listener {

    private final GameManager game;

    public ChatListener(GameManager game) {
        this.game = game;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!game.state().isRunning()) {
            return; // 대기·종료 연출 중에는 모두 대화 가능
        }
        Player sender = event.getPlayer();
        Participant part = game.participant(sender.getUniqueId());
        boolean alive = part != null && part.alive();

        if (!alive) {
            event.viewers().removeIf(viewer -> viewer instanceof Player p && isAlive(p));
            prefix(event, Component.text("[관전] ", NamedTextColor.GRAY));
            return;
        }
        if (!game.isTeamGame() || !game.round().teamChat()) {
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        if (plain.startsWith("!")) {
            // 전체 채팅: 앞의 ! 제거
            event.message(event.message().replaceText(TextReplacementConfig.builder().matchLiteral("!").once().replacement("").build()));
            prefix(event, Component.text("[전체] ", NamedTextColor.YELLOW));
            return;
        }
        event.viewers().removeIf(viewer -> viewer instanceof Player p && !game.teams().sameTeam(p.getUniqueId(), sender.getUniqueId()));
        prefix(event, Component.text("[팀] ", game.teams().color(part.team()).textColor()));
    }

    private boolean isAlive(Player player) {
        Participant p = game.participant(player.getUniqueId());
        return p != null && p.alive();
    }

    private static void prefix(AsyncChatEvent event, Component prefix) {
        var original = event.renderer();
        event.renderer((source, displayName, message, viewer) ->
                prefix.append(original.render(source, displayName, message, viewer)));
    }
}
