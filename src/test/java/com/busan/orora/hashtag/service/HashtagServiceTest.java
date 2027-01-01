package com.busan.orora.hashtag.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.hashtag.dto.HashtagDto;
import com.busan.orora.hashtag.mapper.HashtagMapper;

/**
 * 관광지 해시태그 교체 테스트: 중복 입력과 길이 제한
 */
@ExtendWith(MockitoExtension.class)
class HashtagServiceTest {

    @Mock
    private HashtagMapper hashtagMapper;

    @InjectMocks
    private HashtagService hashtagService;

    @Test
    void 같은_태그를_두_번_입력해도_한_번만_연결한다() {
        HashtagDto cafe = new HashtagDto();
        cafe.setId(7L);
        when(hashtagMapper.findHashtagByName("cafe")).thenReturn(cafe);
        when(hashtagMapper.findHashtagByName("Cafe")).thenReturn(cafe);

        hashtagService.replaceSpotHashtags(1L, List.of("cafe", " Cafe ", ""));

        verify(hashtagMapper).deleteSpotHashtags(1L);
        verify(hashtagMapper, times(1)).insertSpotHashtag(1L, 7L);
        verify(hashtagMapper, never()).insertHashtag(any());
    }

    @Test
    void 해시태그가_50자를_넘으면_안내_문구와_함께_실패한다() {
        UserFacingException e = assertThrows(UserFacingException.class,
                () -> hashtagService.replaceSpotHashtags(1L, List.of("x".repeat(51))));

        assertEquals("해시태그는 50자 이하로 입력해주세요.", e.getMessage());
    }
}
