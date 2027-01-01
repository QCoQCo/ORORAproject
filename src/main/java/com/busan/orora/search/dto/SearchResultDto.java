package com.busan.orora.search.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultDto {
    private String type; // "spot", "review", "hashtag", "comment"
    private Long id;
    private String title;
    private String content;
    private String description;
    private String linkUrl;
    private Long touristSpotId;
    private String touristSpotTitle;
    private Long userId;
    private String userName;
    // DB 시각은 UTC이므로 시간대(Z)를 붙여 보냄 (없으면 화면에서 한국 시간으로 잘못 해석됨)
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime createdAt;
    private Integer rating;
    private String hashtagName;
    private Long reviewId;
    private String reviewTitle;
}
