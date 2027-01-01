package com.busan.orora.commoncode.service;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.commoncode.dto.CommonCodeDto;
import com.busan.orora.commoncode.mapper.CommonCodeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class CommonCodeService {
    /** 코드 값을 프로그램에서 직접 사용하는 그룹. 삭제하면 로그인 등이 동작하지 않으므로 삭제할 수 없음 */
    static final Set<String> SYSTEM_GROUPS = Set.of("USER_ROLE", "USER_STATUS", "GENDER", "REPORT_STATUS",
            "LOGIN_TYPE", "SPOT_CATEGORY");

    /** 비활성화할 수 없는 그룹 (관리 화면 admin.js의 nonDeactivatableGroups와 같음) */
    private static final Set<String> ALWAYS_ACTIVE_GROUPS = Set.of("USER_STATUS", "GENDER", "REPORT_STATUS");

    @Autowired
    private CommonCodeMapper codeMapper;

    public List<CommonCodeDto> getAllCodes() {
        return codeMapper.findAllCodes();
    }

    public List<CommonCodeDto> getCodesByGroupCode(String groupCode) {
        return codeMapper.findCodesByGroupCode(groupCode);
    }

    public CommonCodeDto getCodeById(Long id) {
        return codeMapper.findCodeById(id);
    }

    public CommonCodeDto getCodeByGroupAndCode(String groupCode, String code) {
        return codeMapper.findCodeByGroupAndCode(groupCode, code);
    }

    @Transactional
    public void addCode(CommonCodeDto codeDto) {
        if (codeDto.getCreatedAt() == null) {
            codeDto.setCreatedAt(LocalDateTime.now());
        }
        if (codeDto.getUpdatedAt() == null) {
            codeDto.setUpdatedAt(LocalDateTime.now());
        }
        if (codeDto.getIsActive() == null) {
            codeDto.setIsActive(true);
        }
        if (codeDto.getSortOrder() == null) {
            codeDto.setSortOrder(0);
        }
        codeMapper.insertCode(codeDto);
    }

    @Transactional
    public void updateCode(CommonCodeDto codeDto) {
        boolean alwaysActive = ALWAYS_ACTIVE_GROUPS.contains(codeDto.getGroupCode())
                || ("USER_ROLE".equals(codeDto.getGroupCode()) && "ADMIN".equals(codeDto.getCode()));
        if (alwaysActive && Boolean.FALSE.equals(codeDto.getIsActive())) {
            throw new UserFacingException("시스템에서 사용하는 코드라 비활성화할 수 없습니다.");
        }
        codeDto.setUpdatedAt(LocalDateTime.now());
        codeMapper.updateCode(codeDto);
    }

    @Transactional
    public void deleteCode(Long id) {
        CommonCodeDto codeDto = codeMapper.findCodeById(id);
        if (codeDto != null && SYSTEM_GROUPS.contains(codeDto.getGroupCode())) {
            throw new UserFacingException("시스템에서 사용하는 코드라 삭제할 수 없습니다.");
        }
        codeMapper.deleteCode(id);
    }

    @Transactional
    public void deleteCodesByGroupCode(String groupCode) {
        codeMapper.deleteCodesByGroupCode(groupCode);
    }
}
