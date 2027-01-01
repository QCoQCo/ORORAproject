package com.busan.orora.user.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;

import com.busan.orora.common.exception.UserFacingException;
import com.busan.orora.common.service.FileService;
import com.busan.orora.commoncode.dto.CommonCodeDto;
import com.busan.orora.commoncode.service.CommonCodeService;
import com.busan.orora.user.dto.UserDto;
import com.busan.orora.user.dto.UserProfileImageDto;
import com.busan.orora.user.mapper.UserMapper;
import com.busan.orora.user.mapper.UserProfileImageMapper;

/**
 * 프로필 수정 검증, 프로필 이미지 교체, 관리자 본인 보호, 제한된 계정의 소셜 로그인 차단 테스트
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final byte[] HTML = "<html></html>".getBytes();

    @Mock
    private UserMapper userMapper;

    @Mock
    private UserProfileImageMapper userProfileImageMapper;
    @Mock
    private FileService fileService;
    @Mock
    private CommonCodeService commonCodeService;

    @InjectMocks
    private UserService userService;

    @Test
    void 다른_사용자가_쓰는_이메일로는_프로필을_수정할_수_없다() {
        when(userMapper.findById(1L)).thenReturn(user("me@test.com"));
        when(userMapper.countByEmail("other@test.com")).thenReturn(1);

        UserFacingException e = assertThrows(UserFacingException.class,
                () -> userService.updateUserProfile(1L, profile("홍길동", "other@test.com"), null));

        assertEquals("이미 사용 중인 이메일입니다.", e.getMessage());
        verify(userMapper, never()).updateUser(any());
    }

    @Test
    void 이메일을_바꾸지_않으면_중복_검사_없이_수정된다() throws Exception {
        when(userMapper.findById(1L)).thenReturn(user("me@test.com"));

        userService.updateUserProfile(1L, profile("새이름", "ME@test.com"), null);

        verify(userMapper, never()).countByEmail(any());
        verify(userMapper).updateUser(any());
    }

    @Test
    void 이름이_비어_있으면_수정할_수_없다() {
        when(userMapper.findById(1L)).thenReturn(user("me@test.com"));

        assertThrows(UserFacingException.class,
                () -> userService.updateUserProfile(1L, profile(" ", "me@test.com"), null));
        verify(userMapper, never()).updateUser(any());
    }

    @Test
    void 정지된_계정은_소셜_로그인할_수_없다() {
        when(userMapper.findStatusByEmail("me@test.com")).thenReturn("SUSPENDED");

        assertThrows(UserFacingException.class,
                () -> userService.createOrUpdateSocialUser("me@test.com", "홍길동", "GOO", "123"));
        verify(userMapper, never()).insertUser(any());
    }

    @Test
    void 비활성화된_권한의_계정은_소셜_로그인할_수_없다() {
        UserDto vip = user("me@test.com");
        vip.setRoleCode("VIP");
        when(userMapper.findByEmail("me@test.com")).thenReturn(vip);
        when(commonCodeService.getCodeByGroupAndCode("USER_ROLE", "VIP")).thenReturn(code(false));

        assertThrows(UserFacingException.class,
                () -> userService.createOrUpdateSocialUser("me@test.com", "홍길동", "GOO", "123"));
        verify(userMapper, never()).updateLastLogin(any(), any());
    }

    @Test
    void 이미지가_아닌_파일로_교체하면_기존_프로필_이미지가_남는다() throws Exception {
        when(fileService.uploadFile(any(), any(), any())).thenThrow(new UserFacingException("이미지만 가능"));

        assertThrows(UserFacingException.class,
                () -> userService.saveProfileImage(1L, new MockMultipartFile("profileImage", "a.jpg", null, HTML)));

        verifyNoInteractions(userProfileImageMapper);
        verify(fileService, never()).deleteFilesOnCompletion(any(), anyInt());
    }

    @Test
    void 프로필_이미지를_교체하면_이전_파일은_커밋된_뒤에_삭제된다() throws Exception {
        UserProfileImageDto oldImage = new UserProfileImageDto();
        oldImage.setImageUrl("/images/upload/profiles/old.jpg");
        when(userProfileImageMapper.findImagesByUserId(1L)).thenReturn(List.of(oldImage));
        when(fileService.uploadFile(any(), any(), any())).thenReturn("new.jpg");

        userService.saveProfileImage(1L, new MockMultipartFile("profileImage", "a.jpg", null, HTML));

        verify(fileService).deleteFilesOnCompletion(argThat(paths -> paths.get(0).endsWith("old.jpg")),
                eq(TransactionSynchronization.STATUS_COMMITTED));
        verify(fileService).deleteFilesOnCompletion(argThat(paths -> paths.get(0).endsWith("new.jpg")),
                eq(TransactionSynchronization.STATUS_ROLLED_BACK));
    }

    @Test
    void 관리자는_본인의_권한과_상태를_바꾸거나_본인을_삭제할_수_없다() {
        when(userMapper.findById(1L)).thenReturn(admin());

        assertThrows(UserFacingException.class, () -> userService.updateUserStatus(1L, "SUSPENDED", 1L));
        assertThrows(UserFacingException.class, () -> userService.updateUser(1L, access("MEMBER", null), 1L));
        assertThrows(UserFacingException.class, () -> userService.deleteUser(1L, 1L));

        verify(userMapper, never()).updateUserStatus(any(), any());
        verify(userMapper, never()).updateUser(any());
        verify(userMapper, never()).deleteUser(any());
    }

    @Test
    void 관리자는_본인의_이름과_이메일은_바꿀_수_있다() {
        when(userMapper.findById(1L)).thenReturn(admin());

        userService.updateUser(1L, access("ADMIN", "ACTIVE"), 1L);

        verify(userMapper).updateUser(any());
    }

    @Test
    void 공통코드에_없거나_비활성화된_권한은_저장할_수_없다() {
        when(userMapper.findById(1L)).thenReturn(admin());
        when(commonCodeService.getCodeByGroupAndCode("USER_ROLE", "NOPE")).thenReturn(null);
        when(commonCodeService.getCodeByGroupAndCode("USER_ROLE", "VIP")).thenReturn(code(false));

        assertThrows(UserFacingException.class, () -> userService.updateUser(1L, access("NOPE", null), 2L));
        assertThrows(UserFacingException.class, () -> userService.updateUser(1L, access("VIP", null), 2L));
        verify(userMapper, never()).updateUser(any());
    }

    private UserDto admin() {
        UserDto admin = user("admin@test.com");
        admin.setRoleCode("ADMIN");
        admin.setStatusCode("ACTIVE");
        return admin;
    }

    private UserDto access(String roleCode, String statusCode) {
        UserDto dto = profile("홍길동", "me@test.com");
        dto.setRoleCode(roleCode);
        dto.setStatusCode(statusCode);
        return dto;
    }

    private CommonCodeDto code(boolean active) {
        CommonCodeDto code = new CommonCodeDto();
        code.setIsActive(active);
        return code;
    }

    private UserDto user(String email) {
        UserDto user = new UserDto();
        user.setId(1L);
        user.setUsername("홍길동");
        user.setEmail(email);
        return user;
    }

    private UserDto profile(String username, String email) {
        UserDto dto = new UserDto();
        dto.setUsername(username);
        dto.setEmail(email);
        return dto;
    }
}
