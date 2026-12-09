package kr.fhmc.battleroyale.modifier;

import kr.fhmc.battleroyale.game.GameManager;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.util.List;

/**
 * 특수 규칙(모디파이어) 하나.
 * <p>
 * 새 규칙 추가 방법:
 * <ol>
 *   <li>이 클래스를 상속해 id·이름·아이콘·설명을 정하고, 필요한 시점 메서드나 @EventHandler를 구현합니다.</li>
 *   <li>{@link ModifierManager} 생성자에서 {@code register(new 새규칙())} 한 줄을 추가합니다.</li>
 * </ol>
 * 켜진 규칙은 판이 시작될 때 이벤트 리스너로 등록되고, 판이 끝나면 해제됩니다.
 * 따라서 @EventHandler 안에서는 "게임 중인지"를 다시 확인할 필요가 거의 없습니다(게임 월드인지만 확인).
 */
public abstract class Modifier implements Listener {

    protected GameManager game;
    protected Plugin plugin;

    final void bind(GameManager game, Plugin plugin) {
        this.game = game;
        this.plugin = plugin;
    }

    /** 설정 파일에 저장되는 고유 이름(영문 소문자) */
    public abstract String id();

    /** 메뉴에 보일 이름 */
    public abstract String displayName();

    /** 메뉴 아이콘 */
    public abstract Material icon();

    /** 메뉴 설명 */
    public abstract List<String> description();

    /** 광물 시간 시작(게임 월드 준비 직후) */
    public void onStart(World world) {
    }

    /** 킬타임 시작 */
    public void onKillStart(World world) {
    }

    /** 게임 진행 중 매초(일시정지 중에는 호출되지 않음) */
    public void onSecond() {
    }

    /** 판 종료(로비로 돌아갈 때) */
    public void onEnd() {
    }

    /** 참가자가 게임을 시작하거나 부활할 때 개인 효과 적용 */
    public void applyTo(Player player) {
    }

    protected final boolean isGameWorld(World world) {
        return game.worlds().isGameWorld(world);
    }
}
