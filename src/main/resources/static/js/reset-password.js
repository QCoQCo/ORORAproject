const loginId = document.getElementById('loginId');
const userEmail = document.getElementById('userEmail');
const verificationCode = document.getElementById('verificationCode');
const newPassword = document.getElementById('newPassword');
const confirmPassword = document.getElementById('confirmPassword');
const sendCodeBtn = document.getElementById('sendCodeBtn');
const resetPasswordBtn = document.getElementById('resetPasswordBtn');
const resendCodeBtn = document.getElementById('resendCodeBtn');
const changeAccountBtn = document.getElementById('changeAccountBtn');
const errorMessage = document.getElementById('errorMessage');
const successMessage = document.getElementById('successMessage');

const RESEND_WAIT_SECONDS = 60;
let resendTimer = null;

// 엔터키로 단계별 버튼 클릭
[loginId, userEmail].forEach(function (input) {
    input.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') {
            e.preventDefault();
            sendCodeBtn.click();
        }
    });
});

[verificationCode, newPassword, confirmPassword].forEach(function (input) {
    input.addEventListener('keydown', function (e) {
        if (e.key === 'Enter') {
            e.preventDefault();
            resetPasswordBtn.click();
        }
    });
});

// showError, showSuccess, hideMessages 함수는 utils/notification.js에서 가져옴

function showStep(isVerifyStep) {
    document.querySelectorAll('.request-step').forEach(function (element) {
        element.hidden = isVerifyStep;
    });
    document.querySelectorAll('.verify-step').forEach(function (element) {
        element.hidden = !isVerifyStep;
    });
}

// 재전송 버튼을 60초 동안 비활성화 (서버도 같은 간격으로 제한함)
function startResendTimer() {
    clearInterval(resendTimer);
    let remaining = RESEND_WAIT_SECONDS;
    resendCodeBtn.disabled = true;
    resendCodeBtn.textContent = `인증 코드 다시 받기 (${remaining}초)`;

    resendTimer = setInterval(function () {
        remaining -= 1;
        if (remaining > 0) {
            resendCodeBtn.textContent = `인증 코드 다시 받기 (${remaining}초)`;
            return;
        }
        clearInterval(resendTimer);
        resendCodeBtn.disabled = false;
        resendCodeBtn.textContent = '인증 코드 다시 받기';
    }, 1000);
}

async function requestCode() {
    const id = loginId.value.trim();
    const email = userEmail.value.trim();

    // 입력 검증
    if (id === '') {
        showError('아이디를 입력해주세요.', errorMessage, successMessage);
        return;
    }

    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) {
        showError('올바른 이메일 형식을 입력해주세요.', errorMessage, successMessage);
        return;
    }

    try {
        const response = await fetch('/api/auth/reset-password/request', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                loginId: id,
                email: email,
            }),
        });

        if (!response.ok) {
            throw new Error('인증 코드 요청 실패');
        }

        const data = await response.json();

        if (data.success) {
            showSuccess(data.message, successMessage, errorMessage);
            showStep(true);
            startResendTimer();
            verificationCode.focus();
        } else {
            showError(data.message || '인증 코드 요청에 실패했습니다.', errorMessage, successMessage);
        }
    } catch (error) {
        console.error('인증 코드 요청 오류:', error);
        showError('인증 코드 요청 중 오류가 발생했습니다.', errorMessage, successMessage);
    }
}

sendCodeBtn.addEventListener('click', requestCode);
resendCodeBtn.addEventListener('click', requestCode);

changeAccountBtn.addEventListener('click', function () {
    showStep(false);
    loginId.focus();
});

// 비밀번호 재설정 버튼 클릭시
resetPasswordBtn.addEventListener('click', async function () {
    const id = loginId.value.trim();
    const code = verificationCode.value.trim();
    const newPsw = newPassword.value.trim();
    const confirmPsw = confirmPassword.value.trim();

    // 입력 검증
    if (!/^\d{6}$/.test(code)) {
        showError('인증 코드 6자리를 입력해주세요.', errorMessage, successMessage);
        return;
    }

    if (newPsw === '') {
        showError('새 비밀번호를 입력해주세요.', errorMessage, successMessage);
        return;
    }

    if (confirmPsw === '') {
        showError('비밀번호 확인을 입력해주세요.', errorMessage, successMessage);
        return;
    }

    // 비밀번호 길이 검증
    // 회원가입(signup.js)과 같은 규칙
    if (!/^(?=.*[A-Za-z])(?=.*\d)(?=.*[@$!%*#?&])[A-Za-z\d@$!%*#?&]{6,15}$/.test(newPsw)) {
        showError(
            '비밀번호는 6-15자, 영문, 숫자, 특수문자(@$!%*#?&)를 포함해야 합니다.',
            errorMessage,
            successMessage,
        );
        return;
    }

    // 비밀번호 일치 확인
    if (newPsw !== confirmPsw) {
        showError('비밀번호가 일치하지 않습니다.', errorMessage, successMessage);
        return;
    }

    try {
        const response = await fetch('/api/auth/reset-password', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                loginId: id,
                code: code,
                newPassword: newPsw,
            }),
        });

        if (!response.ok) {
            throw new Error('비밀번호 재설정 요청 실패');
        }

        const data = await response.json();

        if (data.success) {
            showSuccess('비밀번호가 성공적으로 재설정되었습니다.', successMessage, errorMessage);
            // 2초 후 로그인 페이지로 이동
            setTimeout(() => {
                window.location.href = './login';
            }, 2000);
        } else {
            showError(
                data.message || '비밀번호 재설정에 실패했습니다.',
                errorMessage,
                successMessage,
            );
        }
    } catch (error) {
        console.error('비밀번호 재설정 오류:', error);
        showError('비밀번호 재설정 처리 중 오류가 발생했습니다.', errorMessage, successMessage);
    }
});
