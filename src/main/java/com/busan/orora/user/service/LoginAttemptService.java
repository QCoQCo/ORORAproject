package com.busan.orora.user.service;

import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.busan.orora.user.mapper.AccountRecoveryMapper;

/**
 * 로그인 시도 횟수를 제한합니다. (기록은 auth_request_logs에 저장)
 *
 * 아이디만으로 엄격하게 제한하면 다른 사람이 일부러 틀려 계정을 잠글 수 있으므로,
 * 엄격한 제한은 "같은 IP에서 같은 아이디"에만 적용하고 나머지는 넉넉하게 둡니다.
 */
@Service
public class LoginAttemptService {

    static final String LOGIN_ATTEMPT = "LOGIN_ATTEMPT";

    private static final int WINDOW_SECONDS = 10 * 60;

    /** 같은 IP에서 같은 아이디로 시도 */
    static final int LIMIT_PER_IP_AND_ID = 10;
    /** 여러 IP로 나누어 한 아이디를 노리는 경우 */
    static final int LIMIT_PER_ID = 50;
    /** 한 IP에서 여러 아이디를 노리는 경우 */
    static final int LIMIT_PER_IP = 50;

    @Autowired
    private AccountRecoveryMapper accountRecoveryMapper;

    /**
     * 로그인 시도를 기록하고, 제한을 넘지 않았는지 확인합니다.
     * 먼저 기록하고 세어서, 동시 요청이 와도 제한을 넘겨 허용하지 않습니다.
     */
    public boolean allowAttempt(String loginId, String ipAddress) {
        String id = normalize(loginId);
        accountRecoveryMapper.insertRequestLog(LOGIN_ATTEMPT, ipAddress, id);

        return accountRecoveryMapper.countByIpAndEmail(LOGIN_ATTEMPT, ipAddress, id, WINDOW_SECONDS) <= LIMIT_PER_IP_AND_ID
                && accountRecoveryMapper.countByEmail(LOGIN_ATTEMPT, id, WINDOW_SECONDS) <= LIMIT_PER_ID
                && accountRecoveryMapper.countByIp(LOGIN_ATTEMPT, ipAddress, WINDOW_SECONDS) <= LIMIT_PER_IP;
    }

    /** 로그인에 성공하면 이 IP에서 해당 아이디로 틀린 기록을 지웁니다. (남는 기록은 실패한 시도뿐) */
    public void clearAttempts(String loginId, String ipAddress) {
        accountRecoveryMapper.deleteRequestLogs(LOGIN_ATTEMPT, ipAddress, normalize(loginId));
    }

    static String normalize(String loginId) {
        return loginId.trim().toLowerCase(Locale.ROOT);
    }
}
