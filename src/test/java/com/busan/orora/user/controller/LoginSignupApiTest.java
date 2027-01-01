package com.busan.orora.user.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.mapper.UserMapper;
import com.busan.orora.user.service.LoginAttemptService;

import jakarta.servlet.Filter;

/**
 * 로그인 시도 제한과 회원가입 서버 검증 테스트.
 * 화면을 거치지 않고 API를 직접 호출한 경우를 확인합니다. (서비스는 실제, DB만 가짜)
 */
@SpringBootTest
class LoginSignupApiTest {

    private static final String IP = "127.0.0.1";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @MockitoBean
    private UserMapper userMapper;

    @MockitoBean
    private LoginAttemptService loginAttemptService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).addFilters(springSecurityFilterChain).build();
    }

    @Test
    void 시도_횟수를_넘으면_비밀번호를_확인하지_않는다() throws Exception {
        when(loginAttemptService.allowAttempt("tester", IP)).thenReturn(false);

        login("{\"loginId\":\"tester\",\"password\":\"pw\"}")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("로그인 시도가 너무 많습니다")));

        verify(userMapper, never()).findByLoginId(any());
    }

    @Test
    void 로그인에_실패하면_시도_기록을_지우지_않는다() throws Exception {
        when(loginAttemptService.allowAttempt("tester", IP)).thenReturn(true);

        login("{\"loginId\":\"tester\",\"password\":\"pw\"}").andExpect(jsonPath("$.success").value(false));

        verify(loginAttemptService, never()).clearAttempts(any(), any());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = { "{\"loginId\":\"tester\"}", "{\"password\":\"pw\"}",
            "{\"loginId\":\"tester\",\"password\":\"\"}" })
    void 아이디나_비밀번호가_없으면_내부_오류_문구_없이_실패한다(String body) throws Exception {
        login(body).andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다."));

        verifyNoInteractions(loginAttemptService);
    }

    @ParameterizedTest
    @CsvSource({ "tester,a,me@test.com,비밀번호는", "tester,abcdefg1,me@test.com,비밀번호는",
            "tester,abcdefghijklmn1!,me@test.com,비밀번호는", "abc,abcde1!,me@test.com,아이디는",
            "tester,abcde1!,not-an-email,올바른 이메일" })
    void 규칙에_맞지_않으면_가입할_수_없다(String loginId, String password, String email, String message)
            throws Exception {
        signup(loginId, password, email, "2000-01-01")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString(message)));

        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void 비밀번호가_비어_있으면_가입할_수_없다() throws Exception {
        signup("tester", "", "me@test.com", "2000-01-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void 생년월일_형식이_틀리면_가입할_수_없다() throws Exception {
        signup("tester", "abcde1!", "me@test.com", "20000101")
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("생년월일 형식이 올바르지 않습니다."));

        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void 규칙에_맞으면_가입된다() throws Exception {
        signup("tester", "abcde1!", "me@test.com", "2000-01-01").andExpect(jsonPath("$.success").value(true));

        verify(userMapper).insertUser(any(UserDto.class));
    }

    private ResultActions login(String body) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions signup(String loginId, String password, String email, String birthDate) throws Exception {
        return mockMvc.perform(multipart("/api/auth/signup").part(part("loginId", loginId), part("password", password),
                part("username", "홍길동"), part("email", email), part("birthDate", birthDate)));
    }

    private MockPart part(String name, String value) {
        MockPart part = new MockPart(name, value.getBytes(StandardCharsets.UTF_8));
        part.getHeaders().setContentType(new MediaType("text", "plain", StandardCharsets.UTF_8));
        return part;
    }
}
