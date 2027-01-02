package kr.fhmc.battleroyale.gui;

import kr.fhmc.battleroyale.config.GameSettings;
import kr.fhmc.battleroyale.game.GameManager;
import kr.fhmc.battleroyale.game.GameState;
import kr.fhmc.battleroyale.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

import static kr.fhmc.battleroyale.util.Messages.ph;

/**
 * 상자 인벤토리 기반 메뉴의 기본 클래스.
 * 하위 클래스는 {@link #draw()}에서 {@link #set} 계열 메서드로 버튼을 배치합니다.
 * 설정이 바뀌면 열린 메뉴가 자동으로 다시 그려집니다.
 */
public abstract class Menu implements InventoryHolder {

    /** 클릭 처리 */
    @FunctionalInterface
    public interface ClickHandler {
        void onClick(ClickType click);
    }

    private static final ItemStack FILLER = ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();

    protected final MenuManager menus;
    protected final Player viewer;
    private final Map<Integer, ClickHandler> handlers = new HashMap<>();
    private Inventory inventory;
    private ItemStack[] pending;

    protected Menu(MenuManager menus, Player viewer) {
        this.menus = menus;
        this.viewer = viewer;
    }

    /** 창 제목(MiniMessage) */
    protected abstract String title();

    /** 줄 수(1~6) */
    protected abstract int rows();

    /** 버튼 배치 */
    protected abstract void draw();

    /** true면 1초마다 다시 그립니다(상태 표시용). */
    public boolean liveRefresh() {
        return false;
    }

    /** 설정 변경 시 전체를 다시 그리고, 주기 갱신은 메뉴별로 필요한 부분만 처리할 수 있습니다. */
    protected void refreshLive() {
        render();
    }

    /** 플레이어가 아이템을 자유롭게 넣고 뺄 수 있는 칸인지(지급품 편집기 전용) */
    public boolean isEditableSlot(int slot) {
        return false;
    }

    /** 편집 가능한 칸이 있는 메뉴인지 */
    public boolean hasEditableSlots() {
        return false;
    }

    /** 처음 열 때 한 번(그리기 전에) 호출됩니다. */
    protected void onFirstOpen(Inventory inventory) {
    }

    /** 창이 닫힐 때 */
    public void onClose() {
    }

    public Player viewer() {
        return viewer;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    // ───────────────────────── 열기/그리기 ─────────────────────────

    /** 메뉴를 바로 엽니다. 이벤트 처리 중에는 {@link MenuManager#open(Menu)}를 쓰세요. */
    final void openNow() {
        inventory = Bukkit.createInventory(this, rows() * 9, Messages.mm(title()));
        onFirstOpen(inventory);
        render();
        viewer.openInventory(inventory);
    }

    /** 버튼을 다시 그립니다. 편집 가능한 칸은 건드리지 않습니다. */
    public final void render() {
        if (inventory == null) {
            return;
        }
        handlers.clear();
        pending = new ItemStack[rows() * 9];
        draw();
        for (int i = 0; i < pending.length; i++) {
            if (isEditableSlot(i)) {
                continue;
            }
            inventory.setItem(i, pending[i] != null ? pending[i] : FILLER);
        }
    }

    /** 다음 틱에 다시 그립니다(클릭 처리 직후 상태 반영용). */
    protected final void refreshSoon() {
        menus.runNextTick(this::render);
    }

    final void click(int slot, ClickType click) {
        ClickHandler handler = handlers.get(slot);
        if (handler != null) {
            handler.onClick(click);
        }
    }

    /** InventoryClickEvent 처리. 기본은 모든 클릭을 막고 버튼만 실행합니다. */
    public void handleClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (isTopSlot(event)) {
            click(event.getRawSlot(), event.getClick());
        }
    }

    /** 위쪽(메뉴) 창의 칸을 눌렀는지 */
    protected static boolean isTopSlot(InventoryClickEvent event) {
        return event.getRawSlot() >= 0 && event.getRawSlot() < event.getView().getTopInventory().getSize();
    }

