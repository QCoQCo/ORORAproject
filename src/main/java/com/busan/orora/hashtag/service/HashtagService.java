package com.busan.orora.hashtag.service;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.hashtag.dto.HashtagDto;
import com.busan.orora.hashtag.mapper.HashtagMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class HashtagService {
    private static final int MAX_NAME_LENGTH = 50;

    @Autowired
    private HashtagMapper hashtagMapper;

    public List<HashtagDto> getAllHashtags() {
        return hashtagMapper.findAllHashtags();
    }

    public HashtagDto getHashtagById(Long id) {
        return hashtagMapper.findHashtagById(id);
    }

    public HashtagDto getHashtagByName(String name) {
        return hashtagMapper.findHashtagByName(name);
    }

    public List<HashtagDto> getHashtagsBySpotId(Long spotId) {
        return hashtagMapper.findHashtagsBySpotId(spotId);
    }

    public List<HashtagDto> getHashtagsBySpotIds(List<Long> spotIds) {
        if (spotIds == null || spotIds.isEmpty()) {
            return List.of();
        }
        return hashtagMapper.findHashtagsBySpotIds(spotIds);
    }

    /**
     * 관광지의 해시태그를 전달받은 이름 목록으로 바꿉니다. 없는 해시태그는 새로 만듭니다.
     */
    @Transactional
    public void replaceSpotHashtags(Long spotId, List<String> names) {
        hashtagMapper.deleteSpotHashtags(spotId);
        if (names == null) {
            return;
        }

        // 같은 태그를 두 번 입력해도 한 번만 연결 (DB는 대소문자를 구분하지 않으므로 이름이 아닌 ID로 비교)
        Set<Long> hashtagIds = new LinkedHashSet<>();
        for (String rawName : names) {
            String name = rawName.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > MAX_NAME_LENGTH) {
                throw new UserFacingException("해시태그는 " + MAX_NAME_LENGTH + "자 이하로 입력해주세요.");
            }
            HashtagDto hashtag = hashtagMapper.findHashtagByName(name);
            if (hashtag == null) {
                hashtag = new HashtagDto();
                hashtag.setName(name);
                hashtagMapper.insertHashtag(hashtag);
            }
            hashtagIds.add(hashtag.getId());
        }
        for (Long hashtagId : hashtagIds) {
            hashtagMapper.insertSpotHashtag(spotId, hashtagId);
        }
    }

    // 여기서부터 작성
    public List<HashtagDto> getTouristSpotHashtags() {
        return hashtagMapper.selectTouristSpotHashtags();
    }

}
