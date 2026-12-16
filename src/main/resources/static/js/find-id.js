const userEmail = document.getElementById('userEmail');
const findIdBtn = document.getElementById('findIdBtn');
const errorMessage = document.getElementById('errorMessage');
const successMessage = document.getElementById('successMessage');

// 엔터키로 찾기 버튼 클릭
userEmail.addEventListener('keydown', function (e) {
    if (e.key === 'Enter') {
        e.preventDefault();
        findIdBtn.click();
    }
});

// showError, showSuccess, hideMessages 함수는 utils/notification.js에서 가져옴

// 아이디 찾기 버튼 클릭시
findIdBtn.addEventListener('click', async function () {
    const email = userEmail.value.trim();

    // 입력 검증
    if (email === '') {
        showError('이메일을 입력해주세요.', errorMessage, successMessage);
        return;
    }

    // 이메일 형식 검증
    const emailRegex = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
    if (!emailRegex.test(email)) {
        showError('올바른 이메일 형식을 입력해주세요.', errorMessage, successMessage);
        return;
    }

    try {
        const response = await fetch('/api/auth/find-id', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
            },
            body: JSON.stringify({
                email: email,
            }),
        });

        if (!response.ok) {
            throw new Error('아이디 찾기 요청 실패');
        }

        const data = await response.json();

        if (data.success) {
            showSuccess(data.message, successMessage, errorMessage);
        } else {
            showError(
                data.message || '아이디 찾기에 실패했습니다.',
                errorMessage,
                successMessage,
            );
        }
    } catch (error) {
        console.error('아이디 찾기 오류:', error);
        showError('아이디 찾기 처리 중 오류가 발생했습니다.', errorMessage, successMessage);
    }
});
