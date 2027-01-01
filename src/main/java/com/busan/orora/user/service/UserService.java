package com.busan.orora.user.service;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.common.exception.AccountRestrictedException;
import org.springframework.beans.factory.annotation.Autowired;
import com.busan.orora.user.mapper.UserMapper;
import com.busan.orora.user.mapper.UserProfileImageMapper;
import org.springframework.stereotype.Service;
import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.dto.UserProfileImageDto;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.web.multipart.MultipartFile;
import com.busan.orora.common.service.FileService;
import com.busan.orora.commoncode.service.CommonCodeService;
import com.busan.orora.commoncode.dto.CommonCodeDto;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserService {
    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    /** 업로드된 프로필 이미지의 URL 접두사 (이 경로의 파일만 삭제 대상) */
    private static final String PROFILE_IMAGE_URL_PREFIX = "/images/upload/profiles/";

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private UserProfileImageMapper userProfileImageMapper;

    @Autowired
    private FileService fileService;

    @Autowired
    private CommonCodeService commonCodeService;

    @Value("${file.upload.profileImgLocation}")
    private String profileImgLocation;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public void insertUser(UserDto userDto, String rawPassword) throws IOException {
        insertUser(userDto, rawPassword, null);
    }

    public void insertUser(UserDto userDto, String rawPassword, MultipartFile profileImage) throws IOException {
        // 입력값 검사 (화면을 거치지 않고 API를 직접 호출한 경우 포함)
        UserInputValidator.validateLoginId(userDto.getLoginId());
        UserInputValidator.validatePassword(rawPassword);
        UserInputValidator.validateUsername(userDto.getUsername());
        UserInputValidator.validateEmail(userDto.getEmail());
        UserInputValidator.validatePhoneNumber(userDto.getPhoneNumber());
        UserInputValidator.validateAddress(userDto.getAddress());

        // 비밀번호 암호화
        userDto.setPasswordHash(passwordEncoder.encode(rawPassword));

        if (userDto.getRoleCode() != null && !userDto.getRoleCode().isEmpty()) {
            validateCode("USER_ROLE", userDto.getRoleCode());
        }

        // 기본값 설정
        if (userDto.getLoginTypeCode() == null || userDto.getLoginTypeCode().isEmpty()) {
            userDto.setLoginTypeCode("NOR");
        }
        if (userDto.getRoleCode() == null || userDto.getRoleCode().isEmpty()) {
            userDto.setRoleCode("MEMBER");
        }
        if (userDto.getStatusCode() == null || userDto.getStatusCode().isEmpty()) {
            userDto.setStatusCode("ACTIVE");
        }
        if (userDto.getJoinDate() == null) {
            userDto.setJoinDate(LocalDateTime.now());
        }

        // 프로필 이미지 파일은 사용자 저장 전에 업로드
        // (이미지가 아닌 파일이면 예외가 발생하여 회원가입이 진행되지 않음)
        String oriImgName = null;
        String imgName = null;
        if (profileImage != null && !profileImage.isEmpty()) {
            oriImgName = profileImage.getOriginalFilename();
            imgName = fileService.uploadFile(profileImgLocation, oriImgName, profileImage.getBytes());
        }

        // 사용자 정보 저장 (ID를 얻기 위해)
        userMapper.insertUser(userDto);

        // 프로필 이미지가 제공된 경우 DB에 저장
        if (imgName != null) {
            try {
                String imgUrl = PROFILE_IMAGE_URL_PREFIX + imgName;

                // user_profile_images 테이블에 저장
                UserProfileImageDto profileImageDto = new UserProfileImageDto();
                profileImageDto.setUserId(userDto.getId());
                profileImageDto.setImgName(imgName);
                profileImageDto.setOriImgName(oriImgName);
                profileImageDto.setImageUrl(imgUrl);

                userProfileImageMapper.insertImage(profileImageDto);
            } catch (Exception e) {
                // 프로필 이미지 저장 실패 시에도 회원가입은 성공하도록 처리
                // (선택사항이므로 예외를 로그만 남기고 계속 진행)
                logger.error("프로필 이미지 저장 중 오류 발생", e);
            }
        }
    }

    public UserDto login(String loginId, String password) {
        UserDto user = userMapper.findByLoginId(loginId);

        if (user != null && passwordEncoder.matches(password, user.getPasswordHash())) {
            // 사용자 역할이 비활성화되었는지 확인
            if (user.getRoleCode() != null && !isRoleActive(user.getRoleCode())) {
                // 역할이 비활성화된 경우 로그인 불가
                return null;
            }

            // 마지막 로그인 시간 업데이트
            user.setLastLogin(LocalDateTime.now());
            userMapper.updateLastLogin(user.getId(), user.getLastLogin());
            return user;
        }

        return null;
    }

    /**
     * 역할 코드가 활성화되어 있는지 확인
     */
    private boolean isRoleActive(String roleCode) {
        try {
            CommonCodeDto roleCodeDto = commonCodeService.getCodeByGroupAndCode("USER_ROLE", roleCode);
            return roleCodeDto != null && roleCodeDto.getIsActive() != null && roleCodeDto.getIsActive();
        } catch (Exception e) {
            // 오류 발생 시 기본적으로 활성으로 간주
            return true;
        }
    }

    public boolean isLoginIdExists(String loginId) {
        return userMapper.countByLoginId(loginId) > 0;
    }

    public boolean isEmailExists(String email) {
        return userMapper.countByEmail(email) > 0;
    }

    public List<UserDto> getAllUsers() {
        return userMapper.findAllUsers();
    }

    /**
     * 사용자 프로필 이미지를 저장합니다.
     * 
     * @param userId         사용자 ID
     * @param profileImgFile 업로드된 프로필 이미지 파일
     * @return 저장된 이미지 URL
     * @throws Exception 파일 저장 또는 DB 저장 중 오류 발생 시
     */
    @Transactional(rollbackFor = Exception.class)
    public String saveProfileImage(Long userId, MultipartFile profileImgFile) throws Exception {
        if (profileImgFile == null || profileImgFile.isEmpty()) {
            throw new UserFacingException("프로필 이미지 파일이 없습니다.");
        }

        // 새 파일을 먼저 저장 (이미지가 아니면 여기서 예외가 발생해 기존 이미지가 그대로 남음)
        String oriImgName = profileImgFile.getOriginalFilename();
        String imgName = fileService.uploadFile(profileImgLocation, oriImgName, profileImgFile.getBytes());
        String imgUrl = PROFILE_IMAGE_URL_PREFIX + imgName;
        fileService.deleteFilesOnCompletion(List.of(filePathOf(imgUrl)), TransactionSynchronization.STATUS_ROLLED_BACK);

        // 기존 이미지 삭제 (파일은 커밋 후 삭제)
        deleteProfileImage(userId);

        // user_profile_images 테이블에 저장
        UserProfileImageDto profileImageDto = new UserProfileImageDto();
        profileImageDto.setUserId(userId);
        profileImageDto.setImgName(imgName);
        profileImageDto.setOriImgName(oriImgName);
        profileImageDto.setImageUrl(imgUrl);

        userProfileImageMapper.insertImage(profileImageDto);

        return imgUrl;
    }

    /**
     * 사용자 프로필 이미지를 삭제합니다.
     * 
     * @param userId 사용자 ID
     */
    @Transactional
    public void deleteProfileImage(Long userId) {
        List<String> filePaths = userProfileImageMapper.findImagesByUserId(userId).stream()
                .map(UserProfileImageDto::getImageUrl)
                .filter(imageUrl -> imageUrl.startsWith(PROFILE_IMAGE_URL_PREFIX))
                .map(this::filePathOf)
                .toList();
        userProfileImageMapper.deleteImagesByUserId(userId);
        fileService.deleteFilesOnCompletion(filePaths, TransactionSynchronization.STATUS_COMMITTED);
    }

    /** 업로드한 프로필 이미지의 URL을 파일 경로로 바꿉니다. */
    private String filePathOf(String imageUrl) {
        return profileImgLocation + File.separator + imageUrl.substring(PROFILE_IMAGE_URL_PREFIX.length());
    }

    /**
     * 사용자 ID로 사용자 정보를 조회합니다.
     * 
     * @param userId 사용자 ID
     * @return 사용자 DTO
     */
    public UserDto getUserById(Long userId) {
        return userMapper.findById(userId);
    }

    /**
     * 사용자 프로필 정보를 업데이트합니다.
     * 
     * @param userId       사용자 ID
     * @param userDto      업데이트할 사용자 정보
     * @param profileImage 프로필 이미지 파일 (선택사항)
     * @return 업데이트된 사용자 DTO
     * @throws Exception 업데이트 중 오류 발생 시
     */
    @Transactional(rollbackFor = Exception.class)
    public UserDto updateUserProfile(Long userId, UserDto userDto, MultipartFile profileImage) throws Exception {
        // 기존 사용자 정보 가져오기
        UserDto existingUser = userMapper.findById(userId);
        if (existingUser == null) {
            throw new UserFacingException("사용자를 찾을 수 없습니다.");
        }

        // 필수 항목 및 이메일 중복 검사
        if (userDto.getUsername() == null || userDto.getUsername().trim().isEmpty()) {
            throw new UserFacingException("이름을 입력해주세요.");
        }
        if (userDto.getEmail() == null || userDto.getEmail().trim().isEmpty()) {
            throw new UserFacingException("이메일을 입력해주세요.");
        }
        if (!userDto.getEmail().equalsIgnoreCase(existingUser.getEmail()) && isEmailExists(userDto.getEmail())) {
            throw new UserFacingException("이미 사용 중인 이메일입니다.");
        }

        // 업데이트할 정보 설정
        existingUser.setUsername(userDto.getUsername());
        existingUser.setEmail(userDto.getEmail());
        existingUser.setPhoneNumber(userDto.getPhoneNumber());
        existingUser.setAddress(userDto.getAddress());
        existingUser.setBirthDate(userDto.getBirthDate());
        existingUser.setGenderCode(userDto.getGenderCode());

        // 사용자 정보 업데이트
        userMapper.updateUser(existingUser);

        // 프로필 이미지가 제공된 경우 업데이트
        if (profileImage != null && !profileImage.isEmpty()) {
            saveProfileImage(userId, profileImage);
        }

        // 업데이트된 사용자 정보 반환
        return userMapper.findById(userId);
    }

    /**
     * 사용자 상태를 업데이트합니다 (관리자용).
     * 
     * @param userId     사용자 ID
     * @param statusCode 상태 코드 (ACTIVE, INACTIVE, SUSPENDED)
     * @param adminId    변경하는 관리자 ID
     */
    @Transactional
    public void updateUserStatus(Long userId, String statusCode, Long adminId) {
        UserDto user = findUser(userId);
        validateAccessChange(user, user.getRoleCode(), statusCode, adminId);
        userMapper.updateUserStatus(userId, statusCode);
    }

    /**
     * 사용자 정보를 업데이트합니다 (관리자용).
     * 
     * @param userId  사용자 ID
     * @param userDto 업데이트할 사용자 정보
     * @param adminId 변경하는 관리자 ID
     * @return 업데이트된 사용자 DTO
     */
    @Transactional
    public UserDto updateUser(Long userId, UserDto userDto, Long adminId) {
        UserDto existingUser = findUser(userId);
        String roleCode = userDto.getRoleCode() != null ? userDto.getRoleCode() : existingUser.getRoleCode();
        String statusCode = userDto.getStatusCode() != null ? userDto.getStatusCode() : existingUser.getStatusCode();
        validateAccessChange(existingUser, roleCode, statusCode, adminId);

        existingUser.setUsername(userDto.getUsername());
        existingUser.setEmail(userDto.getEmail());
        existingUser.setRoleCode(roleCode);
        existingUser.setStatusCode(statusCode);

        userMapper.updateUser(existingUser);
        return userMapper.findById(userId);
    }

    /**
     * 사용자를 삭제합니다 (관리자용).
     * 
     * @param userId  사용자 ID
     * @param adminId 삭제하는 관리자 ID
     */
    @Transactional
    public void deleteUser(Long userId, Long adminId) {
        if (userId.equals(adminId)) {
            throw new UserFacingException("본인 계정은 삭제할 수 없습니다.");
        }
        deleteProfileImage(userId);
        userMapper.deleteUser(userId);
    }

    private UserDto findUser(Long userId) {
        UserDto user = userMapper.findById(userId);
        if (user == null) {
            throw new UserFacingException("사용자를 찾을 수 없습니다.");
        }
        return user;
    }

    /**
     * 권한이나 상태를 바꿔도 되는지 확인합니다.
     * 본인의 권한과 상태는 바꿀 수 없으므로, 변경하는 관리자 자신은 항상 관리자로 남습니다.
     */
    private void validateAccessChange(UserDto user, String newRoleCode, String newStatusCode, Long adminId) {
        boolean roleChanged = !newRoleCode.equals(user.getRoleCode());
        boolean statusChanged = !newStatusCode.equals(user.getStatusCode());
        if ((roleChanged || statusChanged) && user.getId().equals(adminId)) {
            throw new UserFacingException("본인의 권한과 상태는 변경할 수 없습니다.");
        }
        if (roleChanged) {
            validateCode("USER_ROLE", newRoleCode);
        }
        if (statusChanged) {
            validateCode("USER_STATUS", newStatusCode);
        }
    }

    /** 공통코드에 등록되어 있고 활성화된 값인지 확인합니다. */
    private void validateCode(String groupCode, String code) {
        CommonCodeDto codeDto = commonCodeService.getCodeByGroupAndCode(groupCode, code);
        if (codeDto == null || !Boolean.TRUE.equals(codeDto.getIsActive())) {
            throw new UserFacingException("사용할 수 없는 권한 또는 상태입니다.");
        }
    }

    /**
     * 이메일로 사용자를 조회합니다 (소셜 로그인용).
     * 
     * @param email 사용자 이메일
     * @return 사용자 DTO
     */
    public UserDto findByEmail(String email) {
        return userMapper.findByEmail(email);
    }

    /**
     * 소셜 로그인 사용자를 생성하거나 업데이트합니다.
     * 
     * @param email        이메일
     * @param username     사용자명
     * @param loginTypeCode 로그인 타입 코드 (KAK, GOO)
     * @param providerUserId 소셜 제공자 유저 ID (카카오 id / 구글 sub)
     * @return 사용자 DTO
     */
    @Transactional
    public UserDto createOrUpdateSocialUser(String email, String username, String loginTypeCode, String providerUserId) {
        // 이메일이 null이거나 비어있으면 에러 발생 가능하므로 처리
        if (email == null || email.trim().isEmpty()) {
            throw new UserFacingException("소셜 로그인 시 이메일 정보가 필요합니다. (로그인 타입: " + loginTypeCode + ")");
        }

        // 정지·비활성화된 계정은 소셜 로그인으로도 로그인할 수 없음
        // (findByEmail은 ACTIVE 계정만 찾으므로, 확인하지 않으면 같은 이메일로 새 계정을 만들려다 실패함)
        assertNotRestricted(email);

        UserDto existingUser = userMapper.findByEmail(email);
        
        // 일반 로그인과 같은 기준으로, 비활성화된 권한의 계정은 로그인할 수 없음
        if (!isRoleActive(existingUser != null ? existingUser.getRoleCode() : "MEMBER")) {
            throw new AccountRestrictedException();
        }

        if (existingUser != null) {
            // 기존 사용자가 있는 경우, 로그인 타입은 최신 값으로 업데이트
            // 닉네임(username)은 "사용자가 직접 수정할 수 있는 값"으로 취급하고,
            // 소셜 제공자 값으로 덮어쓰지 않도록 한다. (사용자 커스텀 닉네임 유지)
            boolean shouldUpdate = false;
            if (existingUser.getLoginTypeCode() == null || !existingUser.getLoginTypeCode().equals(loginTypeCode)) {
                existingUser.setLoginTypeCode(loginTypeCode);
                shouldUpdate = true;
            }
            // username은 기존 값이 없을 때만 채움
            if ((existingUser.getUsername() == null || existingUser.getUsername().trim().isEmpty())
                    && username != null && !username.trim().isEmpty()) {
                existingUser.setUsername(username);
                shouldUpdate = true;
            }
            if (shouldUpdate) {
                userMapper.updateUser(existingUser);
            }
            // 마지막 로그인 시간 업데이트
            existingUser.setLastLogin(LocalDateTime.now());
            userMapper.updateLastLogin(existingUser.getId(), existingUser.getLastLogin());
            return existingUser;
        } else {
            // (카카오) 예전에는 이메일 권한이 없어서 "kakao_{id}@kakao.local" 임시 이메일로 계정이 만들어졌을 수 있음.
            // 이제 실제 이메일을 받을 수 있게 되었을 때, 같은 사용자로 연결되도록 임시 이메일 계정을 찾아 email을 갱신한다.
            if ("KAK".equalsIgnoreCase(loginTypeCode) && providerUserId != null && !providerUserId.trim().isEmpty()) {
                String legacyTempEmail = "kakao_" + providerUserId.trim() + "@kakao.local";
                assertNotRestricted(legacyTempEmail);
                UserDto legacyUser = userMapper.findByEmail(legacyTempEmail);
                if (legacyUser != null) {
                    legacyUser.setEmail(email);
                    // username은 기존 값이 없을 때만 채움
                    if ((legacyUser.getUsername() == null || legacyUser.getUsername().trim().isEmpty())
                            && username != null && !username.trim().isEmpty()) {
                        legacyUser.setUsername(username);
                    }
                    legacyUser.setLoginTypeCode(loginTypeCode);
                    userMapper.updateUser(legacyUser);
                    legacyUser.setLastLogin(LocalDateTime.now());
                    userMapper.updateLastLogin(legacyUser.getId(), legacyUser.getLastLogin());
                    return legacyUser;
                }
            }

            // 새 사용자 생성
            UserDto newUser = new UserDto();
            newUser.setEmail(email);
            newUser.setUsername(username);
            newUser.setLoginId("SOCIAL_" + loginTypeCode + "_" + System.currentTimeMillis()); // 임시 로그인 ID
            newUser.setPasswordHash(""); // 소셜 로그인은 비밀번호 없음
            newUser.setLoginTypeCode(loginTypeCode);
            newUser.setRoleCode("MEMBER");
            newUser.setStatusCode("ACTIVE");
            newUser.setJoinDate(LocalDateTime.now());
            newUser.setLastLogin(LocalDateTime.now());
            
            userMapper.insertUser(newUser);
            return newUser;
        }
    }

    /**
     * 해당 이메일의 계정이 정지·비활성화 상태이면 예외를 던집니다.
     *
     * @throws IllegalStateException 이용이 제한된 계정인 경우
     */
    private void assertNotRestricted(String email) {
        String statusCode = userMapper.findStatusByEmail(email);
        if (statusCode != null && !"ACTIVE".equals(statusCode)) {
            throw new AccountRestrictedException();
        }
    }
}
