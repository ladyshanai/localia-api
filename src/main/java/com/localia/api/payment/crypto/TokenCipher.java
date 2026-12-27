package com.localia.api.payment.crypto;

import com.localia.api.payment.config.MercadoPagoProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/** Cifra los tokens de Mercado Pago (AES-256-GCM): una copia de la base no alcanza para usarlos. */
@Component
public class TokenCipher {

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public TokenCipher(MercadoPagoProperties properties) {
        if (!StringUtils.hasText(properties.encryptionKey())) {
            key = null;
            return;
        }
        byte[] bytes = Base64.getDecoder().decode(properties.encryptionKey().trim());
        if (bytes.length != 32) {
            throw new IllegalArgumentException("MP_ENCRYPTION_KEY tiene que ser de 32 bytes en Base64.");
        }
        key = new SecretKeySpec(bytes, "AES");
    }

    public String encrypt(String text) {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        byte[] encrypted = run(Cipher.ENCRYPT_MODE, iv, text.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(
                ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
    }

    public String decrypt(String text) {
        ByteBuffer buffer = ByteBuffer.wrap(Base64.getDecoder().decode(text));
        byte[] iv = new byte[IV_BYTES];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        return new String(run(Cipher.DECRYPT_MODE, iv, encrypted), StandardCharsets.UTF_8);
    }

    private byte[] run(int mode, byte[] iv, byte[] data) {
        if (key == null) {
            throw new IllegalStateException("Falta MP_ENCRYPTION_KEY.");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo leer un token de Mercado Pago. ¿Cambió MP_ENCRYPTION_KEY?", e);
        }
    }
}
