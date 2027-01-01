package com.busan.orora.spot.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.web.multipart.MultipartFile;

import com.busan.orora.common.service.FileService;
import com.busan.orora.spot.dto.SpotImageDto;
import com.busan.orora.spot.mapper.SpotImageMapper;

/**
 * 관광지 이미지 테스트: 대표 이미지는 항상 한 장, 지운 이미지의 파일 삭제
 */
@ExtendWith(MockitoExtension.class)
class SpotImageServiceTest {

    @Mock
    private SpotImageMapper spotImageMapper;
    @Mock
    private FileService fileService;

    @InjectMocks
    private SpotImageService spotImageService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(spotImageService, "spotImgLocation", "upload/spots");
    }

    @Test
    void 대표_이미지가_이미_있으면_추가한_이미지는_대표가_아니다() throws Exception {
        when(spotImageMapper.findImagesBySpotId(1L)).thenReturn(List.of(image(1L, "Y", "a.jpg")));

        spotImageService.saveSpotImages(1L, List.of(file(), file()));

        verify(spotImageMapper, times(2)).insertImage(argThat(img -> "N".equals(img.getRepImgYn())));
    }

    @Test
    void 대표_이미지가_없으면_첫_장만_대표가_된다() throws Exception {
        when(spotImageMapper.findImagesBySpotId(1L)).thenReturn(List.of());

        spotImageService.saveSpotImages(1L, List.of(file(), file()));

        verify(spotImageMapper, times(1)).insertImage(argThat(img -> "Y".equals(img.getRepImgYn())));
        verify(spotImageMapper, times(1)).insertImage(argThat(img -> "N".equals(img.getRepImgYn())));
    }

    @Test
    void 대표_이미지를_삭제하면_남은_이미지가_대표가_되고_파일도_삭제된다() {
        when(spotImageMapper.findImageById(1L)).thenReturn(image(1L, "Y", "a.jpg"));
        when(spotImageMapper.findImagesBySpotId(1L)).thenReturn(List.of(image(2L, "N", "b.jpg"), image(3L, "N", "c.jpg")));

        spotImageService.deleteSpotImage(1L);

        verify(spotImageMapper).deleteImage(1L);
        verify(spotImageMapper).setRepImage(2L);
        verifyDeletedAfterCommit("a.jpg");
    }

    @Test
    void 대표가_아닌_이미지를_삭제하면_대표는_그대로다() {
        when(spotImageMapper.findImageById(2L)).thenReturn(image(2L, "N", "b.jpg"));

        spotImageService.deleteSpotImage(2L);

        verify(spotImageMapper, never()).setRepImage(any());
    }

    @Test
    void 기본_제공_이미지와_관광지에_등록된_이미지의_파일은_삭제하지_않는다() {
        when(spotImageMapper.countImagesByUrl("/images/upload/spots/used.jpg")).thenReturn(1);

        spotImageService.deleteUnusedFiles(List.of("/images/haeundae.jpg", "/images/upload/spots/used.jpg",
                "/images/upload/spots/unused.jpg"));

        verifyDeletedAfterCommit("unused.jpg");
    }

    private void verifyDeletedAfterCommit(String fileName) {
        verify(fileService).deleteFilesOnCompletion(List.of("upload/spots" + File.separator + fileName),
                TransactionSynchronization.STATUS_COMMITTED);
        verify(fileService, never()).deleteFilesOnCompletion(any(), eq(TransactionSynchronization.STATUS_ROLLED_BACK));
    }

    private MultipartFile file() {
        return new MockMultipartFile("images", "a.jpg", "image/jpeg", new byte[] { 1 });
    }

    private SpotImageDto image(Long id, String repImgYn, String fileName) {
        SpotImageDto image = new SpotImageDto();
        image.setId(id);
        image.setTouristSpotId(1L);
        image.setRepImgYn(repImgYn);
        image.setImageUrl("/images/upload/spots/" + fileName);
        return image;
    }
}
