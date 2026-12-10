package com.freelancecommandcenter.ai.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.ai.adapter.out.persistence.KeyCipher.Sealed;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class KeyCipherTest {

    private static final String SECRET = "sk-ant-api03-0123456789abcdefWXYZ";

    private final KeyCipher cipher = new KeyCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final UUID workspace = UUID.randomUUID();

    @Test
    void aSealedKeyOpensForItsWorkspaceAndHidesItsText() throws GeneralSecurityException {
        Sealed sealed = cipher.seal(workspace, SECRET);

        assertThat(new String(sealed.ciphertext(), StandardCharsets.ISO_8859_1)).doesNotContain("sk-ant");
        assertThat(cipher.open(workspace, sealed)).isEqualTo(SECRET);
        assertThat(cipher.seal(workspace, SECRET).nonce()).isNotEqualTo(sealed.nonce());
    }

    @Test
    void aSealedKeyDoesNotOpenForAnotherWorkspaceOrAnotherEncryptionKey() {
        Sealed sealed = cipher.seal(workspace, SECRET);
        byte[] other = new byte[32];
        other[0] = 1;

        assertThatThrownBy(() -> cipher.open(UUID.randomUUID(), sealed)).isInstanceOf(GeneralSecurityException.class);
        assertThatThrownBy(() -> new KeyCipher(Base64.getEncoder().encodeToString(other)).open(workspace, sealed))
                .isInstanceOf(GeneralSecurityException.class);
    }

    @Test
    void theEncryptionKeyMustHave256Bits() {
        assertThatThrownBy(() -> new KeyCipher(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
