package com.busan.orora.user.service;

import com.busan.orora.user.dto.PasswordResetCodeDto;
import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.mapper.AccountRecoveryMapper;
import com.busan.orora.user.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

/**
 * 비밀번호 재설정 코드 발급·검증과 아이디 찾기 메일을 처리합니다.
 *
 * 메일 처리(@Async)는 계정 조회부터 전부 응답과 분리해서 실행합니다.
 * 응답 내용과 응답 시간으로 계정의 존재 여부를 알 수 없게 하기 위해서입니다.
 */
@Service
public class AccountRecoveryService {
    private static final Logger logger = LoggerFactory.getLogger(AccountRecoveryService.class);

    static final String RESET_REQUEST = "RESET_REQUEST";
    static final String RESET_VERIFY = "RESET_VERIFY";
    static final String FIND_ID_REQUEST = "FIND_ID_REQUEST";
    static final String RESET_MAIL = "RESET_MAIL";
    static final String FIND_ID_MAIL = "FIND_ID_MAIL";

    private static final int ONE_HOUR_SECONDS = 60 * 60;

    /** IP별 시간당 요청 제한 */
    private static final int MAIL_REQUEST_LIMIT_PER_IP = 20;
    private static final int VERIFY_LIMIT_PER_IP = 30;

    /** 같은 주소로 다시 보내기까지의 간격과 시간당 발송 제한 (기능별로 따로 계산) */
    private static final int RESEND_INTERVAL_SECONDS = 60;
    private static final int MAIL_LIMIT_PER_HOUR = 5;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    private AccountRecoveryMapper accountRecoveryMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private MailService mailService;

    public boolean allowResetRequest(String ipAddress) {
        return allowByIp(RESET_REQUEST, ipAddress, MAIL_REQUEST_LIMIT_PER_IP);
    }

    public boolean allowFindIdRequest(String ipAddress) {
        return allowByIp(FIND_ID_REQUEST, ipAddress, MAIL_REQUEST_LIMIT_PER_IP);
    }

    public boolean allowCodeVerification(String ipAddress) {
        return allowByIp(RESET_VERIFY, ipAddress, VERIFY_LIMIT_PER_IP);
    }

    /**
     * 아이디와 이메일이 일치하는 비밀번호 계정에 인증 코드를 메일로 보냅니다.
     * 소셜 로그인 전용 계정(비밀번호 없음)은 대상이 아닙니다.
     * 수신 주소는 요청값이 아니라 DB에 저장된 이메일을 사용합니다.
     */
    @Async
    public void sendPasswordResetCode(String loginId, String email, String ipAddress) {
        try {
            UserDto user = userMapper.findByLoginId(loginId);
            if (user == null || !hasPassword(user) || !email.equalsIgnoreCase(user.getEmail())
                    || !canSendMail(RESET_MAIL, user.getEmail())) {
                return;
            }
            accountRecoveryMapper.insertRequestLog(RESET_MAIL, ipAddress, user.getEmail());

            String code = String.format("%06d", secureRandom.nextInt(1_000_000));
            accountRecoveryMapper.invalidateCodes(user.getId());
            accountRecoveryMapper.insertCode(user.getId(), passwordEncoder.encode(code));

            mailService.send(user.getEmail(), "[arataBUSAN] 비밀번호 재설정 인증 코드",
                    "비밀번호 재설정 인증 코드: " + code + "\n\n"
                            + "코드는 10분 동안 유효합니다.\n"
                            + "요청하지 않으셨다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않습니다.");
        } catch (RuntimeException e) {
            logger.error("비밀번호 재설정 코드 발송 실패: loginId={}", loginId, e);
        }
    }

    /**
     * 이메일로 가입된 계정의 아이디를 메일로 보냅니다.
     * 소셜 로그인 전용 계정의 아이디는 임시 값이므로 소셜 로그인을 안내합니다.
     */
    @Async
    public void sendLoginId(String email, String ipAddress) {
        try {
            UserDto user = userMapper.findByEmail(email);
            if (user == null || !canSendMail(FIND_ID_MAIL, user.getEmail())) {
                return;
            }
            accountRecoveryMapper.insertRequestLog(FIND_ID_MAIL, ipAddress, user.getEmail());

            String body = hasPassword(user)
                    ? "가입하신 아이디: " + user.getLoginId()
                    : "이 이메일은 소셜 로그인으로 가입되어 있습니다. 카카오 또는 구글 로그인을 이용해 주세요.";
            mailService.send(user.getEmail(), "[arataBUSAN] 아이디 찾기 안내",
                    body + "\n\n요청하지 않으셨다면 이 메일을 무시해 주세요.");
        } catch (RuntimeException e) {
            logger.error("아이디 찾기 메일 발송 실패", e);
        }
    }

    /**
     * 인증 코드를 확인하고 비밀번호를 변경합니다.
     * 틀린 횟수는 실패해도 남아야 하므로 실패는 예외가 아닌 false로 반환합니다.
     *
     * @return 코드가 맞아 비밀번호를 변경했으면 true
     */
    @Transactional
    public boolean resetPassword(String loginId, String code, String newPassword) {
        UserDto user = userMapper.findByLoginId(loginId);
        if (user == null || !hasPassword(user)) {
            return false;
        }

        PasswordResetCodeDto activeCode = accountRecoveryMapper.findActiveCode(user.getId());
        if (activeCode == null || accountRecoveryMapper.increaseAttempt(activeCode.getId()) == 0) {
            return false;
        }

        if (!passwordEncoder.matches(code, activeCode.getCodeHash())
                || accountRecoveryMapper.markCodeUsed(activeCode.getId()) == 0) {
            return false;
        }

        userMapper.updatePassword(user.getLoginId(), passwordEncoder.encode(newPassword));
        // 여러 번 틀려 로그인이 제한된 사용자도 재설정 후 바로 로그인할 수 있게 함
        accountRecoveryMapper.deleteRequestLogs(LoginAttemptService.LOGIN_ATTEMPT, null,
                LoginAttemptService.normalize(user.getLoginId()));
        return true;
    }

    /** 만료된 코드와 요청 기록(IP·이메일 포함)을 매일 삭제 */
    @Scheduled(cron = "0 0 4 * * *")
    public void deleteOldRecords() {
        accountRecoveryMapper.deleteOldCodes();
        accountRecoveryMapper.deleteOldRequestLogs();
    }

    /** 먼저 기록하고 세어서, 동시 요청이 와도 제한을 넘겨 허용하지 않음 */
    private boolean allowByIp(String purpose, String ipAddress, int limit) {
        accountRecoveryMapper.insertRequestLog(purpose, ipAddress, null);
        return accountRecoveryMapper.countByIp(purpose, ipAddress, ONE_HOUR_SECONDS) <= limit;
    }

    private boolean canSendMail(String purpose, String email) {
        return accountRecoveryMapper.countByEmail(purpose, email, RESEND_INTERVAL_SECONDS) == 0
                && accountRecoveryMapper.countByEmail(purpose, email, ONE_HOUR_SECONDS) < MAIL_LIMIT_PER_HOUR;
    }

    private boolean hasPassword(UserDto user) {
        return user.getPasswordHash() != null && !user.getPasswordHash().isEmpty();
    }
}
