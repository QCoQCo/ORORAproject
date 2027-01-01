package com.busan.orora.review.mapper;

import com.busan.orora.review.dto.ReviewDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface ReviewMapper {

    List<Map<String, Object>> findReviewsBySpotId(@Param("spotId") Long spotId);

    List<ReviewDto> findReviewsByUserId(@Param("userId") Long userId);

    ReviewDto findReviewById(@Param("id") Long id);

    void insertReview(ReviewDto reviewDto);

    void updateReview(ReviewDto reviewDto);

    void deleteReview(@Param("id") Long id);

    Double getAverageRating(@Param("spotId") Long spotId);

    Integer getRatingCount(@Param("spotId") Long spotId);

    List<Map<String, Object>> getRatingStatsBySpotIds(@Param("spotIds") List<Long> spotIds);

    // 신고 목록 조회 (관리자용)
    List<Map<String, Object>> findAllReports();

    // 댓글 신고 목록 조회 (관리자용)
    List<Map<String, Object>> findAllCommentReports();

    // 사용자별 리뷰 조회 (관광지 정보 포함)
    List<Map<String, Object>> findReviewsByUserIdWithSpotInfo(@Param("userId") Long userId);

    // 사용자가 좋아요 누른 리뷰 조회
    List<Map<String, Object>> findLikedReviewsByUserId(@Param("userId") Long userId);

    // 리뷰별 댓글 목록 조회
    List<Map<String, Object>> findCommentsByReviewId(@Param("reviewId") Long reviewId);

    // 댓글 작성
    void insertComment(@Param("reviewId") Long reviewId, @Param("userId") Long userId,
            @Param("content") String content);

    // 댓글 수정
    void updateComment(@Param("commentId") Long commentId, @Param("userId") Long userId,
            @Param("content") String content);

    // 댓글 삭제
    void deleteComment(@Param("commentId") Long commentId, @Param("userId") Long userId);

    // 댓글 작성자 확인
    Long findCommentUserId(@Param("commentId") Long commentId);

    // 댓글 신고
    void insertCommentReport(@Param("commentId") Long commentId, @Param("userId") Long userId,
            @Param("reason") String reason);

    // 리뷰 신고
    void insertReviewReport(@Param("reviewId") Long reviewId, @Param("userId") Long userId,
            @Param("reason") String reason);

    // 리뷰 신고 상태 업데이트
    int updateReviewReportStatus(@Param("reportId") Long reportId, @Param("statusCode") String statusCode);

    // 리뷰 신고 삭제
    void deleteReviewReport(@Param("reportId") Long reportId);

    // 댓글 신고 상태 업데이트
    int updateCommentReportStatus(@Param("reportId") Long reportId, @Param("statusCode") String statusCode);

    // 댓글 신고 삭제
    void deleteCommentReport(@Param("reportId") Long reportId);

    // 리뷰 신고 중복 확인
    Long findReviewReportByUserAndReview(@Param("userId") Long userId, @Param("reviewId") Long reviewId);

    // 댓글 신고 중복 확인
    Long findCommentReportByUserAndComment(@Param("userId") Long userId, @Param("commentId") Long commentId);

    // 리뷰 이미지 저장
    void insertReviewImage(@Param("reviewId") Long reviewId, @Param("imageUrl") String imageUrl,
            @Param("imageOrder") Integer imageOrder, @Param("altText") String altText);

    // 리뷰 이미지 조회
    List<Map<String, Object>> findReviewImagesByReviewId(@Param("reviewId") Long reviewId);

    // 여러 리뷰의 이미지를 한 번에 조회 (N+1 방지)
    List<Map<String, Object>> findReviewImagesByReviewIds(@Param("reviewIds") List<Long> reviewIds);

    // 리뷰 이미지 삭제
    void deleteReviewImage(@Param("imageId") Long imageId, @Param("reviewId") Long reviewId);

    // 사용자별 댓글 조회 (리뷰 및 관광지 정보 포함)
    List<Map<String, Object>> findCommentsByUserId(@Param("userId") Long userId);

    // 신고된 리뷰의 ID(contentId)와 작성자(userId) 조회
    Map<String, Object> findReviewReportTarget(@Param("reportId") Long reportId);

    // 신고된 댓글의 ID(contentId)와 작성자(userId) 조회
    Map<String, Object> findCommentReportTarget(@Param("reportId") Long reportId);

    // 리뷰 숨김 (신고 처리)
    void hideReview(@Param("id") Long id);

    // 댓글 숨김 (신고 처리)
    void hideComment(@Param("id") Long id);
}
