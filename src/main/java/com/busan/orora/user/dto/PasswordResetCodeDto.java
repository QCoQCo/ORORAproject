package com.busan.orora.user.dto;

import lombok.Data;

@Data
public class PasswordResetCodeDto {
    private Long id;
    private Long userId;
    private String codeHash;
}
