package com.rajbtc.securesmsservice.message;

import android.util.Base64;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public class AESUtils {

    private static final String TAG = "AESUtils";
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int TAG_LENGTH_BIT = 128; // Must be 128, 120, 112, 104, 96
    private static final int IV_LENGTH_BYTE = 12;
    private static final int SALT_LENGTH_BYTE = 16;
    private static final int PBKDF2_ITERATIONS = 10000;
    private static final int KEY_LENGTH_BIT = 256;

    public static String encrypt(String strToEncrypt, String secret) {
        try {
            // 1. Generate Salt and IV
            byte[] salt = new byte[SALT_LENGTH_BYTE];
            byte[] iv = new byte[IV_LENGTH_BYTE];
            SecureRandom secureRandom = new SecureRandom();
            secureRandom.nextBytes(salt);
            secureRandom.nextBytes(iv);

            // 2. Derive Key
            SecretKey secretKey = deriveKey(secret, salt);

            // 3. Encrypt
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(TAG_LENGTH_BIT, iv);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmParameterSpec);
            byte[] cipherText = cipher.doFinal(strToEncrypt.getBytes(StandardCharsets.UTF_8));

            // 4. Concatenate Salt + IV + CipherText
            ByteBuffer byteBuffer = ByteBuffer.allocate(salt.length + iv.length + cipherText.length);
            byteBuffer.put(salt);
            byteBuffer.put(iv);
            byteBuffer.put(cipherText);
            byte[] cipherMessage = byteBuffer.array();

            // 5. Encode to Base64
            // No_WRAP to avoid newlines in the output string
            return Base64.encodeToString(cipherMessage, Base64.NO_WRAP);

        } catch (Exception e) {
            Log.e(TAG, "Error while encrypting: " + e.toString());
            e.printStackTrace();
        }
        return null;
    }

    public static String decrypt(String strToDecrypt, String secret) {
        try {
            // 1. Decode Base64
            byte[] decodedMessage = Base64.decode(strToDecrypt, Base64.NO_WRAP);

            // 2. Extract Salt, IV, and CipherText
            if (decodedMessage.length < SALT_LENGTH_BYTE + IV_LENGTH_BYTE) {
                Log.e(TAG, "Error while decrypting: invalid length");
                return null;
            }

            ByteBuffer byteBuffer = ByteBuffer.wrap(decodedMessage);

            byte[] salt = new byte[SALT_LENGTH_BYTE];
            byteBuffer.get(salt);

            byte[] iv = new byte[IV_LENGTH_BYTE];
            byteBuffer.get(iv);

            byte[] cipherText = new byte[byteBuffer.remaining()];
            byteBuffer.get(cipherText);

            // 3. Derive Key
            SecretKey secretKey = deriveKey(secret, salt);

            // 4. Decrypt
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            GCMParameterSpec gcmParameterSpec = new GCMParameterSpec(TAG_LENGTH_BIT, iv);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmParameterSpec);

            byte[] plainText = cipher.doFinal(cipherText);

            return new String(plainText, StandardCharsets.UTF_8);

        } catch (Exception e) {
            Log.e(TAG, "Error while decrypting: " + e.toString());
            // Do not print stack trace in production for security, but useful for debugging
            // e.printStackTrace();
        }
        return null;
    }

    private static SecretKey deriveKey(String password, byte[] salt) throws Exception {
        SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BIT);
        SecretKey tmp = factory.generateSecret(spec);
        return new SecretKeySpec(tmp.getEncoded(), "AES");
    }
}