package kr.fhmc.battleroyale.config;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/** 팀 색상(채팅 색 16가지)과 메뉴에 보여줄 양털 */
public enum TeamColor {
    RED("빨강", NamedTextColor.RED, Material.RED_WOOL),
    BLUE("파랑", NamedTextColor.BLUE, Material.BLUE_WOOL),
    GREEN("초록", NamedTextColor.GREEN, Material.LIME_WOOL),
    YELLOW("노랑", NamedTextColor.YELLOW, Material.YELLOW_WOOL),
    AQUA("하늘", NamedTextColor.AQUA, Material.LIGHT_BLUE_WOOL),
    LIGHT_PURPLE("분홍", NamedTextColor.LIGHT_PURPLE, Material.MAGENTA_WOOL),
    GOLD("주황", NamedTextColor.GOLD, Material.ORANGE_WOOL),
    WHITE("하양", NamedTextColor.WHITE, Material.WHITE_WOOL),
    DARK_GREEN("진초록", NamedTextColor.DARK_GREEN, Material.GREEN_WOOL),
    DARK_AQUA("청록", NamedTextColor.DARK_AQUA, Material.CYAN_WOOL),
    DARK_PURPLE("보라", NamedTextColor.DARK_PURPLE, Material.PURPLE_WOOL),
    DARK_RED("진빨강", NamedTextColor.DARK_RED, Material.BROWN_WOOL),
    GRAY("회색", NamedTextColor.GRAY, Material.LIGHT_GRAY_WOOL),
    DARK_BLUE("남색", NamedTextColor.DARK_BLUE, Material.BLUE_WOOL),
    DARK_GRAY("진회색", NamedTextColor.DARK_GRAY, Material.GRAY_WOOL),
    BLACK("검정", NamedTextColor.BLACK, Material.BLACK_WOOL);

    private final String displayName;
    private final NamedTextColor textColor;
    private final Material wool;

    TeamColor(String displayName, NamedTextColor textColor, Material wool) {
        this.displayName = displayName;
        this.textColor = textColor;
        this.wool = wool;
    }

    public String displayName() {
        return displayName;
    }

    public NamedTextColor textColor() {
        return textColor;
    }

    public Material wool() {
        return wool;
    }

    /** MiniMessage 색 태그(예: "<red>") */
    public String tag() {
        return "<" + textColor + ">";
    }
}
