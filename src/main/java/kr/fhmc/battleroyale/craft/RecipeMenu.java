package kr.fhmc.battleroyale.craft;

import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.gui.ItemBuilder;
import kr.fhmc.battleroyale.gui.Menu;
import kr.fhmc.battleroyale.gui.MenuManager;
import kr.fhmc.battleroyale.gui.menu.MainMenu;
import kr.fhmc.battleroyale.util.Permissions;
import kr.fhmc.battleroyale.util.Items;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.NamespacedKey;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import java.util.*;
import java.util.function.Consumer;

import static net.kyori.adventure.text.Component.text;
import static net.kyori.adventure.text.format.NamedTextColor.*;

public final class RecipeMenu extends Menu {
    private static final int[] GRID = {10,11,12,19,20,21,28,29,30};
    private final Crafting crafting;
    private final RecipeStore store;
    private final int revision;
    private int page;
    private Formula deleting;
    private Draft draft;
    private ItemStack selected;
    private boolean saving;
    private boolean abilityList;
    private AbilityDraft ability;

    public RecipeMenu(MenuManager menus, Player viewer) {
        super(menus, viewer);
        crafting = game().crafting();
        store = crafting.store();
        revision = store == null ? -1 : store.revision();
    }

    protected String title() { return "<dark_gray>커스텀 조합법 관리"; }
    protected int rows() { return 6; }

    static String phaseName(String phase) {
        return switch (phase) {
            case "PREP" -> "광물 시간";
            case "KILL" -> "킬타임";
            default -> "모든 경기 시간";
        };
    }

    private boolean allowed() {
        return Permissions.canEditSettings(viewer) && game().state() == GameState.LOBBY
                && !game().isLoading() && store != null && store == crafting.store();
    }

