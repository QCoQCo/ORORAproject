package com.busan.orora.user.mapper;

import com.busan.orora.user.dto.PasswordResetCodeDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AccountRecoveryMapper {
    void insertCode(@Param("userId") Long userId, @Param("codeHash") String codeHash);
    void invalidateCodes(@Param("userId") Long userId);
    PasswordResetCodeDto findActiveCode(@Param("userId") Long userId);
    int increaseAttempt(@Param("id") Long id);
    int markCodeUsed(@Param("id") Long id);
    void insertRequestLog(@Param("purpose") String purpose, @Param("ipAddress") String ipAddress,
            @Param("email") String email);
    int countByIp(@Param("purpose") String purpose, @Param("ipAddress") String ipAddress,
            @Param("seconds") int seconds);
    int countByEmail(@Param("purpose") String purpose, @Param("email") String email, @Param("seconds") int seconds);
    void deleteOldCodes();
    void deleteOldRequestLogs();
}
