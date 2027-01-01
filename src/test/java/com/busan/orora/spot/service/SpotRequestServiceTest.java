package com.busan.orora.spot.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.spot.dto.SpotRequestDto;
import com.busan.orora.spot.mapper.SpotRequestMapper;

/**
 * 관광지/사진 신청 테스트: 재처리 차단, 이미지 등록, 첨부 파일 삭제, 대기 신청 수 제한
 */
@ExtendWith(MockitoExtension.class)
class SpotRequestServiceTest {

    private static final String IMAGE_A = "/images/upload/spots/a.jpg";
    private static final String IMAGE_B = "/images/upload/spots/b.jpg";

    @Mock
    private SpotRequestMapper spotRequestMapper;
    @Mock
    private SpotImageService spotImageService;

    @InjectMocks
    private SpotRequestService spotRequestService;

    @Test
    void 이미_처리된_신청은_승인하거나_거부할_수_없다() {
        when(spotRequestMapper.findRequestById(1L)).thenReturn(request("photo", "approved", IMAGE_A));

        assertThrows(UserFacingException.class, () -> spotRequestService.approveRequest(1L, null));
        assertThrows(UserFacingException.class, () -> spotRequestService.rejectRequest(1L, "중복"));

        verifyNoInteractions(spotImageService);
        verify(spotRequestMapper, never()).updateRequestStatus(any(), any(), any());
    }

    @Test
    void 대표_이미지가_없으면_승인한_사진이_대표가_된다() {
        when(spotRequestMapper.findRequestById(1L)).thenReturn(request("photo", "pending", IMAGE_A));
        when(spotImageService.hasRepresentativeImage(5L)).thenReturn(false);

        spotRequestService.approveRequest(1L, null);

        verify(spotImageService).addImageByUrl(5L, IMAGE_A, true);
        verify(spotRequestMapper).updateRequestStatus(1L, "approved", null);
    }

    @Test
    void 관광지_추가_신청의_여러_이미지_중_첫_장만_대표가_된다() {
        when(spotRequestMapper.findRequestById(1L)).thenReturn(request("spot", "pending", IMAGE_A + "," + IMAGE_B));
        when(spotImageService.hasRepresentativeImage(9L)).thenReturn(false);

        spotRequestService.approveRequest(1L, 9L);

        verify(spotRequestMapper).updateRequestTouristSpotId(1L, 9L);
        verify(spotImageService).addImageByUrl(9L, IMAGE_A, true);
        verify(spotImageService).addImageByUrl(9L, IMAGE_B, false);
    }

    @Test
    void 거부하면_이미지_정보를_비우고_파일을_삭제한다() {
        when(spotRequestMapper.findRequestById(1L)).thenReturn(request("photo", "pending", IMAGE_A));

        spotRequestService.rejectRequest(1L, "흐린 사진");

        verify(spotRequestMapper).updateRequestStatus(1L, "rejected", "흐린 사진");
        verify(spotRequestMapper).clearRequestImages(1L);
        verify(spotImageService).deleteUnusedFiles(List.of(IMAGE_A));
    }

    @Test
    void 신청을_삭제하면_행을_지운_뒤_쓰지_않는_파일을_삭제한다() {
        when(spotRequestMapper.findRequestById(1L)).thenReturn(request("spot", "pending", IMAGE_A + "," + IMAGE_B));

        spotRequestService.deleteRequest(1L);

        InOrder inOrder = inOrder(spotRequestMapper, spotImageService);
        inOrder.verify(spotRequestMapper).deleteRequest(1L);
        inOrder.verify(spotImageService).deleteUnusedFiles(List.of(IMAGE_A, IMAGE_B));
    }

    @Test
    void 대기_중인_신청이_10건이면_파일을_저장하지_않고_거절한다() {
        when(spotRequestMapper.countPendingByUserId(10L)).thenReturn(10);

        assertThrows(UserFacingException.class,
                () -> spotRequestService.addRequest(request("photo", null, null), List.of(image("a.jpg"))));

        verifyNoInteractions(spotImageService);
        verify(spotRequestMapper, never()).insertRequest(any());
    }

    @Test
    void 원본_파일명이_길어도_신청할_수_있다() throws Exception {
        when(spotImageService.upload(any())).thenReturn("a.jpg", "b.jpg");

        spotRequestService.addRequest(request("spot", null, null),
                List.of(image("가".repeat(200) + ".jpg"), image("나".repeat(200) + ".jpg")));

        verify(spotRequestMapper).insertRequest(argThat(saved -> saved.getOriImgName().length() == 255
                && saved.getImageUrl().equals(IMAGE_A + "," + IMAGE_B) && "pending".equals(saved.getStatus())));
    }

    private MultipartFile image(String name) {
        return new MockMultipartFile("image", name, "image/jpeg", new byte[] { 1 });
    }

    private SpotRequestDto request(String type, String status, String imageUrl) {
        SpotRequestDto request = new SpotRequestDto();
        request.setId(1L);
        request.setUserId(10L);
        request.setRequestType(type);
        request.setTouristSpotId("photo".equals(type) ? 5L : null);
        request.setImageUrl(imageUrl);
        request.setStatus(status);
        return request;
    }
}
