package com.busan.orora.user.controller;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.busan.orora.user.service.AccountRecoveryService;

import jakarta.servlet.Filter;

/**
 * 비밀번호 재설정·아이디 찾기 API와 화면 테스트.
 * 실제 Spring Security 필터 체인을 통과시켜, 로그인하지 않은 사용자 기준으로 확인합니다.
 */
@SpringBootTest
class AccountRecoveryApiTest {

    private static final String IP = "127.0.0.1";
    private static final String CODE_SENT_MESSAGE = "입력하신 정보가 일치하면 인증 코드를 메일로 보냈습니다. 메일함을 확인해주세요.";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @MockitoBean
    private AccountRecoveryService accountRecoveryService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void 인증_코드_요청은_공통_응답을_주고_메일_처리를_넘긴다() throws Exception {
        when(accountRecoveryService.allowResetRequest(IP)).thenReturn(true);

        postJson("/api/auth/reset-password/request", "{\"loginId\":\" tester \",\"email\":\" me@test.com \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(CODE_SENT_MESSAGE));

        verify(accountRecoveryService).sendPasswordResetCode("tester", "me@test.com", IP);
    }

    @Test
    void 메일_대기열이_가득_차도_같은_응답을_준다() throws Exception {
        when(accountRecoveryService.allowResetRequest(IP)).thenReturn(true);
        doThrow(new TaskRejectedException("대기열 가득 참")).when(accountRecoveryService)
                .sendPasswordResetCode(any(), any(), any());

        postJson("/api/auth/reset-password/request", "{\"loginId\":\"tester\",\"email\":\"me@test.com\"}")
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(CODE_SENT_MESSAGE));
    }

    @Test
    void IP_제한에_걸리면_메일_처리를_넘기지_않는다() throws Exception {
        when(accountRecoveryService.allowResetRequest(IP)).thenReturn(false);

        postJson("/api/auth/reset-password/request", "{\"loginId\":\"tester\",\"email\":\"me@test.com\"}")
                .andExpect(jsonPath("$.success").value(false));

        verify(accountRecoveryService, never()).sendPasswordResetCode(any(), any(), any());
    }

    @Test
    void 인증_코드_없이는_비밀번호를_바꿀_수_없다() throws Exception {
        postJson("/api/auth/reset-password", "{\"loginId\":\"admin\",\"newPassword\":\"newpass1!\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("인증 코드 6자리를 입력해주세요."));

        verifyNoInteractions(accountRecoveryService);
    }

    @Test
    void 틀린_코드면_실패_응답을_준다() throws Exception {
        when(accountRecoveryService.allowCodeVerification(IP)).thenReturn(true);
        when(accountRecoveryService.resetPassword("tester", "000000", "newpass1!")).thenReturn(false);

        postJson("/api/auth/reset-password", "{\"loginId\":\"tester\",\"code\":\"000000\",\"newPassword\":\"newpass1!\"}")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("인증 코드가 올바르지 않거나 만료되었습니다."));
    }

    @Test
    void 맞는_코드면_성공_응답을_준다() throws Exception {
        when(accountRecoveryService.allowCodeVerification(IP)).thenReturn(true);
        when(accountRecoveryService.resetPassword("tester", "123456", "newpass1!")).thenReturn(true);

        postJson("/api/auth/reset-password", "{\"loginId\":\"tester\",\"code\":\"123456\",\"newPassword\":\"newpass1!\"}")
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void 코드_확인도_IP_제한에_걸리면_검증하지_않는다() throws Exception {
        when(accountRecoveryService.allowCodeVerification(IP)).thenReturn(false);

        postJson("/api/auth/reset-password", "{\"loginId\":\"tester\",\"code\":\"123456\",\"newPassword\":\"newpass1!\"}")
                .andExpect(jsonPath("$.success").value(false));

        verify(accountRecoveryService, never()).resetPassword(any(), any(), any());
    }

    @Test
    void 비밀번호_규칙을_어기면_검증하지_않는다() throws Exception {
        postJson("/api/auth/reset-password", "{\"loginId\":\"tester\",\"code\":\"123456\",\"newPassword\":\"abcdefg1\"}")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("비밀번호는 6-15자, 영문, 숫자, 특수문자(@$!%*#?&)를 포함해야 합니다."));

        verifyNoInteractions(accountRecoveryService);
    }

    @Test
    void 아이디_찾기는_응답에_아이디를_담지_않고_메일_처리를_넘긴다() throws Exception {
        when(accountRecoveryService.allowFindIdRequest(IP)).thenReturn(true);

        postJson("/api/auth/find-id", "{\"email\":\"me@test.com\"}")
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.loginId").doesNotExist());

        verify(accountRecoveryService).sendLoginId("me@test.com", IP);
    }

    @Test
    void 이름만으로는_아이디를_찾을_수_없다() throws Exception {
        postJson("/api/auth/find-id", "{\"username\":\"홍길동\"}")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.loginId").doesNotExist());

        verifyNoInteractions(accountRecoveryService);
    }

    @Test
    void 재설정_화면은_코드_입력_단계를_숨긴_채_시작한다() throws Exception {
        String html = mockMvc.perform(get("/pages/login/reset-password"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"sendCodeBtn\""),
                        containsString("id=\"verificationCode\""),
                        containsString("id=\"resendCodeBtn\""))))
                .andReturn().getResponse().getContentAsString();

        assertEquals(6, html.split("class=\"verify-step\" hidden", -1).length - 1);
    }

    @Test
    void 아이디_찾기_화면은_이름을_받지_않는다() throws Exception {
        mockMvc.perform(get("/pages/login/find-id"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("id=\"userEmail\""), not(containsString("id=\"userName\"")))));
    }

    private ResultActions postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
