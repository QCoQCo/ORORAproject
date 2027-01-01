package com.busan.orora.review.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.review.mapper.ReviewMapper;
import com.busan.orora.user.service.UserService;

/**
 * 신고 처리 테스트 (정지 기간, 숨김 처리, 중복 처리 방지)
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    private static final Long ADMIN_ID = 9L;

    @Mock
    private ReviewMapper reviewMapper;
    @Mock
    private UserService userService;

    @InjectMocks
    private ReportService reportService;

    @Test
    void 기간_정지는_일수와_함께_작성자에게_적용되고_리뷰는_숨겨진다() {
        when(reviewMapper.updateReviewReportStatus(1L, "RESOLVED")).thenReturn(1);
        when(reviewMapper.findReviewReportTarget(1L)).thenReturn(Map.of("contentId", 5, "userId", 7));

        reportService.resolve(1L, false, "temp_ban_7", true, ADMIN_ID);

        verify(userService).suspendUser(7L, 7, ADMIN_ID);
        verify(reviewMapper).hideReview(5L);
        verify(reviewMapper, never()).deleteReview(any());
    }

    @Test
    void 영구_정지는_기간이_없고_숨김을_선택하지_않으면_댓글은_그대로_둔다() {
        when(reviewMapper.updateCommentReportStatus(1L, "RESOLVED")).thenReturn(1);
        when(reviewMapper.findCommentReportTarget(1L)).thenReturn(Map.of("contentId", 5, "userId", 7));

        reportService.resolve(1L, true, "permanent_ban", false, ADMIN_ID);

        verify(userService).suspendUser(7L, null, ADMIN_ID);
        verify(reviewMapper, never()).hideComment(any());
    }

    @Test
    void 콘텐츠_숨김만_선택하면_계정은_정지하지_않는다() {
        when(reviewMapper.updateCommentReportStatus(1L, "RESOLVED")).thenReturn(1);
        when(reviewMapper.findCommentReportTarget(1L)).thenReturn(Map.of("contentId", 5, "userId", 7));

        reportService.resolve(1L, true, "content_hide", false, ADMIN_ID);

        verify(reviewMapper).hideComment(5L);
        verifyNoInteractions(userService);
    }

    @Test
    void 반려는_공통코드에_있는_DISMISSED로_저장한다() {
        when(reviewMapper.updateReviewReportStatus(1L, "DISMISSED")).thenReturn(1);

        reportService.dismiss(1L, false);

        verify(reviewMapper).updateReviewReportStatus(1L, "DISMISSED");
    }

    @Test
    void 이미_처리된_신고나_알_수_없는_처벌은_거부한다() {
        when(reviewMapper.updateReviewReportStatus(1L, "RESOLVED")).thenReturn(0);

        assertThrows(UserFacingException.class, () -> reportService.resolve(1L, false, "temp_ban_1", true, ADMIN_ID));
        assertThrows(UserFacingException.class, () -> reportService.resolve(1L, false, "warning", true, ADMIN_ID));

        verifyNoInteractions(userService);
        verify(reviewMapper, never()).hideReview(any());
    }
}
