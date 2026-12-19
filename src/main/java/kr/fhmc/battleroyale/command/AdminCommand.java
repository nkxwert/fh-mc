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
import com.mojang.brigadier.arguments.StringArgumentType;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.preset.PresetManager;
import kr.fhmc.battleroyale.preset.PresetNames;
import kr.fhmc.battleroyale.stats.StatCategory;
import kr.fhmc.battleroyale.util.Messages;
import kr.fhmc.battleroyale.util.Permissions;
import kr.fhmc.battleroyale.util.TimeFormat;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 관리 명령어: /br (별칭 /배틀로얄)
 * 하위 명령어는 영어와 한국어 둘 다 쓸 수 있습니다. 대부분의 기능은 /br 메뉴(관리자 GUI)에서도 쓸 수 있습니다.
 */
public final class AdminCommand {

    private final BattleRoyalePlugin plugin;
    private final GameManager game;
    private final MenuManager menus;
    private final PresetManager presets;

    public AdminCommand(BattleRoyalePlugin plugin, GameManager game, MenuManager menus, PresetManager presets) {
        this.plugin = plugin;
        this.game = game;
        this.menus = menus;
        this.presets = presets;
    }

    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(build(), "배틀로얄 관리 명령어", List.of("배틀로얄")));
    }

    private LiteralCommandNode<CommandSourceStack> build() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("br")
                .requires(src -> Permissions.isAdmin(src.getSender()))
                .executes(ctx -> {
                    // /br 만 입력: 게임 안이면 관리자 GUI, 콘솔이면 도움말
                    CommandSender sender = ctx.getSource().getSender();
                    if (sender instanceof Player player) {
                        menus.openMain(player);
                    } else {
                        help(sender);
                    }
                    return Command.SINGLE_SUCCESS;
                });
        sub(root, "?", "도움말", Permissions::isAdmin, this::help);
        sub(root, "menu", "메뉴", Permissions::isAdmin, this::openMenu);
        sub(root, "start", "시작", Permissions::canControl, game::start);
        sub(root, "pause", "일시정지", Permissions::canControl, game::pause);
        sub(root, "resume", "재개", Permissions::canControl, game::resume);
        sub(root, "skip", "건너뛰기", Permissions::canControl, game::skip);
        sub(root, "stop", "종료", Permissions::canControl, game::forceStop);
        sub(root, "status", "상태", Permissions::isAdmin, this::status);
        sub(root, "reload", "리로드", Permissions::canEditSettings, this::reload);
        sub(root, "setlobby", "로비설정", Permissions::canEditSettings, this::setLobby);
        for (String name : new String[]{"leaderboard", "순위판"}) {
            LiteralArgumentBuilder<CommandSourceStack> board = Commands.literal(name)
                    .requires(src -> Permissions.canEditSettings(src.getSender()))
                    .executes(ctx -> {
                        boardHelp(ctx.getSource().getSender());
                        return Command.SINGLE_SUCCESS;
                    });
            for (StatCategory category : StatCategory.values()) {
                for (String label : boardLabels(category)) {
                    board.then(Commands.literal(label).executes(ctx -> {
                        placeBoard(ctx.getSource().getSender(), category);
                        return Command.SINGLE_SUCCESS;
                    }));
                }
            }
            for (String remove : new String[]{"remove", "삭제"}) {
                LiteralArgumentBuilder<CommandSourceStack> rm = Commands.literal(remove).executes(ctx -> {
                    removeBoards(ctx.getSource().getSender(), StatCategory.values());
                    return Command.SINGLE_SUCCESS;
                });
                for (StatCategory category : StatCategory.values()) {
                    for (String label : boardLabels(category)) {
                        rm.then(Commands.literal(label).executes(ctx -> {
                            removeBoards(ctx.getSource().getSender(), new StatCategory[]{category});
                            return Command.SINGLE_SUCCESS;
                        }));
                    }
                }
                board.then(rm);
            }
            root.then(board);
        }
        for (String name : new String[]{"preset", "프리셋"}) {
            LiteralArgumentBuilder<CommandSourceStack> preset = Commands.literal(name)
                    .requires(src -> Permissions.canEditSettings(src.getSender()))
                    .executes(ctx -> {
                        listPresets(ctx.getSource().getSender());
                        return Command.SINGLE_SUCCESS;
                    });
            for (String list : new String[]{"list", "목록"}) {
                preset.then(Commands.literal(list).executes(ctx -> {
                    listPresets(ctx.getSource().getSender());
                    return Command.SINGLE_SUCCESS;
                }));
            }
            presetAction(preset, new String[]{"save", "저장"}, false, this::savePreset);
            presetAction(preset, new String[]{"load", "불러오기"}, true, this::loadPreset);
            presetAction(preset, new String[]{"delete", "삭제"}, true, this::deletePreset);
            root.then(preset);
        }
        return root.build();
    }

    private static void sub(LiteralArgumentBuilder<CommandSourceStack> root, String english, String korean,
                            Predicate<CommandSender> permission, Consumer<CommandSender> action) {
        for (String name : new String[]{english, korean}) {
            root.then(Commands.literal(name).requires(src -> permission.test(src.getSender())).executes(ctx -> {
                action.accept(ctx.getSource().getSender());
                return Command.SINGLE_SUCCESS;
            }));
        }
    }

    private void help(CommandSender sender) {
        Messages.send(sender, "<gold>관리 명령어 <gray>(/br 만 입력하면 관리자 GUI, /br ? 는 이 도움말)");
        String[][] lines = {
                {"(없음) | menu | 메뉴", "관리자 GUI를 엽니다"},
                {"? | 도움말", "이 도움말을 봅니다"},
                {"start | 시작", "맵을 만들고 게임을 시작합니다"},
                {"pause | 일시정지", "타이머와 자기장을 멈추고 PvP를 차단합니다"},
                {"resume | 재개", "일시정지를 풉니다"},
                {"skip | 건너뛰기", "다음 단계로 넘어갑니다"},
                {"stop | 종료", "게임을 강제 종료하고 로비로 돌아갑니다"},
                {"status | 상태", "현재 게임 상태를 봅니다"},
                {"reload | 리로드", "config.yml을 다시 읽습니다(대기 중에만)"},
                {"setlobby | 로비설정", "지금 서 있는 곳을 로비 위치로 정합니다"},
                {"순위판 <승리|킬|KD>", "지금 서 있는 곳에 TOP 10 순위판을 둡니다"},
                {"순위판 삭제 [종류]", "순위판을 없앱니다(종류를 안 쓰면 전부)"},
                {"프리셋 [목록|저장|불러오기|삭제] <이름>", "설정 전체를 이름 붙여 저장·불러오기"},
        };
        for (String[] line : lines) {
            sender.sendMessage(Messages.mm(" <yellow>/br <cmd></yellow> <dark_gray>-</dark_gray> <gray><desc>",
                    ph("cmd", line[0]), ph("desc", line[1])));
        }
    }

    private void openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, "<red>게임 안에서만 쓸 수 있습니다.");
            return;
        }
        menus.openMain(player);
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

    /** /br 프리셋 <동작> <이름...> (이름에 공백 허용) */
    private void presetAction(LiteralArgumentBuilder<CommandSourceStack> parent, String[] labels, boolean suggestExisting,
                              java.util.function.BiConsumer<CommandSender, String> action) {
        for (String label : labels) {
            var arg = Commands.argument("이름", StringArgumentType.greedyString()).executes(ctx -> {
                action.accept(ctx.getSource().getSender(), StringArgumentType.getString(ctx, "이름"));
                return Command.SINGLE_SUCCESS;
            });
            if (suggestExisting) {
                arg.suggests((ctx, builder) -> {
                    String typed = builder.getRemaining();
                    presets.list().stream().map(p -> p.name()).filter(n -> n.startsWith(typed)).forEach(builder::suggest);
                    return builder.buildFuture();
                });
            }
            parent.then(Commands.literal(label).then(arg));
        }
    }

    private void listPresets(CommandSender sender) {
        var list = presets.list();
        if (list.isEmpty()) {
            Messages.send(sender, "<gray>저장된 프리셋이 없습니다. <white>/br 프리셋 저장 <이름></white>");
            return;
        }
        Messages.send(sender, "<gold>프리셋 <white><count></white>개 <gray>(/br 프리셋 불러오기 <이름>)", ph("count", list.size()));
        for (var preset : list) {
            sender.sendMessage(Messages.mm(" <yellow>- <name>", ph("name", preset.name())));
        }
    }

    private void savePreset(CommandSender sender, String name) {
        try {
            String normalized = PresetNames.normalize(name);
            boolean existed = presets.exists(normalized);
            presets.save(normalized);
            Messages.send(sender, existed ? "<green>'<name>' 프리셋을 현재 설정으로 덮어썼습니다." : "<green>'<name>' 프리셋으로 저장했습니다.",
                    ph("name", normalized));
        } catch (Exception e) {
            Messages.send(sender, "<red><msg>", ph("msg", String.valueOf(e.getMessage())));
        }
    }

    private void loadPreset(CommandSender sender, String name) {
        try {
            presets.load(name.trim());
            Messages.send(sender, "<green>'<name>' 프리셋을 불러왔습니다.", ph("name", name.trim()));
            if (game.state() != GameState.LOBBY || game.isLoading()) {
                Messages.send(sender, "<gold>진행 중인 판에는 적용되지 않고 다음 판부터 적용됩니다.");
            }
        } catch (Exception e) {
            Messages.send(sender, "<red><msg>", ph("msg", String.valueOf(e.getMessage())));
        }
    }

    private void deletePreset(CommandSender sender, String name) {
        Messages.send(sender, presets.delete(name.trim()) ? "<yellow>'<name>' 프리셋을 삭제했습니다." : "<red>'<name>' 프리셋이 없습니다.",
                ph("name", name.trim()));
    }

    private static List<String> boardLabels(StatCategory category) {
        return switch (category) {
            case WINS -> List.of("wins", "승리");
            case KILLS -> List.of("kills", "킬");
            case KD -> List.of("kd", "KD");
        };
    }

    private void boardHelp(CommandSender sender) {
        Messages.send(sender, "<gold>순위판 <gray>(로비 TOP 10 홀로그램)");
        sender.sendMessage(Messages.mm(" <yellow>/br 순위판 <승리|킬|KD></yellow> <dark_gray>-</dark_gray> <gray>지금 위치에 두기(이미 있으면 옮기기)"));
        sender.sendMessage(Messages.mm(" <yellow>/br 순위판 삭제 [승리|킬|KD]</yellow> <dark_gray>-</dark_gray> <gray>없애기"));
    }

    private void placeBoard(CommandSender sender, StatCategory category) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, "<red>게임 안에서만 쓸 수 있습니다.");
            return;
        }
        plugin.leaderboards().place(category, player.getLocation().add(0, 1.8, 0));
        Messages.send(sender, "<green><name> 순위판을 지금 위치에 두었습니다.", ph("name", category.displayName()));
    }

    private void removeBoards(CommandSender sender, StatCategory[] categories) {
        int removed = 0;
        for (StatCategory category : categories) {
            if (plugin.leaderboards().remove(category)) {
                removed++;
            }
        }
        Messages.send(sender, removed > 0 ? "<green>순위판 <count>개를 없앴습니다." : "<gray>없앨 순위판이 없습니다.", ph("count", removed));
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
