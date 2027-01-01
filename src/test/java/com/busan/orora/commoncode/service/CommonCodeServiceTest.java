package com.busan.orora.commoncode.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.commoncode.dto.CommonCodeDto;
import com.busan.orora.commoncode.mapper.CommonCodeMapper;

/**
 * 시스템이 의존하는 공통코드 보호 테스트 (잘못 끄면 관리자가 로그인하지 못함)
 */
@ExtendWith(MockitoExtension.class)
class CommonCodeServiceTest {

    @Mock
    private CommonCodeMapper codeMapper;

    @InjectMocks
    private CommonCodeService commonCodeService;

    @Test
    void 관리자_권한과_상태_코드는_비활성화할_수_없다() {
        assertThrows(UserFacingException.class, () -> commonCodeService.updateCode(code("USER_ROLE", "ADMIN", false)));
        assertThrows(UserFacingException.class, () -> commonCodeService.updateCode(code("USER_STATUS", "ACTIVE", false)));
        verify(codeMapper, never()).updateCode(any());
    }

    @Test
    void 관광지_카테고리는_비활성화할_수_있다() {
        CommonCodeDto beach = code("SPOT_CATEGORY", "BEACH", false);

        commonCodeService.updateCode(beach);

        verify(codeMapper).updateCode(beach);
    }

    @Test
    void 시스템_코드는_삭제할_수_없고_직접_추가한_코드는_삭제할_수_있다() {
        when(codeMapper.findCodeById(1L)).thenReturn(code("USER_ROLE", "MEMBER", true));
        when(codeMapper.findCodeById(2L)).thenReturn(code("MY_GROUP", "A", true));

        assertThrows(UserFacingException.class, () -> commonCodeService.deleteCode(1L));
        commonCodeService.deleteCode(2L);

        verify(codeMapper, never()).deleteCode(1L);
        verify(codeMapper).deleteCode(2L);
    }

    private CommonCodeDto code(String groupCode, String code, boolean active) {
        CommonCodeDto dto = new CommonCodeDto();
        dto.setGroupCode(groupCode);
        dto.setCode(code);
        dto.setIsActive(active);
        return dto;
    }
}
