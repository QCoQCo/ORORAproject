package com.busan.orora.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.spot.dto.SpotDto;
import com.busan.orora.spot.service.SpotRequestService;
import com.busan.orora.spot.service.SpotService;

/**
 * 관리자 API 테스트: 신청 처리 안내, 관광지 입력값 전달, 링크 URL 검증
 */
@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private SpotRequestService spotRequestService;
    @Mock
    private SpotService spotService;

    @InjectMocks
    private AdminController adminController;

    @Test
    void 이미_처리된_신청이면_안내_문구를_반환한다() {
        doThrow(new UserFacingException("이미 처리된 신청입니다.")).when(spotRequestService).approveRequest(1L, 5L);

        Map<String, Object> response = adminController.approveSpotRequest(1L, Map.of("touristSpotId", 5));

        assertEquals(false, response.get("success"));
        assertEquals("이미 처리된 신청입니다.", response.get("message"));
    }

    @Test
    void 관광지_추가_시_주소와_노출_상태와_해시태그를_함께_저장한다() {
        adminController.addTouristSpot(Map.of("regionKey", "area03", "title", "테스트", "linkUrl", "#",
                "address", "부산 해운대구", "isActive", false, "hashtags", List.of("바다")));

        ArgumentCaptor<SpotDto> captor = ArgumentCaptor.forClass(SpotDto.class);
        verify(spotService).addSpot(captor.capture(), eq(List.of("바다")));
        assertEquals(3L, captor.getValue().getRegionId());
        assertEquals("부산 해운대구", captor.getValue().getAddress());
        assertEquals(false, captor.getValue().getIsActive());
    }

    @Test
    void 관광지_추가_시_javascript_링크는_거부된다() {
        Map<String, Object> response = adminController.addTouristSpot(Map.of(
                "regionKey", "area01", "title", "테스트", "linkUrl", "javascript:alert(1)"));

        assertEquals(false, response.get("success"));
        verifyNoInteractions(spotService);
    }
}
