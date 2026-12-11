package kr.fhmc.battleroyale.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import kr.fhmc.battleroyale.util.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 메뉴에서 값을 입력받습니다.
 * 기본은 입력창(다이얼로그)이고, 입력창을 띄울 수 없으면 채팅으로 받습니다.
 * 채팅 입력은 다른 사람에게 보이지 않으며, 60초가 지나거나 "취소"를 입력하면 취소됩니다.
 */
public final class ChatInput implements Listener {

    private static final int TIMEOUT_SECONDS = 60;

    /** 처리기가 이 값을 돌려주면 성공으로 보고, 원래 메뉴를 다시 열지 않습니다(처리기가 다른 창을 연 경우). */
    public static final String HANDLED = new String("handled");

    private record Pending(Function<String, String> handler, Menu reopen, BukkitTask timeout) {
    }

    private final Plugin plugin;
    private final MenuManager menus;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    ChatInput(Plugin plugin, MenuManager menus) {
        this.plugin = plugin;
        this.menus = menus;
    }

    void request(Player player, String prompt, Function<String, String> handler, Menu reopen) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            cancel(player.getUniqueId());
            try {
                showDialog(player, prompt, handler, reopen, null, "");
                return;
            } catch (RuntimeException e) {
                plugin.getLogger().warning("입력창을 띄우지 못해 채팅으로 입력받습니다: " + e);
            }
            player.closeInventory();
            BukkitTask timeout = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (pending.remove(player.getUniqueId()) != null && player.isOnline()) {
                    Messages.send(player, "<red>입력 시간이 지나 취소되었습니다.");
                    menus.open(reopen);
                }
            }, TIMEOUT_SECONDS * 20L);
            pending.put(player.getUniqueId(), new Pending(handler, reopen, timeout));
            Messages.send(player, prompt);
            Messages.send(player, "<gray>채팅으로 입력하세요. <white>취소</white>를 입력하면 취소됩니다. <dark_gray>(" + TIMEOUT_SECONDS + "초)");
        });
    }

    /** 입력창을 띄웁니다. error가 있으면 빨간 글씨로 함께 보여 줍니다. */
    private void showDialog(Player player, String prompt, Function<String, String> handler, Menu reopen,
                            String error, String initial) {
        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Messages.mm(prompt), 300));
        if (error != null) {
            body.add(DialogBody.plainMessage(Messages.mm("<red>" + Messages.plainSafe(error)), 300));
        }
        ClickCallback.Options once = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(10)).build();
        ActionButton ok = ActionButton.builder(Messages.mm("<green>확인")).width(100)
                .action(DialogAction.customClick((view, audience) -> {
                    String text = view.getText("value");
                    Bukkit.getScheduler().runTask(plugin, () -> submit(player, text == null ? "" : text.trim(), prompt, handler, reopen));
                }, once)).build();
        ActionButton cancel = ActionButton.builder(Messages.mm("<gray>취소")).width(100)
                .action(DialogAction.customClick((view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (player.isOnline()) {
                                menus.open(reopen);
                            }
                        }), once)).build();
        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Messages.mm("<gold>값 입력"))
                        .body(body)
                        .inputs(List.of(DialogInput.text("value", Component.empty()).labelVisible(false)
                                .width(250).maxLength(64).initial(initial).build()))
                        .canCloseWithEscape(true)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .build())
                .type(DialogType.confirmation(ok, cancel)));
        player.closeInventory();
        player.showDialog(dialog);
    }

    /** 입력창 확인: 처리기 결과에 따라 메뉴로 돌아가거나 오류와 함께 다시 묻습니다. */
    private void submit(Player player, String text, String prompt, Function<String, String> handler, Menu reopen) {
        if (!player.isOnline()) {
            return;
        }
        if (text.isEmpty()) {
            showDialog(player, prompt, handler, reopen, "값을 입력해 주세요.", "");
            return;
        }
        String error = handler.apply(text);
        if (error == HANDLED) {
            return; // 처리한 쪽에서 다음 창을 직접 엽니다.
        }
        if (error != null) {
            showDialog(player, prompt, handler, reopen, error, text);
            return;
        }
        Messages.send(player, "<green>설정했습니다.");
        menus.open(reopen);
    }

    private void cancel(UUID id) {
        Pending old = pending.remove(id);
        if (old != null) {
            old.timeout().cancel();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Pending request = pending.get(player.getUniqueId());
        if (request == null) {
            return;
        }
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (pending.get(player.getUniqueId()) != request) {
                return; // 이미 처리됨(시간 초과 등)
            }
            if (text.equals("취소") || text.equalsIgnoreCase("cancel")) {
                cancel(player.getUniqueId());
                Messages.send(player, "<gray>입력을 취소했습니다.");
                menus.open(request.reopen());
                return;
            }
            String error = request.handler().apply(text);
            if (error == HANDLED) {
                cancel(player.getUniqueId()); // 처리한 쪽에서 다음 창을 직접 엽니다.
                return;
            }
            if (error != null) {
                Messages.send(player, "<red>" + error + " <gray>다시 입력하거나 <white>취소</white>를 입력하세요.");
                return;
            }
            cancel(player.getUniqueId());
            Messages.send(player, "<green>설정했습니다.");
            menus.open(request.reopen());
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancel(event.getPlayer().getUniqueId());
    }
}
