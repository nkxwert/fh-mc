package kr.fhmc.battleroyale.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import kr.fhmc.battleroyale.BattleRoyalePlugin;
import kr.fhmc.battleroyale.border.BorderSchedule;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.game.phase.KillPhase;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 1단계 임시 관리 명령어: /br (별칭 /배틀로얄)
 * 하위 명령어는 영어와 한국어 둘 다 쓸 수 있습니다. 2단계에서 같은 기능을 GUI 버튼으로 제공합니다.
 */
public final class AdminCommand {

    private final BattleRoyalePlugin plugin;
    private final GameManager game;

    public AdminCommand(BattleRoyalePlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build(), "배틀로얄 관리 명령어", List.of("배틀로얄")));
    }

    private LiteralCommandNode<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("br")
                .requires(src -> src.getSender().hasPermission(GameManager.ADMIN_PERMISSION))
                .executes(ctx -> {
                    help(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                });
        sub(root, "start", "시작", game::start);
        sub(root, "pause", "일시정지", game::pause);
        sub(root, "resume", "재개", game::resume);
        sub(root, "skip", "건너뛰기", game::skip);
        sub(root, "stop", "종료", game::forceStop);
        sub(root, "status", "상태", this::status);
        sub(root, "reload", "리로드", this::reload);
        sub(root, "setlobby", "로비설정", this::setLobby);
        return root.build();
    }

    private static void sub(LiteralArgumentBuilder<CommandSourceStack> root, String english, String korean,
                            Consumer<CommandSender> action) {
        for (String name : new String[]{english, korean}) {
            root.then(Commands.literal(name).executes(ctx -> {
                action.accept(ctx.getSource().getSender());
                return Command.SINGLE_SUCCESS;
            }));
        }
    }

    private void help(CommandSender sender) {
        Messages.send(sender, "<gold>관리 명령어 <gray>(/br 또는 /배틀로얄)");
        String[][] lines = {
                {"start | 시작", "맵을 만들고 게임을 시작합니다"},
                {"pause | 일시정지", "타이머와 자기장을 멈춥니다"},
                {"resume | 재개", "일시정지를 풉니다"},
                {"skip | 건너뛰기", "다음 단계로 넘어갑니다"},
                {"stop | 종료", "게임을 강제 종료하고 로비로 돌아갑니다"},
                {"status | 상태", "현재 게임 상태를 봅니다"},
                {"reload | 리로드", "config.yml을 다시 읽습니다(대기 중에만)"},
                {"setlobby | 로비설정", "지금 서 있는 곳을 로비 위치로 정합니다"},
        };
        for (String[] line : lines) {
            sender.sendMessage(Messages.mm(" <yellow>/br <cmd></yellow> <dark_gray>-</dark_gray> <gray><desc>",
                    ph("cmd", line[0]), ph("desc", line[1])));
        }
    }

    private void status(CommandSender sender) {
        GameState state = game.state();
        Messages.send(sender, "상태: " + state.color() + state.displayName()
                + (game.isPaused() ? " <yellow>(일시정지)" : "") + (game.isLoading() ? " <yellow>(맵 준비 중)" : ""));
        if (state == GameState.LOBBY) {
            return;
        }
        World world = game.worlds().current();
        sender.sendMessage(Messages.mm(" <gray>남은 시간: <white><time></white> · 생존 <white><alive></white>/<total>명",
                ph("time", TimeFormat.clock(game.phase().remaining())), ph("alive", game.aliveCount()),
                ph("total", game.participants().size())));
        if (world != null) {
            sender.sendMessage(Messages.mm(" <gray>월드: <white><world></white> · 시드 <white><seed></white> · 자기장 <white><size></white>",
                    ph("world", world.getName()), ph("seed", world.getSeed()),
                    ph("size", (int) world.getWorldBorder().getSize())));
        }
        if (game.phase() instanceof KillPhase kill && kill.border().current() != null) {
            BorderSchedule.Step step = kill.border().current();
            sender.sendMessage(Messages.mm(" <gray>자기장 단계: <white><n></white> · <kind> · <left> 남음",
                    ph("n", step.phaseIndex() + 1), ph("kind", switch (step.kind()) {
                        case WAITING -> "대기";
                        case SHRINKING -> "축소 중";
                        case FINISHED -> "완료";
                    }), ph("left", TimeFormat.korean(step.secondsLeft()))));
        }
    }

    private void reload(CommandSender sender) {
        if (game.state() != GameState.LOBBY || game.isLoading()) {
            Messages.send(sender, "<red>설정은 대기 중에만 다시 불러올 수 있습니다.");
            return;
        }
        game.settings().load();
        Messages.send(sender, "<green>config.yml을 다시 불러왔습니다.");
    }

    private void setLobby(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, "<red>게임 안에서만 쓸 수 있습니다.");
            return;
        }
        if (game.worlds().isGameWorld(player.getWorld())) {
            Messages.send(sender, "<red>게임 월드에는 로비를 정할 수 없습니다.");
            return;
        }
        game.settings().setLobbyLocation(player.getLocation());
        Messages.send(sender, "<green>현재 위치를 로비로 설정했습니다.");
    }
}
