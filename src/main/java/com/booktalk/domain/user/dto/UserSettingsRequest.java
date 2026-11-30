package com.booktalk.domain.user.dto;

import jakarta.validation.constraints.NotNull;

/** 내정보 설정 변경 요청. 지금은 알림 켬/끔만 있다. */
public record UserSettingsRequest(
        @NotNull(message = "notificationEnabled는 필수입니다.") Boolean notificationEnabled
) {
}
