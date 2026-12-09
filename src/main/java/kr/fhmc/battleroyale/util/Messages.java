package kr.fhmc.battleroyale.util;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;

import java.time.Duration;

/**
 * 게임 내 메시지 출력 도우미.
 * 모든 문구는 MiniMessage 형식(<red>, <bold> 등)으로 작성합니다.
 */
public final class Messages {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    /** 채팅 메시지 앞에 붙는 머리말 */
    public static final String PREFIX = "<gradient:#ff5555:#ffaa00><bold>배틀로얄</bold></gradient> <dark_gray>»</dark_gray> <gray>";

    private Messages() {
    }

    /** MiniMessage 문자열을 컴포넌트로 변환합니다. */
    public static Component mm(String text, TagResolver... resolvers) {
        return MM.deserialize(text, resolvers);
    }

    /** 머리말을 붙여 한 사람(또는 명령어 실행자)에게 보냅니다. */
    public static void send(Audience to, String text, TagResolver... resolvers) {
        to.sendMessage(mm(PREFIX + text, resolvers));
    }

    /** 머리말을 붙여 서버 전체(콘솔 포함)에 알립니다. */
    public static void broadcast(String text, TagResolver... resolvers) {
        Bukkit.getServer().sendMessage(mm(PREFIX + text, resolvers));
    }

    /** 화면 가운데 제목을 보여줍니다. */
    public static void title(Audience to, String title, String subtitle, TagResolver... resolvers) {
        to.showTitle(Title.title(mm(title, resolvers), mm(subtitle, resolvers),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(700))));
    }

    /** 문자열 치환자. 사용자 입력(이름 등)은 태그로 해석되지 않게 그대로 넣습니다. */
    /** 플레이어 이름 등 외부 문자열을 MiniMessage 문장에 그대로 넣을 때 태그로 해석되지 않게 합니다. */
    public static String plainSafe(String text) {
        return MM.escapeTags(text);
    }

    public static TagResolver ph(String key, Object value) {
        return Placeholder.unparsed(key, String.valueOf(value));
    }

    /** 컴포넌트 치환자 */
    public static TagResolver ph(String key, Component value) {
        return Placeholder.component(key, value);
    }
}
