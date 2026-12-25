package io.github.miuxingg.jv_messenger.modules.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.github.miuxingg.jv_messenger.modules.auth.dto.LoginRequest;
import io.github.miuxingg.jv_messenger.modules.auth.dto.RegisterRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class PasswordRulesTests {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @ParameterizedTest
    @ValueSource(strings = { "Abcdef1!", "Abcdefghijklmnopq12_", "Mật Khẩu1-a", "aB3[`~]x" })
    void acceptsStrongPasswords(String password) {
        assertThat(isValid(RegisterRequest.class, password)).isTrue();
        assertThat(isValid(LoginRequest.class, password)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Abcde1!", // 7 ký tự
            "Abcdefghijklmnopqr12_", // 21 ký tự
            "ABCDEF1!", "abcdef1!", "Abcdefg!", "Abcdefg1",
            "Abcdef1ă", // chữ có dấu không phải ký tự đặc biệt
            "Abcdef 1" // dấu cách cũng vậy
    })
    void rejectsWeakPasswords(String password) {
        assertThat(isValid(RegisterRequest.class, password)).isFalse();
        assertThat(isValid(LoginRequest.class, password)).isFalse();
    }

    private boolean isValid(Class<?> request, String password) {
        return validator.validateValue(request, "password", password).isEmpty();
    }
}
