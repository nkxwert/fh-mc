#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────
#  테스트용 로컬 Paper 서버 실행 스크립트
#
#  1) 플러그인을 빌드하고
#  2) gradle.properties의 Paper 버전(최신 빌드)을 run/ 폴더에 내려받은 뒤
#  3) 플러그인을 run/plugins/ 에 복사하고 서버를 켭니다.
#
#  사용법:  ./scripts/run-server.sh
#  환경 변수:
#    MEMORY=4G          서버 메모리 (기본 4G)
#    ONLINE_MODE=false  정품 인증 끄기 (같은 PC에서 여러 클라이언트로 테스트할 때)
#    SKIP_BUILD=1       빌드 생략
#    JAVA_BIN=/경로/java   사용할 java (Java 25 이상 필요)
# ─────────────────────────────────────────────────────────────
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN_DIR="$ROOT/run"
MEMORY="${MEMORY:-4G}"
ONLINE_MODE="${ONLINE_MODE:-true}"

prop() { grep -E "^$1=" "$ROOT/gradle.properties" | cut -d= -f2- | tr -d '[:space:]'; }
PAPER_VERSION="$(prop paperServerVersion)"
PLUGIN_NAME="$(prop pluginName)"

# ── Java 25 찾기 ───────────────────────────────────────────
java_major() { "$1" -version 2>&1 | grep -m1 -oE 'version "[0-9]+' | grep -oE '[0-9]+$'; }
find_java() {
    local candidates=()
    [[ -n "${JAVA_BIN:-}" ]] && candidates+=("$JAVA_BIN")
    [[ -n "${JAVA_HOME:-}" ]] && candidates+=("$JAVA_HOME/bin/java")
    command -v java >/dev/null 2>&1 && candidates+=("$(command -v java)")
    # Gradle 툴체인이 자동으로 내려받은 JDK
    for d in "$HOME"/.gradle/jdks/*/; do [[ -x "$d/bin/java" ]] && candidates+=("$d/bin/java"); done
    for c in "${candidates[@]}"; do
        local v; v="$(java_major "$c" || true)"
        if [[ -n "$v" && "$v" -ge 25 ]]; then echo "$c"; return 0; fi
    done
    return 1
}
JAVA="$(find_java)" || {
    echo "[오류] Java 25 이상을 찾지 못했습니다. JAVA_BIN 또는 JAVA_HOME을 지정하거나,"
    echo "       먼저 ./gradlew build 를 한 번 실행하면 Gradle이 JDK 25를 내려받습니다."
    exit 1
}
echo "[정보] Java: $JAVA"

# ── 1. 플러그인 빌드 ───────────────────────────────────────
if [[ "${SKIP_BUILD:-0}" != "1" ]]; then
    echo "[정보] 플러그인 빌드 중..."
    (cd "$ROOT" && ./gradlew build -q)
fi
JAR="$(ls -t "$ROOT"/build/libs/"$PLUGIN_NAME"-*.jar 2>/dev/null | head -1 || true)"
[[ -f "$JAR" ]] || { echo "[오류] 플러그인 jar가 없습니다. ./gradlew build 를 확인하세요."; exit 1; }

# ── 2. Paper 내려받기 ──────────────────────────────────────
mkdir -p "$RUN_DIR/plugins"
API="https://fill.papermc.io/v3/projects/paper/versions/$PAPER_VERSION/builds/latest"
UA="fh-mc-run-script"
INFO="$(curl -fsSL -H "User-Agent: $UA" "$API")" || { echo "[오류] Paper 빌드 정보를 가져오지 못했습니다: $API"; exit 1; }
BUILD_ID="$(echo "$INFO" | grep -oE '"id":[0-9]+' | head -1 | cut -d: -f2)"
CHANNEL="$(echo "$INFO" | grep -oE '"channel":"[A-Z]+"' | head -1 | cut -d'"' -f4)"
URL="$(echo "$INFO" | grep -oE '"url":"[^"]+\.jar"' | head -1 | cut -d'"' -f4)"
SHA="$(echo "$INFO" | grep -oE '"sha256":"[0-9a-f]+"' | head -1 | cut -d'"' -f4)"
PAPER_JAR="$RUN_DIR/paper-$PAPER_VERSION-$BUILD_ID.jar"
[[ "$CHANNEL" != "STABLE" ]] && echo "[경고] Paper $PAPER_VERSION 최신 빌드가 안정 버전이 아닙니다($CHANNEL)."

if [[ ! -f "$PAPER_JAR" ]]; then
    echo "[정보] Paper $PAPER_VERSION 빌드 $BUILD_ID 내려받는 중..."
    rm -f "$RUN_DIR"/paper-*.jar
    curl -fL -H "User-Agent: $UA" -o "$PAPER_JAR.part" "$URL"
    if [[ -n "$SHA" ]]; then
        echo "$SHA  $PAPER_JAR.part" | sha256sum -c --quiet - || { echo "[오류] 체크섬이 맞지 않습니다."; rm -f "$PAPER_JAR.part"; exit 1; }
    fi
    mv "$PAPER_JAR.part" "$PAPER_JAR"
fi

# ── 3. 플러그인 복사, 기본 설정 ────────────────────────────
rm -f "$RUN_DIR"/plugins/"$PLUGIN_NAME"-*.jar
cp "$JAR" "$RUN_DIR/plugins/"
echo "eula=true" > "$RUN_DIR/eula.txt"
if [[ ! -f "$RUN_DIR/server.properties" ]]; then
    cat > "$RUN_DIR/server.properties" <<PROPS
motd=배틀로얄 테스트 서버
online-mode=$ONLINE_MODE
spawn-protection=0
max-players=50
view-distance=10
PROPS
else
    sed -i "s/^online-mode=.*/online-mode=$ONLINE_MODE/" "$RUN_DIR/server.properties"
fi

echo "[정보] 서버를 시작합니다. (종료: 콘솔에 stop 입력)"
cd "$RUN_DIR"
# 한글 파일 이름(프리셋)을 위해 로케일이 없으면 UTF-8로 지정
export LANG="${LANG:-C.UTF-8}"
exec "$JAVA" -Xms1G -Xmx"$MEMORY" -XX:+UseG1GC -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "$(basename "$PAPER_JAR")" --nogui
