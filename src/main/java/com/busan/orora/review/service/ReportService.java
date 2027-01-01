package com.busan.orora.review.service;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.review.mapper.ReviewMapper;
import com.busan.orora.user.service.UserService;

/**
 * 리뷰·댓글 신고 처리 (관리자용).
 * 신고 상태, 계정 정지, 콘텐츠 숨김을 한 트랜잭션으로 묶어 일부만 적용되지 않게 합니다.
 */
@Service
public class ReportService {

    /** 콘텐츠만 숨기고 계정은 정지하지 않음 */
    private static final String CONTENT_HIDE = "content_hide";
    private static final String PERMANENT_BAN = "permanent_ban";
    private static final Map<String, Integer> TEMPORARY_BAN_DAYS = Map.of(
            "temp_ban_1", 1, "temp_ban_3", 3, "temp_ban_7", 7, "temp_ban_30", 30);

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private UserService userService;

    /**
     * 신고를 처리완료로 바꾸고 처벌을 적용합니다.
     *
     * @param commentReport 댓글 신고이면 true, 리뷰 신고이면 false
     * @param penaltyType   content_hide, temp_ban_1, temp_ban_3, temp_ban_7, temp_ban_30, permanent_ban
     * @param hideContent   정지와 함께 콘텐츠도 숨길지 여부
     * @param adminId       처리하는 관리자 ID
     */
    @Transactional
    public void resolve(Long reportId, boolean commentReport, String penaltyType, boolean hideContent, Long adminId) {
        boolean suspend = PERMANENT_BAN.equals(penaltyType) || TEMPORARY_BAN_DAYS.containsKey(penaltyType);
        if (!suspend && !CONTENT_HIDE.equals(penaltyType)) {
            throw new UserFacingException("처벌 유형을 선택해주세요.");
        }

        updateStatus(reportId, commentReport, "RESOLVED");

        Map<String, Object> target = commentReport
                ? reviewMapper.findCommentReportTarget(reportId)
                : reviewMapper.findReviewReportTarget(reportId);
        if (suspend) {
            // 무기한 정지는 일수가 없음(null)
            userService.suspendUser(((Number) target.get("userId")).longValue(), TEMPORARY_BAN_DAYS.get(penaltyType),
                    adminId);
        }
        if (hideContent || CONTENT_HIDE.equals(penaltyType)) {
            Long contentId = ((Number) target.get("contentId")).longValue();
            if (commentReport) {
                reviewMapper.hideComment(contentId);
            } else {
                reviewMapper.hideReview(contentId);
            }
        }
    }

    /** 신고를 반려합니다. */
    @Transactional
    public void dismiss(Long reportId, boolean commentReport) {
        updateStatus(reportId, commentReport, "DISMISSED");
    }

    private void updateStatus(Long reportId, boolean commentReport, String statusCode) {
        int updated = commentReport
                ? reviewMapper.updateCommentReportStatus(reportId, statusCode)
                : reviewMapper.updateReviewReportStatus(reportId, statusCode);
        if (updated == 0) {
            throw new UserFacingException("이미 처리되었거나 없는 신고입니다.");
        }
    }
}