    // ───────────────────────── 배치 도우미 ─────────────────────────

    protected final void set(int slot, ItemStack icon) {
        pending[slot] = icon;
    }

    protected final void set(int slot, ItemStack icon, ClickHandler handler) {
        pending[slot] = icon;
        handlers.put(slot, handler);
    }

    protected final void backButton(int slot, Supplier<Menu> target) {
        set(slot, ItemBuilder.of(Material.ARROW).name("<yellow>뒤로").build(), click -> {
            playClick();
            menus.open(target.get());
        });
    }

    protected final void closeButton(int slot) {
        set(slot, ItemBuilder.of(Material.BARRIER).name("<red>닫기").build(), click -> viewer.closeInventory());
    }

    /** 아직 구현되지 않은 기능 칸 */
    protected final void lockedButton(int slot, Material icon, String name, String stage) {
        set(slot, ItemBuilder.of(icon).name("<dark_gray>" + name + " 🔒").lore("<dark_gray>" + stage + "에서 추가 예정입니다.").build(),
                click -> Messages.send(viewer, "<gray><name>은(는) <stage>에서 추가됩니다.", ph("name", name), ph("stage", stage)));
    }

    /**
     * 숫자 설정 버튼. 좌/우클릭으로 증감, Shift로 크게, Q로 채팅 입력.
     *
     * @param display 현재 값 표시 방법(null이면 spec.format)
     */
    protected final void numberButton(int slot, Material icon, String name, List<String> description, NumberSpec spec,
                                      DoubleSupplier getter, DoubleConsumer setter, DoubleFunction<String> display) {
        numberButton(slot,icon,name,description,spec,getter,setter,display,true);
    }

    protected final void numberButton(int slot, Material icon, String name, List<String> description, NumberSpec spec,
                                      DoubleSupplier getter, DoubleConsumer setter, DoubleFunction<String> display, boolean nextRound) {
        double value = getter.getAsDouble();
        List<String> lore = new ArrayList<>(description);
        if (!description.isEmpty()) {
            lore.add("");
        }
        lore.add("현재: <yellow>" + (display != null ? display.apply(value) : spec.format(value)));
        lore.add("<dark_gray>범위: " + spec.format(spec.min()) + " ~ " + spec.format(spec.max()));
        lore.add("");
        lore.add("<white>좌클릭</white> +" + spec.format(spec.step()) + "  <white>우클릭</white> -" + spec.format(spec.step()));
        lore.add("<white>Shift</white>+클릭: ±" + spec.format(spec.bigStep()));
        lore.add("<white><key:key.drop></white> 또는 <white>숫자키</white>: 직접 입력");
        if (nextRound) lore.addAll(nextGameNote());
        set(slot, ItemBuilder.of(icon).name("<gold>" + name).lore(lore).build(), click -> {
            Adjust adjust = adjustOf(click);
            if (adjust == Adjust.INPUT) {
                boolean editingSoup = settings().mode().soup();
                String example = spec.time() ? " <dark_gray>(예: 15분, 1:30, 900)" : "";
                menus.input(viewer, "<gold>" + name + "</gold> 값을 입력하세요. <gray>범위 " + spec.format(spec.min())
                        + " ~ " + spec.format(spec.max()) + example, text -> {
                    try {
                        if (nextRound && editingSoup != settings().mode().soup())
                            return "편집 중인 모드가 바뀌었습니다. 메뉴에서 다시 입력하세요.";
                        setter.accept(spec.parse(text));
                        return null;
                    } catch (IllegalArgumentException e) {
                        return e.getMessage();
                    }
                }, this);
            } else if (adjust != Adjust.NONE) {
                double next = spec.adjust(getter.getAsDouble(), adjust);
                if (next != getter.getAsDouble()) {
                    setter.accept(next);
                    playClick();
                }
            }
        });
    }

