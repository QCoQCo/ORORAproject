package com.busan.orora.user.service;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.busan.orora.user.mapper.UserMapper;

/**
 * 계정 조회부터 메일 처리까지 응답과 다른 스레드에서 실행되는지 확인합니다.
 * (같은 스레드에서 실행되면 응답 시간 차이로 계정의 존재 여부가 드러납니다.)
 */
@SpringBootTest
class AccountRecoveryAsyncTest {

    @Autowired
    private AccountRecoveryService accountRecoveryService;

    @MockitoBean
    private UserMapper userMapper;

    @Test
    void 인증_코드_메일_처리는_요청_스레드에서_실행되지_않는다() throws Exception {
        CompletableFuture<String> lookupThread = new CompletableFuture<>();
        when(userMapper.findByLoginId("tester")).thenAnswer(invocation -> {
            lookupThread.complete(Thread.currentThread().getName());
            return null;
        });

        accountRecoveryService.sendPasswordResetCode("tester", "me@test.com", "127.0.0.1");

        assertNotEquals(Thread.currentThread().getName(), lookupThread.get(5, TimeUnit.SECONDS));
        assertTrue(lookupThread.isDone());
    }
}
