package jp.co.metateam.library.service;

import java.time.LocalDate;
import java.time.LocalDateTime;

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
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {

    @Autowired
    private RentalRepository rentalRepository;
    @Autowired
    private StockRepository stockRepository;

    public List<RentalManage> findAll() {
        return rentalRepository.findAll();
    }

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
        if (dto.getStatus() != null
                && !start.isAfter(LocalDate.now())
                && dto.getStatus().equals(RentalStatus.RENT_WAIT.getValue())) {
            result.rejectValue("status", "status.invalid",
                    "貸出予定日が本日または過去の場合、「貸出待ち」は選択できません。");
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

        if (dto.getStatus() != null &&
                (dto.getStatus().equals(RentalStatus.RETURNED.getValue())
                        || dto.getStatus().equals(RentalStatus.CANCELED.getValue()))) {
            return;
        }
        // ③ 貸出履歴チェック（重複）
        List<RentalManage> rentals = rentalRepository.findByStockId(dto.getStockId());

        for (RentalManage r : rentals) {

            // 編集時は自分自身を除外
            if (dto.getId() != null &&
                    dto.getId().equals(r.getId())) {
                continue;
            }

            LocalDate existStart = r.getExpectedRentalOn();
            LocalDate existEnd = r.getExpectedReturnOn();

            boolean overlap = !(end.isBefore(existStart) || start.isAfter(existEnd));

            if (overlap) {
                result.rejectValue(
                        "stockId",
                        "rental.overlap",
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
        if (dto.getStatus() != null
                && dto.getStatus().equals(RentalStatus.RENTAlING.getValue())) {
            entity.setRentedAt(LocalDateTime.now());
        }
        if (dto.getStatus() != null
                && dto.getStatus().equals(RentalStatus.RETURNED.getValue())) {
            entity.setReturnedAt(LocalDateTime.now());
        }
        return entity;
    }

    public RentalManage findById(Long id) {
        return rentalRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("貸出データが存在しません"));
    }

    /**
     * RentalManageエンティティをRentalManageDtoに変換します
     */
    public RentalManageDto toDto(RentalManage rentalManage) {
        RentalManageDto dto = new RentalManageDto();

        // エンティティのフィールド名をそのままDTOにセットします
        dto.setId(rentalManage.getId());
        dto.setEmployeeId(rentalManage.getEmployeeId()); // 直接取得
        dto.setStockId(rentalManage.getStockId()); // 直接取得
        dto.setExpectedRentalOn(rentalManage.getExpectedRentalOn());
        dto.setExpectedReturnOn(rentalManage.getExpectedReturnOn());
        dto.setStatus(rentalManage.getStatus());

        return dto;
    }

    @Transactional
    public void update(Long id, RentalManageDto dto) {

        RentalManage rentalManage = this.rentalRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("データなし"));

        rentalManage.setEmployeeId(dto.getEmployeeId());
        rentalManage.setStockId(dto.getStockId());
        rentalManage.setExpectedRentalOn(dto.getExpectedRentalOn());
        rentalManage.setExpectedReturnOn(dto.getExpectedReturnOn());
        rentalManage.setStatus(dto.getStatus());

        // 返却処理
        if (dto.getStatus() != null &&
                dto.getStatus().equals(RentalStatus.RETURNED.getValue())) {

            if (rentalManage.getReturnedAt() == null) {
                rentalManage.setReturnedAt(java.time.LocalDateTime.now());
            }
        }

        // ★キャンセル処理を追加
        if (dto.getStatus() != null &&
                dto.getStatus().equals(RentalStatus.CANCELED.getValue())) {

            if (rentalManage.getCanceledAt() == null) {
                rentalManage.setCanceledAt(java.time.LocalDateTime.now());
            }
        }

        // 返却・キャンセル以外になった場合のクリア（必要なら）
        if (dto.getStatus() != null &&
                !dto.getStatus().equals(RentalStatus.RETURNED.getValue())) {
            rentalManage.setReturnedAt(null);
        }

        if (dto.getStatus() != null &&
                !dto.getStatus().equals(RentalStatus.CANCELED.getValue())) {
            rentalManage.setCanceledAt(null);
        }
    }
}