    /** 여러 값 중 하나를 고르는 버튼. 좌클릭 다음, 우클릭 이전. */
    protected final <E> void cycleButton(int slot, Material icon, String name, List<String> description, E[] values,
                                         Supplier<E> getter, Consumer<E> setter, Function<E, String> label) {
        E current = getter.get();
        List<String> lore = new ArrayList<>(description);
        if (!description.isEmpty()) {
            lore.add("");
        }
        for (E value : values) {
            lore.add(value.equals(current) ? "<yellow>▶ " + label.apply(value) : "<dark_gray>  " + label.apply(value));
        }
        lore.add("");
        lore.add("<white>좌클릭</white> 다음  <white>우클릭</white> 이전");
        lore.addAll(nextGameNote());
        set(slot, ItemBuilder.of(icon).name("<gold>" + name + ": <yellow>" + label.apply(current)).lore(lore).build(), click -> {
            int index = List.of(values).indexOf(getter.get());
            if (click.isLeftClick()) {
                setter.accept(values[(index + 1) % values.length]);
            } else if (click.isRightClick()) {
                setter.accept(values[(index - 1 + values.length) % values.length]);
            } else {
                return;
            }
            playClick();
        });
    }

    protected final void soupMapButton(int slot) {
        GameSettings s = settings();
        cycleButton(slot, Material.FILLED_MAP, "Soup PvP 전용 맵",
                    List.of("버섯 아레나 · 96×96, 대칭 엄폐물과 중앙 광장", "매 판 새로 생성하며 파밍 상자 설정을 따릅니다."),
                    new Boolean[]{false, true}, () -> s.mode().arena(),
                    value -> { if (s.mode().soup()) s.option("arena", value); },
                    arena -> arena ? "버섯 아레나" : "일반 지형");
    }

    /** 켜기/끄기 버튼 */
    protected final void toggleButton(int slot, Material icon, String name, List<String> description,
                                      BooleanSupplier getter, Consumer<Boolean> setter) {
        boolean on = getter.getAsBoolean();
        List<String> lore = new ArrayList<>(description);
        if (!description.isEmpty()) {
            lore.add("");
        }
        lore.add("현재: " + (on ? "<green>켜짐" : "<red>꺼짐"));
        lore.add("");
        lore.add("<white>클릭</white>: 켜기/끄기");
        lore.addAll(nextGameNote());
        set(slot, ItemBuilder.of(icon).name("<gold>" + name + ": " + (on ? "<green>켜짐" : "<red>꺼짐")).lore(lore).glow(on).build(),
                click -> {
                    setter.accept(!getter.getAsBoolean());
                    playClick();
                });
    }

    /** 게임 진행 중이면 "다음 판부터 적용" 안내 */
    protected final List<String> nextGameNote() {
        if (game().state() != GameState.LOBBY || game().isLoading()) {
            return List.of("", "<gold>※ 진행 중인 판에는 적용되지 않고 다음 판부터 적용됩니다.");
        }
        return List.of();
    }

    protected static Adjust adjustOf(ClickType click) {
        return switch (click) {
            case LEFT -> Adjust.INCREASE;
            case RIGHT -> Adjust.DECREASE;
            case SHIFT_LEFT -> Adjust.INCREASE_BIG;
            case SHIFT_RIGHT -> Adjust.DECREASE_BIG;
            case DROP, CONTROL_DROP, NUMBER_KEY -> Adjust.INPUT; // 버리기 키(키 설정에 따라 다름) 또는 숫자키
            default -> Adjust.NONE;
        };
    }

    protected final void playClick() {
        viewer.playSound(viewer.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.2f);
    }

    protected final void playError() {
        viewer.playSound(viewer.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 1f);
    }

    protected final GameManager game() {
        return menus.game();
    }

    protected final GameSettings settings() {
        return menus.settings();
    }
}
