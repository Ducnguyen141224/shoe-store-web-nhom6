package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public final class StaffDtos {
    private StaffDtos() {}
    public record Create(@NotBlank(message="Vui lòng nhập họ tên.") @Size(min=2,max=160,message="Họ tên phải có từ 2 đến 160 ký tự.") String fullName,
                         @NotBlank(message="Vui lòng nhập email.") @Email(message="Email đăng nhập không hợp lệ.") @Size(max=254,message="Email không được quá 254 ký tự.") String email,
                         @Pattern(regexp="^$|^(0|\\+84)[0-9]{9}$",message="Số điện thoại gồm 10 chữ số bắt đầu bằng 0, hoặc +84 và 9 chữ số.") String phone,
                         @NotBlank(message="Vui lòng nhập mật khẩu.") @Size(min=8,max=128,message="Mật khẩu phải có từ 8 đến 128 ký tự.") String password) {}
    public record Update(@NotBlank(message="Vui lòng nhập họ tên.") @Size(min=2,max=160,message="Họ tên phải có từ 2 đến 160 ký tự.") String fullName,
                         @Pattern(regexp="^$|^(0|\\+84)[0-9]{9}$",message="Số điện thoại gồm 10 chữ số bắt đầu bằng 0, hoặc +84 và 9 chữ số.") String phone,
                         @NotNull @Pattern(regexp="ACTIVE|LOCKED") String status,
                         @NotNull @PositiveOrZero Long version) {}
    public record Password(@NotBlank(message="Vui lòng nhập mật khẩu.") @Size(min=8,max=128,message="Mật khẩu phải có từ 8 đến 128 ký tự.") String password, @NotNull @PositiveOrZero Long version) {}
    public record View(String id, String fullName, String email, String phone, String status, long version, LocalDateTime createdAt) {}
}
