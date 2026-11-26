package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public final class StaffDtos {
    private StaffDtos() {}
    public record Create(@NotBlank @Size(min=2,max=160) String fullName,
                         @NotBlank @Email @Size(max=254) String email,
                         @Pattern(regexp="^$|^(0|\\+84)[0-9]{9}$") String phone,
                         @NotBlank @Size(min=8,max=128) String password) {}
    public record Update(@NotBlank @Size(min=2,max=160) String fullName,
                         @Pattern(regexp="^$|^(0|\\+84)[0-9]{9}$") String phone,
                         @NotNull @Pattern(regexp="ACTIVE|LOCKED") String status,
                         @NotNull @PositiveOrZero Long version) {}
    public record Password(@NotBlank @Size(min=8,max=128) String password, @NotNull @PositiveOrZero Long version) {}
    public record View(String id, String fullName, String email, String phone, String status, long version, LocalDateTime createdAt) {}
}
