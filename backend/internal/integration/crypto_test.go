package integration_test

import (
	"testing"

	"github.com/ahmad/jarvis/backend/internal/integration"
)

func TestEncryptDecryptRoundTrip(t *testing.T) {
	key := make([]byte, 32)
	for i := range key {
		key[i] = byte(i + 1)
	}

	plaintext := "my-access-token-value"
	enc, err := integration.Encrypt(key, plaintext)
	if err != nil {
		t.Fatalf("Encrypt: %v", err)
	}
	if enc == plaintext {
		t.Error("ciphertext should not equal plaintext")
	}

	dec, err := integration.Decrypt(key, enc)
	if err != nil {
		t.Fatalf("Decrypt: %v", err)
	}
	if dec != plaintext {
		t.Errorf("Decrypt: got %q, want %q", dec, plaintext)
	}
}

func TestEncryptProducesUniqueCiphertexts(t *testing.T) {
	key := make([]byte, 32)
	plaintext := "same-plaintext"
	enc1, _ := integration.Encrypt(key, plaintext)
	enc2, _ := integration.Encrypt(key, plaintext)
	// Different nonces → different ciphertexts.
	if enc1 == enc2 {
		t.Error("two encryptions of the same plaintext should differ (random nonce)")
	}
}

func TestDecryptWithWrongKey(t *testing.T) {
	key1 := make([]byte, 32)
	key2 := make([]byte, 32)
	for i := range key2 {
		key2[i] = 0xFF
	}

	enc, _ := integration.Encrypt(key1, "secret")
	_, err := integration.Decrypt(key2, enc)
	if err == nil {
		t.Error("expected error when decrypting with wrong key")
	}
}

func TestDecryptEmptyString(t *testing.T) {
	key := make([]byte, 32)
	_, err := integration.Decrypt(key, "")
	if err == nil {
		t.Error("expected error when decrypting empty string")
	}
}

func TestEncryptShortKey(t *testing.T) {
	key := make([]byte, 16) // wrong size
	_, err := integration.Encrypt(key, "test")
	if err == nil {
		t.Error("expected error for non-32-byte key")
	}
}
