package com.busan.orora.spot.controller;

import com.busan.orora.common.util.ErrorMessages;
import com.busan.orora.hashtag.dto.HashtagDto;
import com.busan.orora.hashtag.service.HashtagService;
import com.busan.orora.region.dto.RegionDto;
import com.busan.orora.region.service.RegionService;
import com.busan.orora.common.service.FileService;
import com.busan.orora.common.util.SessionUtil;
import com.busan.orora.common.util.UrlUtil;
import com.busan.orora.spot.dto.SpotDto;
import com.busan.orora.spot.dto.SpotImageDto;
import com.busan.orora.spot.dto.SpotRequestDto;
import com.busan.orora.spot.service.SpotImageService;
import com.busan.orora.spot.service.SpotRequestService;
import com.busan.orora.spot.service.SpotService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.servlet.http.HttpServletRequest;

import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class SpotController {
    private static final Logger logger = LoggerFactory.getLogger(SpotController.class);
    
    @Autowired
    private SpotService spotService;
    
    @Autowired
    private SpotImageService spotImageService;
    
    @Autowired
    private HashtagService hashtagService;
    
    @Autowired
    private RegionService regionService;
    
    @Autowired
    private SpotRequestService spotRequestService;
    
    @Autowired
    private FileService fileService;
    
    @Autowired
    private com.busan.orora.commoncode.service.CommonCodeService commonCodeService;
    
    @Value("${file.upload.spotImgLocation}")
    private String spotImgLocation;

    /**
     * 관광지 상세 정보 조회
     * ADMIN은 비활성화된 관광지와 비활성화된 카테고리의 관광지도 조회할 수 있습니다.
     * (권한은 요청 값이 아닌 세션의 로그인 정보로 판단)
     * @param id 관광지 ID
     * @return 관광지 상세 정보 (이미지, 해시태그, 지역 정보 포함)
     */
    @GetMapping("/tourist-spots/{id}")
    public ResponseEntity<Map<String, Object>> getTouristSpotDetail(
            @PathVariable Long id,
            HttpServletRequest request) {
        try {
            // 1. 관광지 기본 정보 조회
            SpotDto spot = spotService.getSpotById(id);
            if (spot == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
            }

            // 비활성화된 관광지는 ADMIN만 조회 가능
            boolean isAdmin = SessionUtil.isAdmin(request);
            if (Boolean.FALSE.equals(spot.getIsActive()) && !isAdmin) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "비활성화된 관광지는 접근할 수 없습니다."));
            }

            // 2. 카테고리 활성 상태 확인
            boolean categoryActive = true;
            if (spot.getCategoryCode() != null) {
                com.busan.orora.commoncode.dto.CommonCodeDto categoryCode = 
                    commonCodeService.getCodeByGroupAndCode("SPOT_CATEGORY", spot.getCategoryCode());
                if (categoryCode == null || categoryCode.getIsActive() == null || !categoryCode.getIsActive()) {
                    categoryActive = false;
                    // ADMIN이 아닌 경우 비활성화된 카테고리 접근 차단
                    if (!isAdmin) {
                        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                            .body(Map.of("error", "비활성화된 카테고리의 관광지는 접근할 수 없습니다."));
                    }
                }
            }

            // 3. 조회수 증가
            spotService.incrementViewCount(id);
            
            // 4. 이미지 목록 조회
            List<SpotImageDto> images = spotImageService.getImagesBySpotId(id);
            
            // 5. 해시태그 목록 조회
            List<HashtagDto> hashtags = hashtagService.getHashtagsBySpotId(id);
            
            // 6. 지역 정보 조회
            RegionDto region = null;
            if (spot.getRegionId() != null) {
                region = regionService.getRegionById(spot.getRegionId());
            }

            // 7. 응답 데이터 구성 (증가된 조회수 반영)
            Map<String, Object> response = new HashMap<>();
            response.put("id", spot.getId());
            response.put("title", spot.getTitle());
            response.put("description", spot.getDescription());
            response.put("linkUrl", spot.getLinkUrl());
            response.put("categoryCode", spot.getCategoryCode());
            response.put("categoryActive", categoryActive);
            response.put("latitude", spot.getLatitude());
            response.put("longitude", spot.getLongitude());
            response.put("isActive", spot.getIsActive());
            response.put("viewCount", (spot.getViewCount() != null ? spot.getViewCount() : 0) + 1);
            response.put("createdAt", spot.getCreatedAt());
            response.put("updatedAt", spot.getUpdatedAt());

            // 이미지 배열 구성 (프론트엔드에서 기대하는 형식)
            List<Map<String, Object>> imageList = images.stream()
                .map(img -> {
                    Map<String, Object> imgMap = new HashMap<>();
                    imgMap.put("id", img.getId());
                    imgMap.put("imageUrl", img.getImageUrl());
                    imgMap.put("order", img.getRegTime() != null ? img.getRegTime().toString() : "");
                    return imgMap;
                })
                .collect(Collectors.toList());
            response.put("images", imageList);

            // 해시태그 배열 구성 (이름만 추출)
            List<String> hashtagNames = hashtags.stream()
                .map(HashtagDto::getName)
                .collect(Collectors.toList());
            response.put("hashtags", hashtagNames);

            // 지역 정보 구성
            if (region != null) {
                Map<String, Object> regionMap = new HashMap<>();
                regionMap.put("id", region.getId());
                regionMap.put("name", region.getName());
                regionMap.put("areaCode", region.getAreaCode());
                response.put("region", regionMap);
            }

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("관광지 상세 정보 조회 중 오류 발생", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 모든 활성화된 관광지를 지역별로 그룹화하여 조회
     * @return 지역별로 그룹화된 관광지 데이터
     */
    @GetMapping("/tourist-spots")
    public ResponseEntity<Map<String, Object>> getAllSpotsByRegion() {
        try {
            Map<String, Object> result = spotService.getAllSpotsGroupedByRegion();
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            logger.error("관광지 목록 조회 중 오류 발생", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    /**
     * 사진 등록 신청 API
     * @param spotId 관광지 ID
     * @param image 업로드된 이미지 파일
     * @param description 사진 설명
     * @return 신청 결과
     */
    @PostMapping(value = "/spot-requests/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitPhotoRequest(
            @RequestParam("spotId") Long spotId,
            @RequestParam("image") MultipartFile image,
            @RequestParam(value = "description", required = false) String description,
            HttpServletRequest httpRequest) {
        Map<String, Object> response = new HashMap<>();

        try {
            // 0. 신청자는 요청 값이 아닌 세션에서 확인
            Long userId = SessionUtil.getLoginUserId(httpRequest);
            if (userId == null) {
                response.put("success", false);
                response.put("message", "로그인이 필요합니다.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            // 1. 파일 검증
            if (image == null || image.isEmpty()) {
                response.put("success", false);
                response.put("message", "사진을 선택해주세요.");
                return ResponseEntity.badRequest().body(response);
            }

            // 2. 파일 저장
            String oriImgName = image.getOriginalFilename();
            String imgName = fileService.uploadFile(spotImgLocation, oriImgName, image.getBytes());
            String imgUrl = "/images/upload/spots/" + imgName;

            // 3. 신청 정보 생성
            SpotRequestDto requestDto = new SpotRequestDto();
            requestDto.setUserId(userId);
            requestDto.setTouristSpotId(spotId);
            requestDto.setRequestType("photo");
            requestDto.setImageUrl(imgUrl);
            requestDto.setImgName(imgName);
            requestDto.setOriImgName(oriImgName);
            requestDto.setDescription(description != null ? description : "");
            requestDto.setStatus("pending");

            // 4. DB에 저장
            spotRequestService.addRequest(requestDto);

            response.put("success", true);
            response.put("message", "사진 등록 신청이 완료되었습니다. 관리자 검토 후 반영됩니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("신청 처리 중 오류 발생", e);
            response.put("success", false);
            response.put("message", ErrorMessages.userMessage(e, "신청 중 오류가 발생했습니다."));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * 관광지 추가 신청 API
     * @param spotTitle 관광지명
     * @param regionId 지역 ID
     * @param linkUrl 링크 URL (선택)
     * @param hashtags 해시태그 (선택)
     * @param description 설명 (선택)
     * @param image 이미지 파일 (선택)
     * @return 신청 결과
     */
    @PostMapping(value = "/spot-requests/spot", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitSpotRequest(
            @RequestParam("spotTitle") String spotTitle,
            @RequestParam("regionId") Long regionId,
            @RequestParam(value = "linkUrl", required = false) String linkUrl,
            @RequestParam(value = "hashtags", required = false) String hashtags,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "latitude", required = false) Double latitude,
            @RequestParam(value = "longitude", required = false) Double longitude,
            @RequestParam(value = "address", required = false) String address,
            @RequestParam(value = "image", required = false) MultipartFile image,
            @RequestParam(value = "images", required = false) List<MultipartFile> images,
            HttpServletRequest httpRequest) {
        Map<String, Object> response = new HashMap<>();

        try {
            // 0. 신청자는 요청 값이 아닌 세션에서 확인
            Long userId = SessionUtil.getLoginUserId(httpRequest);
            if (userId == null) {
                response.put("success", false);
                response.put("message", "로그인이 필요합니다.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            // 1. 필수 필드 검증
            if (spotTitle == null || spotTitle.trim().isEmpty()) {
                response.put("success", false);
                response.put("message", "관광지명을 입력해주세요.");
                return ResponseEntity.badRequest().body(response);
            }
            
            if (regionId == null) {
                response.put("success", false);
                response.put("message", "지역을 선택해주세요.");
                return ResponseEntity.badRequest().body(response);
            }

            if (!UrlUtil.isSafeLinkUrl(linkUrl)) {
                response.put("success", false);
                response.put("message", "링크는 http:// 또는 https://로 시작하는 주소만 입력할 수 있습니다.");
                return ResponseEntity.badRequest().body(response);
            }

            // 2. 이미지 파일 처리 (선택사항)
            // 여러 이미지를 모두 저장하고 URL을 쉼표로 구분하여 저장
            List<String> imageUrls = new ArrayList<>();
            List<String> imgNames = new ArrayList<>();
            List<String> oriImgNames = new ArrayList<>();
            
            // 단일 이미지 처리
            if (image != null && !image.isEmpty()) {
                String oriName = image.getOriginalFilename();
                String savedName = fileService.uploadFile(spotImgLocation, oriName, image.getBytes());
                imageUrls.add("/images/upload/spots/" + savedName);
                imgNames.add(savedName);
                oriImgNames.add(oriName);
            }
            
            // 다중 이미지 처리
            if (images != null && !images.isEmpty()) {
                for (MultipartFile img : images) {
                    if (img != null && !img.isEmpty()) {
                        String oriName = img.getOriginalFilename();
                        String savedName = fileService.uploadFile(spotImgLocation, oriName, img.getBytes());
                        imageUrls.add("/images/upload/spots/" + savedName);
                        imgNames.add(savedName);
                        oriImgNames.add(oriName);
                    }
                }
            }
            
            // URL들을 쉼표로 구분하여 저장
            String imageUrl = imageUrls.isEmpty() ? null : String.join(",", imageUrls);
            String imgName = imgNames.isEmpty() ? null : String.join(",", imgNames);
            String oriImgName = oriImgNames.isEmpty() ? null : String.join(",", oriImgNames);

            // 3. 신청 정보 생성
            SpotRequestDto requestDto = new SpotRequestDto();
            requestDto.setUserId(userId);
            requestDto.setRequestType("spot");
            requestDto.setSpotTitle(spotTitle);
            requestDto.setRegionId(regionId);
            requestDto.setLinkUrl(linkUrl);
            requestDto.setHashtags(hashtags);
            requestDto.setDescription(description);
            requestDto.setImageUrl(imageUrl);
            requestDto.setImgName(imgName);
            requestDto.setOriImgName(oriImgName);
            requestDto.setStatus("pending");
            
            // 위치 정보 설정
            requestDto.setLatitude(latitude);
            requestDto.setLongitude(longitude);
            requestDto.setAddress(address);

            // 4. DB에 저장
            spotRequestService.addRequest(requestDto);

            response.put("success", true);
            response.put("message", "관광지 추가 신청이 완료되었습니다. 관리자 검토 후 반영됩니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("신청 처리 중 오류 발생", e);
            response.put("success", false);
            response.put("message", ErrorMessages.userMessage(e, "신청 중 오류가 발생했습니다."));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * 관광지 정보 수정요청 API
     * @param spotId 관광지 ID
     * @param content 수정 요청 내용
     * @param image 참고 이미지 파일 (선택사항)
     * @return 신청 결과
     */
    @PostMapping(value = "/spot-requests/edit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitSpotEditRequest(
            @RequestParam("spotId") Long spotId,
            @RequestParam("content") String content,
            @RequestParam(value = "image", required = false) MultipartFile image,
            HttpServletRequest httpRequest) {
        Map<String, Object> response = new HashMap<>();

        try {
            // 0. 신청자는 요청 값이 아닌 세션에서 확인
            Long userId = SessionUtil.getLoginUserId(httpRequest);
            if (userId == null) {
                response.put("success", false);
                response.put("message", "로그인이 필요합니다.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            // 1. 필수 필드 검증
            if (content == null || content.trim().isEmpty()) {
                response.put("success", false);
                response.put("message", "수정 요청 내용을 입력해주세요.");
                return ResponseEntity.badRequest().body(response);
            }

            // 2. 이미지 파일 처리 (선택사항)
            String imageUrl = null;
            String imgName = null;
            String oriImgName = null;
            
            if (image != null && !image.isEmpty()) {
                oriImgName = image.getOriginalFilename();
                imgName = fileService.uploadFile(spotImgLocation, oriImgName, image.getBytes());
                imageUrl = "/images/upload/spots/" + imgName;
            }

            // 3. 신청 정보 생성
            SpotRequestDto requestDto = new SpotRequestDto();
            requestDto.setUserId(userId);
            requestDto.setTouristSpotId(spotId);
            requestDto.setRequestType("edit");
            requestDto.setDescription(content);
            requestDto.setImageUrl(imageUrl);
            requestDto.setImgName(imgName);
            requestDto.setOriImgName(oriImgName);
            requestDto.setStatus("pending");

            // 4. DB에 저장
            spotRequestService.addRequest(requestDto);

            response.put("success", true);
            response.put("message", "관광지 정보 수정요청이 완료되었습니다. 관리자 검토 후 반영됩니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("신청 처리 중 오류 발생", e);
            response.put("success", false);
            response.put("message", ErrorMessages.userMessage(e, "신청 중 오류가 발생했습니다."));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    /**
     * 내 신청 목록 조회 API (마이페이지용)
     * 사용자는 요청 값이 아닌 세션에서 확인하므로 본인의 신청만 조회됩니다.
     * @return 신청 목록 (최신순)
     */
    @GetMapping("/users/me/spot-requests")
    public ResponseEntity<Map<String, Object>> getMySpotRequests(HttpServletRequest httpRequest) {
        Map<String, Object> response = new HashMap<>();

        try {
            Long userId = SessionUtil.getLoginUserId(httpRequest);
            if (userId == null) {
                response.put("success", false);
                response.put("message", "로그인이 필요합니다.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            List<Map<String, Object>> requests = spotRequestService.getRequestsByUserId(userId).stream()
                    .map(this::toMyRequestMap)
                    .collect(Collectors.toList());

            response.put("success", true);
            response.put("requests", requests);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("내 신청 목록 조회 중 오류 발생", e);
            response.put("success", false);
            response.put("message", ErrorMessages.userMessage(e, "신청 목록을 불러오는 중 오류가 발생했습니다."));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }

    private Map<String, Object> toMyRequestMap(SpotRequestDto request) {
        Map<String, Object> requestMap = new HashMap<>();
        requestMap.put("id", request.getId());
        requestMap.put("type", request.getRequestType());
        // 관광지 추가 신청은 승인 전이라 연결된 관광지가 없으므로 신청한 이름을 사용
        requestMap.put("spotName", request.getSpotName() != null ? request.getSpotName() : request.getSpotTitle());
        requestMap.put("imageUrl", request.getImageUrl());
        requestMap.put("description", request.getDescription());
        requestMap.put("status", request.getStatus());
        requestMap.put("rejectReason", request.getRejectReason());
        // DB 시각은 UTC이므로 시간대를 붙여 보냄 (없으면 화면에서 한국 시간으로 잘못 해석됨)
        requestMap.put("createdAt",
                request.getCreatedAt() != null ? request.getCreatedAt().atOffset(ZoneOffset.UTC).toString() : null);
        return requestMap;
    }

    /**
     * 신청 취소 API (사용자용)
     * @param requestId 신청 ID
     * @return 취소 결과
     */
    @DeleteMapping("/spot-requests/{requestId}")
    public ResponseEntity<Map<String, Object>> cancelSpotRequest(
            @PathVariable Long requestId,
            HttpServletRequest httpRequest) {
        Map<String, Object> response = new HashMap<>();

        try {
            // 0. 본인 확인용 사용자 ID는 요청 값이 아닌 세션에서 확인
            Long userId = SessionUtil.getLoginUserId(httpRequest);
            if (userId == null) {
                response.put("success", false);
                response.put("message", "로그인이 필요합니다.");
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
            }

            // 1. 신청 정보 조회
            SpotRequestDto request = spotRequestService.getRequestById(requestId);
            if (request == null) {
                response.put("success", false);
                response.put("message", "신청을 찾을 수 없습니다.");
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
            }

            // 2. 본인 확인
            if (!request.getUserId().equals(userId)) {
                response.put("success", false);
                response.put("message", "본인의 신청만 취소할 수 있습니다.");
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
            }

            // 3. 상태 확인 (대기중인 신청만 취소 가능)
            if (!"pending".equals(request.getStatus())) {
                response.put("success", false);
                response.put("message", "대기중인 신청만 취소할 수 있습니다.");
                return ResponseEntity.badRequest().body(response);
            }

            // 4. 신청 삭제
            spotRequestService.deleteRequest(requestId);

            response.put("success", true);
            response.put("message", "신청이 취소되었습니다.");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            logger.error("신청 취소 중 오류 발생", e);
            response.put("success", false);
            response.put("message", ErrorMessages.userMessage(e, "신청 취소 중 오류가 발생했습니다."));
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    }
}

