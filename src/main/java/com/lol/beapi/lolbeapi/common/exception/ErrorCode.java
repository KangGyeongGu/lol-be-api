package com.lol.beapi.lolbeapi.common.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    // 1. 서버 에러
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "요청 검증에 실패했습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다."),
    CONCURRENT_REQUEST(HttpStatus.CONFLICT, "동시 요청이 처리 중입니다. 잠시 후 다시 시도해주세요."),

    // 2. 인증
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다."),
    ALREADY_CONNECTED(HttpStatus.CONFLICT, "이미 다른 세션에서 접속 중입니다."),

    // 3. 도메인
    INSUFFICIENT_COIN(HttpStatus.BAD_REQUEST, "코인이 부족합니다."),

    // 4. 방 도메인
    ROOM_NOT_FOUND(HttpStatus.NOT_FOUND, "방을 찾을 수 없습니다."),
    ROOM_FULL(HttpStatus.BAD_REQUEST, "방이 가득 찼습니다."),
    KICKED_USER(HttpStatus.FORBIDDEN, "강퇴된 유저는 다시 입장할 수 없습니다."),
    PLAYER_NOT_IN_ROOM(HttpStatus.BAD_REQUEST, "해당 유저는 이 방에 참여하고 있지 않습니다."),
    NOT_HOST(HttpStatus.FORBIDDEN, "호스트만 수행할 수 있는 동작입니다."),
    CANNOT_KICK_SELF(HttpStatus.BAD_REQUEST, "자기 자신을 강퇴할 수 없습니다."),
    NOT_ALL_READY(HttpStatus.BAD_REQUEST, "모든 참가자가 READY 상태여야 합니다."),
    NOT_ENOUGH_PLAYERS(HttpStatus.BAD_REQUEST, "게임을 시작하려면 참가자가 2명 이상이어야 합니다."),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "유효하지 않은 커서입니다."),
    ALREADY_IN_ROOM(HttpStatus.CONFLICT, "이미 참여 중인 방이 있습니다."),
    ALREADY_IN_GAME(HttpStatus.CONFLICT, "이미 진행 중인 게임에 참여하고 있습니다."),

    // 5. 공통
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근 권한이 없습니다."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "요청하신 리소스를 찾을 수 없습니다."),

    // 6. 게임 도메인
    GAME_NOT_FOUND(HttpStatus.NOT_FOUND, "게임을 찾을 수 없습니다."),
    GAME_ALREADY_FINISHED(HttpStatus.BAD_REQUEST, "이미 종료된 게임입니다."),
    INVALID_STAGE_ACTION(HttpStatus.BAD_REQUEST, "현재 스테이지에서 허용되지 않은 동작입니다."),
    GAME_NOT_IN_PLAY(HttpStatus.BAD_REQUEST, "PLAY 단계에서만 가능한 동작입니다."),
    NOT_GAME_PARTICIPANT(HttpStatus.FORBIDDEN, "해당 게임의 참가자가 아닙니다."),

    // 7. 밴/픽 도메인
    DUPLICATED_BAN(HttpStatus.CONFLICT, "이미 밴을 제출했습니다."),
    DUPLICATED_PICK(HttpStatus.CONFLICT, "이미 픽을 제출했습니다."),

    // 8. 상점 도메인
    DUPLICATED_ITEM(HttpStatus.BAD_REQUEST, "중복된 아이템이 포함되어 있습니다."),
    DUPLICATED_SPELL(HttpStatus.BAD_REQUEST, "중복된 스펠이 포함되어 있습니다."),
    MAX_ITEM_QUANTITY(HttpStatus.BAD_REQUEST, "아이템 수량 제한을 초과했습니다."),
    MAX_SPELL_QUANTITY(HttpStatus.BAD_REQUEST, "스펠 수량 제한을 초과했습니다."),
    MAX_ITEM_LIMIT(HttpStatus.BAD_REQUEST, "아이템 종류 제한을 초과했습니다."),
    MAX_SPELL_LIMIT(HttpStatus.BAD_REQUEST, "스펠 종류 제한을 초과했습니다."),
    SHOP_PURCHASE_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "이미 상점 구매를 제출했습니다.");

    private final HttpStatus httpStatus;
    private final String defaultMessage;

    public String getCode() {
        return this.name();
    }
}