    @Override public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (saving || !allowed()) {
            if (event.getRawSlot() == 53) viewer.closeInventory();
            return;
        }
        if (draft != null && !abilityList && event.getClickedInventory() != null && !isTopSlot(event)
                && event.getClick() == ClickType.LEFT) {
            ItemStack item = event.getCurrentItem();
            if (Items.isAdminStar(item) || crafting.marked(item)) {
                viewer.sendMessage(text("관리자 및 능력 아이템은 복사할 수 없습니다. 원본 조합법에서 편집하세요.", RED));
                return;
            }
            if (item != null && !item.getType().isAir()) {
                selected = item.clone();
                refreshSoon();
            }
            return;
        }
        super.handleClick(event);
    }

    private void button(int slot, Material icon, String name, Runnable action, String... lore) {
        set(slot, ItemBuilder.of(icon).name(name).lore(lore).build(), c -> {
            if (c == ClickType.LEFT) {
                action.run();
                refreshSoon();
            }
        });
    }

    protected void draw() {
        closeButton(53);
        if (!allowed()) {
            set(22, ItemBuilder.of(Material.BARRIER).name("편집 불가")
                    .lore("로비에서 설정 권한으로 열어 주세요.", "설정 오류는 서버 로그를 확인하세요.").build());
            return;
        }
        if (deleting != null) {
            Formula target = deleting;
            set(22, ItemBuilder.of(Crafting.result(target)).name(text(target.name(), GOLD)).build());
            button(30, Material.RED_CONCRETE, "영구 삭제 확인", () -> save(y -> y.set(target.id(), null)));
            button(32, Material.LIME_CONCRETE, "취소", () -> deleting = null);
        } else if (draft != null && abilityList) {
            if (ability == null) abilities(draft);
            else abilityEditor(draft, ability);
        } else if (draft != null) {
            edit(draft);
        } else {
            list();
        }
    }

    private void list() {
        List<Formula> entries = store.entries();
        page = Math.min(page, Math.max(0, (entries.size() - 1) / 45));
        int slot = 0;
        for (Formula f : entries.stream().skip(page * 45L).limit(45).toList()) {
            set(slot++, ItemBuilder.of(Crafting.result(f)).name(text(f.name(), f.enabled() ? GREEN : GRAY))
                    .lore(f.enabled() ? "<green>사용 중" : "<red>사용 안 함", "좌클릭 수정 • 우클릭 켜기/끄기",
                            "Shift + 우클릭 삭제 확인").build(), click -> {
                switch (click) {
                    case LEFT -> draft = new Draft(f);
                    case RIGHT -> save(y -> y.set(f.id() + ".enabled", !f.enabled()));
                    case SHIFT_RIGHT -> deleting = f;
                    default -> { return; }
                }
                refreshSoon();
            });
        }
        if (page > 0) button(45, Material.ARROW, "이전", () -> page--);
        backButton(46, () -> new MainMenu(menus, viewer));
        button(49, Material.EMERALD, "새 조합법", () -> draft = new Draft(null));
        if (entries.size() > (page + 1) * 45) button(52, Material.ARROW, "다음", () -> page++);
    }

    private void input(int slot, Material icon, String label, String value, int max, Consumer<String> change) {
        ItemStack display = ItemBuilder.of(icon).name(label).build();
        display.lore(List.of(text(value, YELLOW), text("좌클릭으로 입력", GRAY)));
        // 입력 내용은 서식으로 해석하지 않습니다.
        set(slot, display, click -> {
            if (click == ClickType.LEFT) menus.input(viewer, label + " 입력 (최대 " + max + "자)", s -> {
                if (s.isBlank() || s.length() > max) return "입력 길이를 확인하세요.";
                change.accept(s);
                return null;
            }, this);
        });
    }

    private void edit(Draft d) {
        set(4, ItemBuilder.of(selected == null ? ItemStack.of(Material.HOPPER) : selected)
                .name("선택한 아이템").lore("가방 아이템을 좌클릭하거나 여기를 눌러 입력",
                        "왼쪽 3×3 재료 또는 오른쪽 결과 칸 클릭", "우클릭으로 칸 지우기 • 실제 아이템 소모 없음").build(), click -> {
            if (click == ClickType.LEFT) choose();
        });
        for (int i = 0; i < 9; i++) {
            int index = i;
            String type = d.grid.get(i);
            set(GRID[i], type.isEmpty() ? empty("재료") : ItemStack.of(Material.valueOf(type)), click -> {
                if (click == ClickType.RIGHT) d.grid.set(index, "");
                else if (click == ClickType.LEFT) {
                    if (selected == null) { choose(); return; }
                    d.grid.set(index, selected.getType().name());
                }
                refreshSoon();
            });
        }
        set(24, d.out == null ? empty("결과물") : d.out.clone(), click -> {
            if (click == ClickType.RIGHT) d.out = null;
            else if (click == ClickType.LEFT) {
                if (selected == null) { choose(); return; }
                d.out = selected.clone();
            }
            refreshSoon();
        });
        input(14, Material.NAME_TAG, "도감 이름", d.name, 32, s -> d.name = s);
        input(15, Material.PAPER, "설명 (삭제는 -)", d.description, 80, s -> d.description = s.equals("-") ? "" : s);
        input(16, Material.BOOKSHELF, "분류", d.category, 20, s -> d.category = s);
        button(23, Material.CRAFTING_TABLE, d.fixed ? "모양 고정" : "순서 자유", () -> d.fixed = !d.fixed,
                "재료는 일반 아이템 종류만 비교합니다.");
        button(25, Material.CLOCK, phaseName(d.phase), () -> d.phase = switch (d.phase) {
            case "ALL" -> "PREP"; case "PREP" -> "KILL"; default -> "ALL";
        });
        button(32, Material.COMPARATOR, "개인 한도 " + d.limit, () -> number("개인별 경기당 제작 횟수", 9999, n -> d.limit = n));
        button(33, Material.CHEST, "결과 수량 " + (d.out == null ? 0 : d.out.getAmount()), () -> {
            if (d.out != null) number("결과 수량", d.out.getMaxStackSize(), n -> d.out.setAmount(n));
        });
        button(34, Material.LEVER, d.enabled ? "사용 중" : "사용 안 함", () -> d.enabled = !d.enabled);
        button(38, Material.ANVIL, "결과물 이름", () -> {
            if (d.out == null) { viewer.sendMessage(text("결과물을 먼저 배치하세요.", RED)); return; }
            menus.input(viewer, "결과물 이름 입력 (기본값 복원은 -)", s -> {
                if (s.isBlank() || s.length() > 40) return "1~40자로 입력하세요.";
                d.out.editMeta(meta -> meta.displayName(s.equals("-") ? null : text(s, AQUA)));
                return null;
            }, this);
        });
        button(40, Material.ENCHANTED_BOOK, "결과물 마법 부여", () -> {
            if (d.out == null) { viewer.sendMessage(text("결과물을 먼저 배치하세요.", RED)); return; }
            menus.input(viewer, "마법 ID와 레벨 입력 (예: sharpness 2, 제거는 sharpness 0)", s -> {
                String[] parts = s.split("\\s+");
                if (parts.length != 2 || !parts[0].matches("[a-z0-9_]+") || !parts[1].matches("[0-9]{1,3}"))
                    return "예시처럼 입력하세요.";
                var enchant = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
                        .get(NamespacedKey.minecraft(parts[0]));
                if (enchant == null) return "알 수 없는 마법입니다.";
                int level = Integer.parseInt(parts[1]);
                if (level == 0) d.out.removeEnchantment(enchant);
                else {
                    if (level > enchant.getMaxLevel() || !enchant.canEnchantItem(d.out)
                            || d.out.getEnchantments().keySet().stream()
                                .anyMatch(other -> !other.equals(enchant) && other.conflictsWith(enchant)))
                        return "레벨이나 아이템, 다른 마법과의 호환성을 확인하세요.";
                    d.out.addEnchantment(enchant, level);
                }
                return null;
            }, this);
        }, "예: sharpness 2", "레벨 0으로 제거");
        button(42, Material.NETHER_STAR, "특수 능력 " + d.abilities.size() + "/" + Ability.MAX,
                () -> abilityList = true, "조건 · 효과 · 확률 · 세기 · 지속 시간 · 쿨타임");
        button(45, Material.ARROW, "저장하지 않고 돌아가기", () -> { draft = null; selected = null; });
        button(49, Material.LIME_CONCRETE, "저장 및 적용", () -> {
            if (d.out == null || d.name.isBlank() || Formula.counts(d.grid).isEmpty()) {
                viewer.sendMessage(text("도감 이름, 재료, 결과물을 모두 지정하세요.", RED));
                return;
            }
            save(d::write);
        });
    }

    private void abilities(Draft d) {
        for (int i = 0; i < d.abilities.size(); i++) {
            int index = i;
            Ability rule = d.abilities.get(i);
            button(19 + i * 2, Material.ENCHANTED_BOOK, (i + 1) + ". " + rule.effect().label,
                    () -> ability = new AbilityDraft(index, rule), rule.summary(), "클릭하여 수정 또는 삭제");
        }
        if (d.abilities.size() < Ability.MAX) {
            button(40, Material.EMERALD, "능력 추가", () -> ability = new AbilityDraft(d.abilities.size(),
                    new Ability(Ability.Trigger.USE, Ability.Effect.HEAL, 100, 2, 5, 10)));
        }
        button(45, Material.ARROW, "조합법 편집으로", () -> abilityList = false, "조합법 저장 버튼을 눌러야 반영됩니다.");
    }

    private void abilityEditor(Draft d, AbilityDraft a) {
        Material[] icons = {Material.IRON_SWORD, Material.SHIELD, Material.STICK, Material.IRON_BOOTS,
                Material.IRON_PICKAXE, Material.SKELETON_SKULL, Material.BOW};
        for (var trigger : Ability.Trigger.values()) {
            button(1 + trigger.ordinal(), icons[trigger.ordinal()],
                    (a.trigger == trigger ? "<green>✓ " : "") + trigger.label, () -> {
                a.trigger = trigger;
                if (!a.effect.supports(trigger)) a.effect = Ability.Effect.HEAL;
            }, "발동 조건 선택");
        }
        int slot = 10;
        for (var effect : Ability.Effect.values()) {
            if (!effect.supports(a.trigger)) continue;
            if (slot % 9 == 8) slot += 2;
            boolean selectedEffect = effect == a.effect;
            button(slot++, selectedEffect ? Material.LIME_DYE : Material.BOOK,
                    (selectedEffect ? "<green>✓ " : "") + effect.label, () -> {
                a.effect = effect;
                a.power = Math.min(a.power, effect.max);
            }, effect.hint());
        }
        button(37, Material.TARGET, "확률 " + a.chance + "%", () -> number("발동 확률 (%)", 100, n -> a.chance = n));
        if (a.effect.max > 1) button(39, Material.BLAZE_POWDER, "세기 " + a.power,
                () -> number("세기", a.effect.max, n -> a.power = n), a.effect.hint());
        if (a.effect.timed) button(41, Material.CLOCK, "지속 " + a.duration + "초",
                () -> number("지속 시간 (초)", 300, n -> a.duration = n));
        button(43, Material.REPEATER, "쿨타임 " + a.cooldown + "초",
                () -> number("쿨타임 (초)", 0, 3600, n -> a.cooldown = n));
        button(45, Material.ARROW, "변경 취소", () -> ability = null);
        button(49, Material.LIME_CONCRETE, "능력 적용", () -> {
            if (a.index == d.abilities.size()) d.abilities.add(a.rule());
            else d.abilities.set(a.index, a.rule());
            ability = null;
        }, a.rule().summary(), "목록에서 돌아가 조합법을 저장하세요.");
        if (a.index < d.abilities.size()) button(51, Material.RED_CONCRETE, "이 능력 삭제", () -> {
            d.abilities.remove(a.index);
            ability = null;
        }, "조합법 저장 전에는 취소할 수 있습니다.");
    }

    private static final class AbilityDraft {
        final int index;
        Ability.Trigger trigger;
        Ability.Effect effect;
        int chance, power, duration, cooldown;

        AbilityDraft(int index, Ability a) {
            this.index = index;
            trigger = a.trigger();
            effect = a.effect();
            chance = a.chance();
            power = a.power();
            duration = a.duration();
            cooldown = a.cooldown();
        }

        Ability rule() { return new Ability(trigger, effect, chance, power, duration, cooldown); }
    }

    private ItemStack empty(String label) {
        return ItemBuilder.of(Material.WHITE_STAINED_GLASS_PANE).name(label).lore("선택 후 좌클릭 배치").build();
    }

    private void choose() {
        menus.input(viewer, "영문 아이템 ID를 입력하세요. 예: iron_ingot", s -> {
            Material type = Material.matchMaterial(s);
            if (type == null || type.isAir() || !type.isItem()) return "아이템 ID를 확인하세요.";
            selected = ItemStack.of(type);
            return null;
        }, this);
    }

    private void number(String label, int max, Consumer<Integer> change) {
        number(label, 1, max, change);
    }

    private void number(String label, int min, int max, Consumer<Integer> change) {
        menus.input(viewer, label + " (" + min + "~" + max + ")", s -> {
            try {
                int n = Integer.parseInt(s);
                if (n >= min && n <= max) { change.accept(n); return null; }
            } catch (NumberFormatException ignored) { }
            return min + "~" + max + " 사이의 정수를 입력하세요.";
        }, this);
    }

    private void save(Consumer<YamlConfiguration> change) {
        if (!allowed() || saving) return;
        saving = true;
        try {
            store.change(revision, change, crafting::install);
            viewer.sendMessage(text("조합법을 저장하고 적용했습니다.", GREEN));
            menus.open(new RecipeMenu(menus, viewer));
        } catch (Exception error) {
            saving = false;
            viewer.sendMessage(text("저장 실패 • " + error.getMessage(), RED));
        }
    }

    private static final class Draft {
        final String id;
        final List<Ability> abilities = new ArrayList<>();
        final List<String> grid = new ArrayList<>(Collections.nCopies(9, ""));
        String name = "", category = "일반", description = "", phase = "ALL";
        boolean enabled = true, fixed;
        int limit = 1;
        ItemStack out;
        Draft(Formula f) {
            id = f == null ? "custom_" + UUID.randomUUID().toString().replace("-", "") : f.id();
            if (f == null) return;
            name = f.name();
            abilities.addAll(f.abilities());
            category = f.category();
            description = f.description();
            phase = f.phase();
            enabled = f.enabled();
            limit = f.limit();
            out = Crafting.result(f);
            fixed = !f.grid().isEmpty();
            if (fixed) Collections.copy(grid, f.grid());
            else {
                int i = 0;
                for (var e : f.needs().entrySet())
                    for (int j = 0; j < e.getValue(); j++) grid.set(i++, e.getKey());
            }
        }

        void write(YamlConfiguration yaml) {
            var row = yaml.createSection(id);
            row.set("name", name);
            Ability.write(row, abilities);
            row.set("category", category);
            row.set("description", description);
            row.set("phase", phase);
            row.set("enabled", enabled);
            row.set("limit", limit);
            row.set("result", out.getType().name());
            row.set("amount", out.getAmount());
            if (!out.isSimilar(ItemStack.of(out.getType())))
                row.set("output", Base64.getEncoder().encodeToString(out.serializeAsBytes()));
            if (fixed) row.set("grid", grid);
            row.createSection("ingredients", Formula.counts(grid));
        }
    }
}
