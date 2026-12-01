package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AuthDtos {
    private AuthDtos() { }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) { }

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 160) String fullName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "^(0|\\+84)[0-9]{9}$") String phone,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank String confirmPassword) { }

    public record RegistrationCodeRequest(
            @NotBlank @Email String email,
            @NotBlank @Pattern(regexp = "[0-9]{6}") String code) { }

    public record RegistrationResendRequest(@NotBlank @Email String email) { }

    public record UserView(
            String id, String fullName, String email, String phone, String address,
            LocalDate dateOfBirth, String role, String status, String customerGroup,
            boolean hasPassword, String refundBankName, String refundAccountNumber, String refundAccountHolder) {
        public UserView(String id, String fullName, String email, String phone, String address,
                        LocalDate dateOfBirth, String role, String status, String customerGroup, boolean hasPassword) {
            this(id, fullName, email, phone, address, dateOfBirth, role, status, customerGroup, hasPassword, null, null, null);
        }
    }

    public record ProfileUpdateRequest(
            @NotBlank @Size(min = 2, max = 160) String fullName,
            @Pattern(regexp = "^$|^(0|\\+84)[0-9]{9}$") String phone,
            @Size(max = 500) String address,
            LocalDate dateOfBirth,
            @Size(max = 160) String refundBankName,
            @Size(max = 40) String refundAccountNumber,
            @Size(max = 160) String refundAccountHolder) {
        public ProfileUpdateRequest(String fullName, String phone, String address, LocalDate dateOfBirth) {
            this(fullName, phone, address, dateOfBirth, null, null, null);
        }
    }

    public record PasswordChangeRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword,
            @NotBlank String confirmPassword) { }

    public record ForgotPasswordRequest(@NotBlank @Email String email) { }

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank String confirmPassword) { }

    public record EmailChangeRequest(@NotBlank @Email String newEmail) { }
    public record TokenRequest(@NotBlank String token) { }

    public record CustomerUpdateRequest(
            @NotBlank @Size(min = 2, max = 160) String fullName,
            @Pattern(regexp = "^$|^(0|\\+84)[0-9]{9}$") String phone,
            @Size(max = 500) String address,
            LocalDate dateOfBirth,
            @Pattern(regexp = "NEW|REGULAR|VIP") String customerGroup,
            @NotNull Long version) { }

    public record StatusRequest(@NotBlank @Pattern(regexp = "ACTIVE|LOCKED") String status) { }

    public record CustomerView(
            String id, String fullName, String email, String phone, String address,
            LocalDate dateOfBirth, String status, String customerGroup,
            LocalDateTime createdAt, long orderCount, String totalSpent, long version) { }

    public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) { }

    public record MessageResponse(String message) { }
}
