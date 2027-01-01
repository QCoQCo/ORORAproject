package com.busan.orora.user.service;

import static com.busan.orora.user.service.LoginAttemptService.LIMIT_PER_ID;
import static com.busan.orora.user.service.LoginAttemptService.LIMIT_PER_IP;
import static com.busan.orora.user.service.LoginAttemptService.LIMIT_PER_IP_AND_ID;
import static com.busan.orora.user.service.LoginAttemptService.LOGIN_ATTEMPT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busan.orora.user.mapper.AccountRecoveryMapper;

/**
 * 로그인 시도 제한 기준 테스트 (횟수는 이번 시도를 포함)
 */
@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    private static final String IP = "203.0.113.1";

    @Mock
    private AccountRecoveryMapper mapper;

    @InjectMocks
    private LoginAttemptService service;

    @Test
    void 각_제한까지는_허용하고_하나라도_넘으면_막는다() {
        assertAllowed(true, LIMIT_PER_IP_AND_ID, LIMIT_PER_ID, LIMIT_PER_IP);
        assertAllowed(false, LIMIT_PER_IP_AND_ID + 1, 11, 11);
        assertAllowed(false, 1, LIMIT_PER_ID + 1, 1);
        assertAllowed(false, 1, 1, LIMIT_PER_IP + 1);
    }

    @Test
    void 대소문자와_공백만_다른_아이디는_같은_아이디로_센다() {
        service.allowAttempt(" Admin ", IP);

        verify(mapper).insertRequestLog(LOGIN_ATTEMPT, IP, "admin");
    }

    @Test
    void 성공하면_같은_IP의_기록만_지운다() {
        service.clearAttempts("Admin", IP);

        verify(mapper).deleteRequestLogs(LOGIN_ATTEMPT, IP, "admin");
    }

    private void assertAllowed(boolean expected, int byIpAndId, int byId, int byIp) {
        lenient().when(mapper.countByIpAndEmail(eq(LOGIN_ATTEMPT), eq(IP), eq("tester"), anyInt())).thenReturn(byIpAndId);
        lenient().when(mapper.countByEmail(eq(LOGIN_ATTEMPT), eq("tester"), anyInt())).thenReturn(byId);
        lenient().when(mapper.countByIp(eq(LOGIN_ATTEMPT), eq(IP), anyInt())).thenReturn(byIp);
        assertEquals(expected, service.allowAttempt("tester", IP));
    }
}
