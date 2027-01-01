package com.busan.orora.spot.service;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.spot.dto.SpotRequestDto;
import com.busan.orora.spot.mapper.SpotRequestMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class SpotRequestService {
    /** 한 사용자가 검토 대기 상태로 둘 수 있는 신청 수 */
    private static final int MAX_PENDING_PER_USER = 10;

    @Autowired
    private SpotRequestMapper spotRequestMapper;

    @Autowired
    private SpotImageService spotImageService;

    // 모든 신청 목록 조회
    public List<SpotRequestDto> getAllRequests() {
        return spotRequestMapper.findAllRequests();
    }

    // 신청 ID로 조회
    public SpotRequestDto getRequestById(Long id) {
        return spotRequestMapper.findRequestById(id);
    }

    // 사용자별 신청 목록 조회
    public List<SpotRequestDto> getRequestsByUserId(Long userId) {
        return spotRequestMapper.findRequestsByUserId(userId);
    }

    // 상태별 신청 목록 조회
    public List<SpotRequestDto> getRequestsByStatus(String status) {
        return spotRequestMapper.findRequestsByStatus(status);
    }

    // 신청 유형별 조회
    public List<SpotRequestDto> getRequestsByType(String requestType) {
        return spotRequestMapper.findRequestsByType(requestType);
    }

    /**
     * 신청 추가. 첨부한 이미지를 함께 저장하며, 실패하면 저장한 파일도 삭제됩니다.
     */
    @Transactional(rollbackFor = Exception.class)
    public SpotRequestDto addRequest(SpotRequestDto requestDto, List<MultipartFile> images) throws Exception {
        if (spotRequestMapper.countPendingByUserId(requestDto.getUserId()) >= MAX_PENDING_PER_USER) {
            throw new UserFacingException(
                    "검토 중인 신청이 " + MAX_PENDING_PER_USER + "건입니다. 처리된 후 다시 신청해주세요.");
        }

        List<String> imageUrls = new ArrayList<>();
        List<String> imgNames = new ArrayList<>();
        List<String> oriImgNames = new ArrayList<>();
        for (MultipartFile image : images) {
            String imgName = spotImageService.upload(image);
            imageUrls.add(SpotImageService.SPOT_IMAGE_URL_PREFIX + imgName);
            imgNames.add(imgName);
            oriImgNames.add(image.getOriginalFilename());
        }
        // 여러 이미지는 쉼표로 구분하여 저장
        if (!images.isEmpty()) {
            requestDto.setImageUrl(String.join(",", imageUrls));
            requestDto.setImgName(String.join(",", imgNames));
            String oriImgName = String.join(",", oriImgNames);
            // 원본 파일명은 참고용이므로 컬럼 길이(255자)에 맞춰 자름
            requestDto.setOriImgName(oriImgName.length() > 255 ? oriImgName.substring(0, 255) : oriImgName);
        }

        requestDto.setStatus("pending");
        spotRequestMapper.insertRequest(requestDto);
        return spotRequestMapper.findRequestById(requestDto.getId());
    }

    /**
     * 신청 승인. 중간에 실패하면 이미지 등록과 상태 변경이 모두 롤백됩니다.
     *
     * @param id            신청 ID
     * @param touristSpotId 관광지 추가 신청일 때, 관리자가 만든 관광지 ID
     */
    @Transactional
    public void approveRequest(Long id, Long touristSpotId) {
        SpotRequestDto request = getPendingRequest(id);

        if ("photo".equals(request.getRequestType())) {
            // 사진 추가 신청: 사진을 관광지에 추가
            if (request.getTouristSpotId() == null) {
                throw new UserFacingException("관광지 ID가 없습니다.");
            }
            registerImages(request.getTouristSpotId(), request);
        } else if ("spot".equals(request.getRequestType()) && touristSpotId != null) {
            // 관광지 추가 신청: 관광지는 관리자 화면에서 먼저 만들고, 여기서는 신청과 이미지를 연결
            spotRequestMapper.updateRequestTouristSpotId(id, touristSpotId);
            registerImages(touristSpotId, request);
        }

        spotRequestMapper.updateRequestStatus(id, "approved", null);
    }

    /** 신청 이미지를 관광지 이미지로 등록 (대표 이미지가 없으면 첫 이미지를 대표로 설정) */
    private void registerImages(Long touristSpotId, SpotRequestDto request) {
        boolean hasRepImage = spotImageService.hasRepresentativeImage(touristSpotId);
        for (String imageUrl : imageUrlsOf(request)) {
            spotImageService.addImageByUrl(touristSpotId, imageUrl, !hasRepImage);
            hasRepImage = true;
        }
    }

    /** 신청 거부. 첨부 이미지는 더 쓰지 않으므로 커밋 후 파일도 삭제합니다. */
    @Transactional
    public void rejectRequest(Long id, String rejectReason) {
        SpotRequestDto request = getPendingRequest(id);
        spotRequestMapper.updateRequestStatus(id, "rejected", rejectReason);
        spotRequestMapper.clearRequestImages(id);
        spotImageService.deleteUnusedFiles(imageUrlsOf(request));
    }

    /** 이미 처리된 신청을 다시 승인·거부하지 못하도록 대기 중인 신청만 반환 */
    private SpotRequestDto getPendingRequest(Long id) {
        SpotRequestDto request = spotRequestMapper.findRequestById(id);
        if (request == null) {
            throw new UserFacingException("신청을 찾을 수 없습니다.");
        }
        if (!"pending".equals(request.getStatus())) {
            throw new UserFacingException("이미 처리된 신청입니다.");
        }
        return request;
    }

    /** 신청 삭제. 관광지 이미지로 쓰이지 않는 첨부 이미지는 커밋 후 파일도 삭제합니다. */
    @Transactional
    public void deleteRequest(Long id) {
        SpotRequestDto request = spotRequestMapper.findRequestById(id);
        if (request == null) {
            throw new UserFacingException("신청을 찾을 수 없습니다.");
        }
        spotRequestMapper.deleteRequest(id);
        spotImageService.deleteUnusedFiles(imageUrlsOf(request));
    }

    private List<String> imageUrlsOf(SpotRequestDto request) {
        if (request.getImageUrl() == null) {
            return List.of();
        }
        return Arrays.stream(request.getImageUrl().split(","))
                .map(String::trim)
                .filter(url -> !url.isEmpty())
                .toList();
    }
}
