package kr.fhmc.battleroyale.craft;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

record Ability(Trigger trigger, Effect effect, int chance, int power, int duration, int cooldown) {
    static final int MAX = 4;

    enum Trigger {
        ATTACK("근접 공격"), HURT("피격"), USE("우클릭"), WEAR("착용 중 매초"),
        MINE("광석 채굴"), KILL("플레이어 처치"), SHOT("투사체 적중");
        final String label;
        Trigger(String label) { this.label = label; }
    }

    enum Effect {
        HEAL("즉시 회복", 20, false), SPEED("신속"), RESISTANCE("저항", 4, true),
        ABSORPTION("흡수"), REGENERATION("재생"), STRENGTH("힘"), JUMP_BOOST("점프 강화"),
        NIGHT_VISION("야간 투시", 1, true), HASTE("성급함"),
        DASH("전방 돌진", 5, false), CLEANSE("해독", 1, false),
        DAMAGE("추가 피해", 20, false), FIRE("발화", 1, true), POISON("중독"),
        SLOWNESS("구속"), DRAIN("흡혈", 20, false), REDUCE("피해 감소", 20, false),
        REFLECT("반사", 20, false), SMELT("자동 제련", 1, false), EXTRA("추가 광물", 5, false);

        final String label;
        final int max;
        final boolean timed;
        Effect(String label) { this(label, 5, true); }
        Effect(String label, int max, boolean timed) {
            this.label = label;
            this.max = max;
            this.timed = timed;
        }

        String hint() {
            return switch (this) {
                case HEAL -> "자신의 체력을 세기만큼 회복 • 2 = 하트 1개";
                case DAMAGE, REDUCE -> "방어 계산 전 피해를 세기만큼 변경 • 2 = 하트 1개";
                case DRAIN -> "적에게 준 피해 범위에서 세기만큼 회복";
                case REFLECT -> "받는 피해 범위에서 세기만큼 반사";
                case FIRE, SLOWNESS, POISON -> "상대에게 적용";
                case DASH -> "바라보는 방향으로 돌진";
                case CLEANSE -> "자신의 중독, 구속, 화상 제거";
                case SMELT -> "제련 가능한 광물을 자동으로 변환";
                case EXTRA -> "첫 드롭 묶음에 세기만큼 추가 • 광석 자체는 제외";
                default -> "자신에게 적용 • 세기는 효과 레벨";
            };
        }

        boolean supports(Trigger t) {
            return switch (this) {
                case DAMAGE, DRAIN -> t == Trigger.ATTACK || t == Trigger.SHOT;
                case FIRE, POISON, SLOWNESS -> t == Trigger.ATTACK || t == Trigger.SHOT || t == Trigger.HURT;
                case REDUCE, REFLECT -> t == Trigger.HURT;
                case EXTRA, SMELT -> t == Trigger.MINE;
                case DASH -> t == Trigger.USE;
                default -> true;
            };
        }
    }

    Ability {
        if (trigger == null || effect == null || !effect.supports(trigger)
                || chance < 1 || chance > 100 || power < 1 || power > effect.max
                || duration < 1 || duration > 300 || cooldown < 0 || cooldown > 3600)
            throw new IllegalArgumentException("능력 조건 또는 수치가 잘못되었습니다.");
    }

    String summary() {
        return trigger.label + " • " + effect.label + (effect.max > 1 ? " " + power : "")
                + (effect.timed ? " (" + duration + "초)" : "") + " • " + chance + "% • 대기 " + cooldown + "초";
    }

    double bounded(double damage, double health) {
        return Math.max(0, Math.min(power, Math.min(health, damage)));
    }

    static boolean pvpAllowed(boolean killTime, boolean self, boolean sameTeam, boolean friendlyFire) {
        return killTime && !self && (!sameTeam || friendlyFire);
    }

    static List<Ability> read(ConfigurationSection row) {
        if (!row.contains("abilities")) return List.of();
        var section = row.getConfigurationSection("abilities");
        if (section == null || section.getKeys(false).size() > MAX)
            throw new IllegalArgumentException("능력은 최대 " + MAX + "개까지 설정할 수 있습니다.");
        List<Ability> rules = new ArrayList<>();
        for (String key : section.getKeys(false)) {
            var a = section.getConfigurationSection(key);
            if (a == null) throw new IllegalArgumentException("능력 형식 오류");
            for (String field : List.of("chance", "power", "duration", "cooldown"))
                if (a.contains(field) && !a.isInt(field)) throw new IllegalArgumentException("능력 수치는 정수만 허용됩니다.");
            rules.add(new Ability(Trigger.valueOf(a.getString("trigger", "")),
                    Effect.valueOf(a.getString("effect", "")), a.getInt("chance", 100),
                    a.getInt("power", 1), a.getInt("duration", 5), a.getInt("cooldown", 10)));
        }
        return List.copyOf(rules);
    }

    static void write(ConfigurationSection row, List<Ability> rules) {
        row.set("abilities", null);
        for (int i = 0; i < rules.size(); i++) {
            var a = rules.get(i);
            var section = row.createSection("abilities.slot" + (i + 1));
            section.set("trigger", a.trigger.name());
            section.set("effect", a.effect.name());
            section.set("chance", a.chance);
            section.set("power", a.power);
            section.set("duration", a.duration);
            section.set("cooldown", a.cooldown);
        }
    }
}
