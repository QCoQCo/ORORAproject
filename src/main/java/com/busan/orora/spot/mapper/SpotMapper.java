package com.busan.orora.spot.mapper;

import com.busan.orora.spot.dto.SpotDto;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

@Mapper
public interface SpotMapper {
    void insertSpot(SpotDto spotDto);
    void updateSpot(SpotDto spotDto);
    void deleteSpot(@Param("id") Long id);
    List<SpotDto> findAllSpots();

    // 비활성 관광지를 포함한 전체 조회 (관리자용)
    List<SpotDto> findAllSpotsIncludingInactive();

    // 일반 사용자가 볼 수 있는 관광지 중 하나를 무작위로 조회
    Long findRandomActiveSpotId();

    List<SpotDto> findSpotsByRegion(@Param("regionId") Long regionId);
    SpotDto findSpotById(@Param("id") Long id);
    
    // 조회수 증가
    void incrementViewCount(@Param("id") Long id);
    
    // 조회수 조회
    Integer getViewCount(@Param("id") Long id);
}
