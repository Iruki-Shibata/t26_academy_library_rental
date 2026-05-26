package jp.co.metateam.library.service;

import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.validation.BindingResult;
import jp.co.metateam.library.model.RentalManage;
import jp.co.metateam.library.model.RentalManageDto;
import jp.co.metateam.library.model.Stock;
import jp.co.metateam.library.repository.RentalRepository;
import jp.co.metateam.library.repository.StockRepository;
import jp.co.metateam.library.values.RentalStatus;
import java.util.List;

@Service
public class RentalService {

    @Autowired
    private RentalRepository rentalRepository;
    @Autowired
    private StockRepository stockRepository;

    public void validate(RentalManageDto dto, BindingResult result) {

        LocalDate start = dto.getExpectedRentalOn();
        LocalDate end = dto.getExpectedReturnOn();
        // ① 必須チェック
        if (start == null || end == null) {
            return;
        }

        if (end.isBefore(start)) {
            result.rejectValue("expectedReturnOn", "date.invalid",
                    "「返却予定日」は「貸出予定日」以降の日付で選択してください。");
        }

        if (start.isEqual(end)) {
            result.rejectValue(
                    "expectedReturnOn",
                    "date.same",
                    "「貸出予定日」と「返却予定日」は同じ日にできません。");
        }

        if (dto.getStatus() != null
                && start.isAfter(LocalDate.now())
                && dto.getStatus().equals(RentalStatus.RENTAlING.getValue())) {
            result.rejectValue("status", "status.invalid",
                    "未来日付では「貸出中」は選択できません。");
        }

        if (result.hasErrors())
            return;
        // ② DBチェック（在庫）
        Stock stock = stockRepository.findById(dto.getStockId()).orElse(null);

        if (stock == null) {
            result.reject("stock.notfound", "在庫が存在しません");
            return;
        }

        if (stock.getStatus() != 0) {
            result.rejectValue("stockId", "stock.unavailable",
                    "貸出不可の書籍です");
            return;
        }
        // ③ 貸出履歴チェック（重複）
        List<RentalManage> rentals = rentalRepository.findByStockId(dto.getStockId());

        for (RentalManage r : rentals) {

            LocalDate existStart = r.getExpectedRentalOn();
            LocalDate existEnd = r.getExpectedReturnOn();
            boolean overlap = !(end.isBefore(existStart) || start.isAfter(existEnd));

            if (overlap) {
                result.rejectValue("stockId", "rental.overlap",
                        "すでに貸出中の期間と重複しています");
                return;
            }
        }
    }

    public void save(RentalManageDto dto) {
        RentalManage entity = toEntity(dto);
        rentalRepository.save(entity);
    }

    private RentalManage toEntity(RentalManageDto dto) {
        RentalManage entity = new RentalManage();
        entity.setEmployeeId(dto.getEmployeeId());
        entity.setStockId(dto.getStockId());
        entity.setExpectedRentalOn(dto.getExpectedRentalOn());
        entity.setExpectedReturnOn(dto.getExpectedReturnOn());
        entity.setStatus(dto.getStatus());
        return entity;
    }
}