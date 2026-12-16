package com.busan.orora.user.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.busan.orora.user.dto.PasswordResetCodeDto;
import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.mapper.AccountRecoveryMapper;
import com.busan.orora.user.mapper.UserMapper;

/**
 * 비밀번호 재설정 코드 발급·검증과 아이디 찾기 메일 테스트
 */
@ExtendWith(MockitoExtension.class)
class AccountRecoveryServiceTest {

    private static final String IP = "203.0.113.1";

    @Mock
    private AccountRecoveryMapper accountRecoveryMapper;

    @Mock
    private UserMapper userMapper;

    @Mock
    private MailService mailService;

    @InjectMocks
    private AccountRecoveryService service;

    @Test
    void 아이디와_이메일이_일치하면_DB의_주소로_코드를_보내고_해시만_저장한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));

        service.sendPasswordResetCode("tester", "ME@test.com", IP);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailService).send(eq("me@test.com"), anyString(), text.capture());
        Matcher matcher = Pattern.compile("\\d{6}").matcher(text.getValue());
        assertTrue(matcher.find(), "메일에 6자리 코드가 있어야 합니다.");

        ArgumentCaptor<String> codeHash = ArgumentCaptor.forClass(String.class);
        verify(accountRecoveryMapper).invalidateCodes(1L);
        verify(accountRecoveryMapper).insertCode(eq(1L), codeHash.capture());
        assertTrue(new BCryptPasswordEncoder().matches(matcher.group(), codeHash.getValue()));
    }

    @Test
    void 없는_계정이나_다른_이메일이면_메일을_보내지_않는다() {
        when(userMapper.findByLoginId("nobody")).thenReturn(null);
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));

        service.sendPasswordResetCode("nobody", "me@test.com", IP);
        service.sendPasswordResetCode("tester", "other@test.com", IP);

        verifyNoInteractions(mailService);
        verify(accountRecoveryMapper, never()).insertCode(any(), any());
    }

    @Test
    void 소셜_전용_계정에는_코드를_보내지_않는다() {
        when(userMapper.findByLoginId("SOCIAL_GOO_1")).thenReturn(user(""));

        service.sendPasswordResetCode("SOCIAL_GOO_1", "me@test.com", IP);

        verifyNoInteractions(mailService);
    }

    @Test
    void 소셜_로그인으로_타입이_바뀌어도_비밀번호가_있으면_코드를_보낸다() {
        UserDto user = user("hash");
        user.setLoginTypeCode("GOO");
        when(userMapper.findByLoginId("tester")).thenReturn(user);

        service.sendPasswordResetCode("tester", "me@test.com", IP);

        verify(mailService).send(eq("me@test.com"), anyString(), anyString());
    }

    @Test
    void 육십초_안에_보냈으면_다시_보내지_않고_기존_코드를_유지한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.countByEmail(AccountRecoveryService.RESET_MAIL, "me@test.com", 60)).thenReturn(1);

        service.sendPasswordResetCode("tester", "me@test.com", IP);

        verifyNoInteractions(mailService);
        verify(accountRecoveryMapper, never()).invalidateCodes(any());
    }

    @Test
    void 한_시간에_다섯_번_보냈으면_더_보내지_않는다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.countByEmail(AccountRecoveryService.RESET_MAIL, "me@test.com", 3600)).thenReturn(5);

        service.sendPasswordResetCode("tester", "me@test.com", IP);

        verifyNoInteractions(mailService);
    }

    @Test
    void 메일_발송에_실패해도_예외를_밖으로_던지지_않는다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        doThrow(new MailSendException("SMTP 오류")).when(mailService).send(any(), any(), any());

        service.sendPasswordResetCode("tester", "me@test.com", IP);

        verify(mailService).send(any(), any(), any());
    }

    @Test
    void 맞는_코드면_비밀번호를_바꾸고_코드를_사용_처리한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.findActiveCode(1L)).thenReturn(activeCode("123456"));
        when(accountRecoveryMapper.increaseAttempt(10L)).thenReturn(1);
        when(accountRecoveryMapper.markCodeUsed(10L)).thenReturn(1);

        assertTrue(service.resetPassword("tester", "123456", "newpassword"));

        ArgumentCaptor<String> passwordHash = ArgumentCaptor.forClass(String.class);
        verify(userMapper).updatePassword(eq("tester"), passwordHash.capture());
        assertTrue(new BCryptPasswordEncoder().matches("newpassword", passwordHash.getValue()));
    }

    @Test
    void 틀린_코드면_시도_횟수만_늘고_비밀번호는_그대로다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.findActiveCode(1L)).thenReturn(activeCode("123456"));
        when(accountRecoveryMapper.increaseAttempt(10L)).thenReturn(1);

        assertFalse(service.resetPassword("tester", "000000", "newpassword"));

        verify(accountRecoveryMapper).increaseAttempt(10L);
        verify(accountRecoveryMapper, never()).markCodeUsed(any());
        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void 유효한_코드가_없으면_실패한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.findActiveCode(1L)).thenReturn(null);

        assertFalse(service.resetPassword("tester", "123456", "newpassword"));

        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void 동시_요청으로_시도_횟수_제한에_걸리면_실패한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.findActiveCode(1L)).thenReturn(activeCode("123456"));
        when(accountRecoveryMapper.increaseAttempt(10L)).thenReturn(0);

        assertFalse(service.resetPassword("tester", "123456", "newpassword"));

        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void 동시_요청으로_코드가_먼저_사용되면_실패한다() {
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));
        when(accountRecoveryMapper.findActiveCode(1L)).thenReturn(activeCode("123456"));
        when(accountRecoveryMapper.increaseAttempt(10L)).thenReturn(1);
        when(accountRecoveryMapper.markCodeUsed(10L)).thenReturn(0);

        assertFalse(service.resetPassword("tester", "123456", "newpassword"));

        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void 소셜_전용_계정은_코드가_있어도_비밀번호를_만들_수_없다() {
        when(userMapper.findByLoginId("SOCIAL_GOO_1")).thenReturn(user(""));

        assertFalse(service.resetPassword("SOCIAL_GOO_1", "123456", "newpassword"));

        verifyNoInteractions(accountRecoveryMapper);
        verify(userMapper, never()).updatePassword(any(), any());
    }

    @Test
    void 아이디_찾기는_비밀번호_계정에_아이디를_보낸다() {
        when(userMapper.findByEmail("me@test.com")).thenReturn(user("hash"));

        service.sendLoginId("me@test.com", IP);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailService).send(eq("me@test.com"), anyString(), text.capture());
        assertTrue(text.getValue().contains("tester"));
    }

    @Test
    void 아이디_찾기는_소셜_전용_계정에_임시_아이디_대신_소셜_로그인을_안내한다() {
        UserDto user = user("");
        user.setLoginId("SOCIAL_GOO_1");
        when(userMapper.findByEmail("me@test.com")).thenReturn(user);

        service.sendLoginId("me@test.com", IP);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailService).send(eq("me@test.com"), anyString(), text.capture());
        assertFalse(text.getValue().contains("SOCIAL_GOO_1"));
        assertTrue(text.getValue().contains("소셜 로그인"));
    }

    @Test
    void 아이디_찾기는_없는_이메일이면_보내지_않는다() {
        when(userMapper.findByEmail("nobody@test.com")).thenReturn(null);

        service.sendLoginId("nobody@test.com", IP);

        verifyNoInteractions(mailService);
    }

    @Test
    void 아이디_찾기와_재설정의_재요청_간격은_따로_계산한다() {
        lenient().when(accountRecoveryMapper.countByEmail(eq(AccountRecoveryService.FIND_ID_MAIL), anyString(), anyInt()))
                .thenReturn(1);
        when(userMapper.findByLoginId("tester")).thenReturn(user("hash"));

        service.sendPasswordResetCode("tester", "me@test.com", IP);

        verify(mailService).send(eq("me@test.com"), anyString(), anyString());
    }

    @Test
    void IP별_요청은_기록한_뒤_제한_안이면_허용한다() {
        when(accountRecoveryMapper.countByIp(AccountRecoveryService.RESET_REQUEST, IP, 3600)).thenReturn(20);

        assertTrue(service.allowResetRequest(IP));

        verify(accountRecoveryMapper).insertRequestLog(AccountRecoveryService.RESET_REQUEST, IP, null);
    }

    @Test
    void IP별_요청이_제한을_넘으면_거부한다() {
        when(accountRecoveryMapper.countByIp(AccountRecoveryService.RESET_VERIFY, IP, 3600)).thenReturn(31);

        assertFalse(service.allowCodeVerification(IP));
    }

    private UserDto user(String passwordHash) {
        UserDto user = new UserDto();
        user.setId(1L);
        user.setLoginId("tester");
        user.setEmail("me@test.com");
        user.setPasswordHash(passwordHash);
        return user;
    }

    private PasswordResetCodeDto activeCode(String code) {
        PasswordResetCodeDto activeCode = new PasswordResetCodeDto();
        activeCode.setId(10L);
        activeCode.setUserId(1L);
        activeCode.setCodeHash(new BCryptPasswordEncoder().encode(code));
        return activeCode;
    }
}
