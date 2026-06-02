package jp.co.metateam.library.model;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Getter
@Setter
public class RentalManageDto {

    private Long id;

    @NotBlank(message = "社員番号は必須項目です")
    private String employeeId;

    @NotBlank(message = "在庫管理番号は必須項目です")
    private String stockId;

    @NotNull(message = "貸出予定日は必須項目です")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedRentalOn;

    @NotNull(message = "返却予定日は必須項目です")
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate expectedReturnOn;

    @NotNull(message = "貸出ステータスは必須項目です")
    private Integer status;

}