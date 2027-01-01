package com.busan.orora.common.service;

import com.busan.orora.common.exception.UserFacingException;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class FileServiceTest {

    private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0 };
    private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0 };
    private static final byte[] GIF = { 'G', 'I', 'F', '8', '9', 'a', 0, 0 };
    private static final byte[] WEBP = { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 0, 0 };
    private static final byte[] HTML = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

    private final FileService fileService = new FileService();

    @TempDir
    Path uploadDir;

    @Test
    void 허용된_이미지는_검증된_소문자_확장자로_저장된다() throws Exception {
        assertSaved("photo.PNG", PNG, "png");
        assertSaved("photo.jpeg", JPG, "jpeg");
        assertSaved("photo.jpg", JPG, "jpg");
        assertSaved("photo.gif", GIF, "gif");
        assertSaved("photo.webp", WEBP, "webp");
    }

    @Test
    void 이미지가_아닌_확장자는_거부된다() {
        assertRejected("evil.html", HTML);
        assertRejected("evil.svg", "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8));
        assertRejected("evil.png.html", PNG);
        assertRejected("noextension", PNG);
        assertRejected(null, PNG);
    }

    @Test
    void 확장자만_이미지로_바꾼_파일은_거부된다() {
        assertRejected("evil.jpg", HTML);
        assertRejected("evil.png", JPG);
        assertRejected("empty.png", new byte[0]);
    }

    @Test
    void 커밋_후_삭제로_등록한_파일은_롤백되면_남는다() throws Exception {
        String path = new File(uploadDir.toFile(), fileService.uploadFile(uploadDir.toString(), "a.png", PNG)).getPath();

        completeTransaction(path, TransactionSynchronization.STATUS_ROLLED_BACK);
        assertTrue(new File(path).exists());

        completeTransaction(path, TransactionSynchronization.STATUS_COMMITTED);
        assertFalse(new File(path).exists());
    }

    /** 커밋 후 삭제로 등록한 뒤, 트랜잭션이 주어진 상태로 끝난 상황을 만듭니다. */
    private void completeTransaction(String path, int status) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            fileService.deleteFilesOnCompletion(List.of(path), TransactionSynchronization.STATUS_COMMITTED);
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCompletion(status));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void assertSaved(String originalFileName, byte[] data, String expectedExtension) throws Exception {
        String savedName = fileService.uploadFile(uploadDir.toString(), originalFileName, data);
        assertTrue(savedName.endsWith("." + expectedExtension), savedName);
        assertTrue(new File(uploadDir.toFile(), savedName).exists());
    }

    private void assertRejected(String originalFileName, byte[] data) {
        assertThrows(UserFacingException.class,
                () -> fileService.uploadFile(uploadDir.toString(), originalFileName, data));
        assertEquals(0, uploadDir.toFile().list().length, "거부된 파일은 저장되면 안 됩니다.");
    }
}
