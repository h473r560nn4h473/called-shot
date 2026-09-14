package com.calledshot.user.dto;

/**
 * 탈퇴 본인 확인. 비밀번호가 있는 계정은 password 를 채우고 소셜 전용 계정은 confirmation 에 "탈퇴합니다"를 넣는다.
 * 어느 쪽이 필요한지는 계정에 따라 다르므로 서비스에서 확인한다.
 */
public record WithdrawRequest(String password, String confirmation) {
}
