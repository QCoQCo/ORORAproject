package com.busan.orora.like.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchSpotLikeListByUserDto {
    private Long spotId;
    private String title;
    private String description;
    // DB 시각은 UTC이므로 시간대(Z)를 붙여 보냄 (없으면 화면에서 한국 시간으로 잘못 해석됨)
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'")
    private LocalDateTime likedAt;
}
