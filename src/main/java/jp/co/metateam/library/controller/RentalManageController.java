package jp.co.metateam.library.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;

import jp.co.metateam.library.model.RentalManage;
import jp.co.metateam.library.model.RentalManageDto;
import jp.co.metateam.library.service.AccountService;
import jp.co.metateam.library.service.RentalService;
import jp.co.metateam.library.service.StockService;
import jp.co.metateam.library.values.RentalStatus;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import jakarta.validation.Valid;

/**
 * 貸出管理関連クラスß
 */
@Log4j2
@Controller
public class RentalManageController {
    @Autowired
    private AccountService accountService;
    @Autowired
    private StockService stockService;
    @Autowired
    private RentalService rentalService;

    /**
     * 貸出一覧画面初期表示
     * 
     * @param model
     * @return
     */
    @GetMapping("/rental/index")
    public String index(Model model) {
        // 貸出管理テーブルから全件取得

        // 貸出一覧画面に渡すデータをmodelに追加
        model.addAttribute("rentalManageList", rentalService.findAll());

        // 貸出一覧画面に遷移
        return "/rental/index";
    }

    @GetMapping("/rental/add")
    public String add(Model model) {
        setCommonModel(model);
        model.addAttribute("rentalManageDto", new RentalManageDto());

        return "/rental/add";
    }

    @PostMapping("/rental/add")
    public String save(
            @Valid @ModelAttribute RentalManageDto dto,
            BindingResult result,
            Model model) {

        Integer status = dto.getStatus();
        // 必須OK時のみ業務チェック
        if (status != null &&
                (status == RentalStatus.RETURNED.getValue()
                        || status == RentalStatus.CANCELED.getValue())) {

            result.rejectValue(
                    "status",
                    "invalid.status",
                    "「返却済み」「キャンセル」は選択できません。");
        }
        // 必須＋statusチェック
        if (result.hasErrors()) {
            setCommonModel(model);
            return "/rental/add";
        }
        // 日付整合性など
        rentalService.validate(dto, result);

        if (result.hasErrors()) {
            setCommonModel(model);
            return "/rental/add";
        }

        rentalService.save(dto);

        return "redirect:/rental/index";
    }

    private void setCommonModel(Model model) {

        model.addAttribute("accounts", accountService.findAll());
        model.addAttribute("stockList", stockService.findAll());
        model.addAttribute("rentalStatus", RentalStatus.list());
    }

    @GetMapping("/rental/{id}/edit")
    public String edit(@PathVariable Long id, Model model) {

        RentalManage rental = rentalService.findById(id);

        RentalManageDto dto = rentalService.toDto(rental);

        model.addAttribute("rentalManageDto", dto);
        setCommonModel(model);

        return "/rental/edit";
    }

    @PostMapping("/rental/{id}/edit")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute RentalManageDto dto,
            BindingResult result,
            Model model) {

        if (result.hasErrors()) {
            setCommonModel(model);
            return "/rental/edit";
        }

        rentalService.validate(dto, result);

        if (result.hasErrors()) {
            setCommonModel(model);
            return "/rental/edit";
        }

        rentalService.update(id, dto);

        return "redirect:/rental/index";
    }
}
