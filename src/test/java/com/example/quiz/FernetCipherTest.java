package com.example.quiz;

import com.example.quiz.core.FernetCipher;
import com.example.quiz.support.TestDatabases;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FernetCipherTest {
    @TempDir
    Path tempDir;

    @Test
    void encryptAndDecryptRoundTrip() {
        FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
        String plaintext = "api-key-测试-123";
        String token = cipher.encrypt(plaintext);

        assertTrue(token.startsWith("gAAAAA"));
        assertEquals(plaintext, cipher.decrypt(token));
        // 解密兼容无尾部 padding 的 Base64URL（部分旧数据可能省略 =）。
        assertEquals(plaintext, cipher.decrypt(token.replaceAll("=+$", "")));
    }

    @Test
    void tamperedTokenAndWrongKeyAreRejected() {
        FernetCipher cipher = new FernetCipher(FernetCipher.DEFAULT_KEY);
        String token = cipher.encrypt("secret");
        byte[] raw = Base64.getUrlDecoder().decode(token);
        raw[raw.length - 1] ^= 1;
        String tampered = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

        assertThrows(FernetCipher.FernetException.class, () -> cipher.decrypt(tampered));

        byte[] otherKey = new byte[32];
        new SecureRandom().nextBytes(otherKey);
        FernetCipher other = new FernetCipher(
                Base64.getUrlEncoder().encodeToString(otherKey));
        assertThrows(FernetCipher.FernetException.class, () -> other.decrypt(token));
    }

    @Test
    void decryptsExistingLegacyApiKey() throws Exception {
        // 使用不可变的旧库测试夹具，避免 data/user_data.db 被控制台运行修改后影响测试。
        Path userDb = Path.of("src", "test", "resources", "legacy", "user_data.db");
        assertTrue(Files.isRegularFile(userDb));
        String encryptedKey;
        try (Connection connection = TestDatabases.open(userDb);
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT api_key FROM misc WHERE id=1")) {
            assertTrue(resultSet.next());
            encryptedKey = resultSet.getString(1);
        }
        assertFalse(encryptedKey.isBlank());
        String decrypted = new FernetCipher(FernetCipher.DEFAULT_KEY).decrypt(encryptedKey);
        assertFalse(decrypted.isBlank());
    }
}
