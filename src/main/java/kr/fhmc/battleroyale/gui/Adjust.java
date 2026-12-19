package kr.fhmc.battleroyale.gui;

/** 숫자 설정 버튼을 눌렀을 때의 동작 */
public enum Adjust {
    /** 좌클릭 */
    INCREASE,
    /** 우클릭 */
    DECREASE,
    /** Shift + 좌클릭 */
    INCREASE_BIG,
    /** Shift + 우클릭 */
    DECREASE_BIG,
    /** 버리기 키·숫자키: 입력창으로 직접 입력 */
    INPUT,
    /** 그 밖의 클릭(무시) */
    NONE
}
