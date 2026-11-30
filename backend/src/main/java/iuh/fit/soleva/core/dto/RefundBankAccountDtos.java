package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public final class RefundBankAccountDtos {
    private RefundBankAccountDtos() {}

    public record Input(
            @NotBlank(message="Vui lòng nhập ngân hàng.") @Size(min=2,max=160,message="Tên ngân hàng từ 2 đến 160 ký tự.") String bankName,
            @NotBlank(message="Vui lòng nhập số tài khoản.") @Pattern(regexp="[A-Za-z0-9]{4,40}",message="Số tài khoản gồm 4 đến 40 chữ hoặc số.") String accountNumber,
            @NotBlank(message="Vui lòng nhập tên chủ tài khoản.") @Size(min=2,max=160,message="Tên chủ tài khoản từ 2 đến 160 ký tự.") String accountHolder,
            @NotNull @PositiveOrZero Long version) {
        public Input {
            bankName=bankName==null?null:bankName.trim();
            accountNumber=accountNumber==null?null:accountNumber.replaceAll("\\s+", "");
            accountHolder=accountHolder==null?null:accountHolder.trim();
        }
    }

    public record View(String bankName,String accountNumber,String accountHolder,LocalDateTime updatedAt) {}
}
