package kr.fhmc.battleroyale.util;

import org.bukkit.permissions.Permissible;

/** 권한 노드 모음 */
public final class Permissions {

    /** 관리자 전체(아래 두 개를 포함) */
    public static final String ADMIN = "battleroyale.admin";
    /** 게임 제어: 시작, 일시정지, 건너뛰기, 강제 종료 */
    public static final String CONTROL = "battleroyale.admin.control";
    /** 설정 변경: 진행, 맵, 팀, 지급품, 로비 위치, 리로드 */
    public static final String SETTINGS = "battleroyale.admin.settings";

    private Permissions() {
    }

    public static boolean canControl(Permissible p) {
        return p.hasPermission(CONTROL) || p.hasPermission(ADMIN);
    }

    public static boolean canEditSettings(Permissible p) {
        return p.hasPermission(SETTINGS) || p.hasPermission(ADMIN);
    }

    /** 관리자 기능을 하나라도 쓸 수 있는지(관리자 아이템 지급, 메뉴 열기) */
    public static boolean isAdmin(Permissible p) {
        return canControl(p) || canEditSettings(p);
    }
}
