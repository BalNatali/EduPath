package ru.edupath.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.edupath.entity.Deal;
import ru.edupath.repository.DealRepository;

// Принимаю заявки с публичной формы обратного звонка и создаю лид в CRM.
@RestController
@RequestMapping("/api/public/leads")
public class PublicLeadController {

    private final DealRepository deals;

    public PublicLeadController(DealRepository deals) {
        this.deals = deals;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeadResponse create(@Valid @RequestBody LeadRequest request) {
        Deal deal = new Deal();

        deal.setClientName(request.name().trim());
        deal.setPhone(request.phone().trim());
        deal.setComment(
                request.comment() == null
                        ? "Заявка с формы обратного звонка"
                        : request.comment().trim()
        );
        deal.setStage("NEW");

        Deal saved = deals.save(deal);

        return new LeadResponse(
                saved.getId(),
                "Заявка успешно отправлена"
        );
    }

    public record LeadRequest(
            @NotBlank
            @Size(max = 150)
            String name,

            @NotBlank
            @Size(max = 30)
            @Pattern(regexp = "(?=(?:\\D*\\d){11}\\D*$)(?:\\+?7|8)[0-9()\\s-]*")
            String phone,

            @Size(max = 2000)
            String comment
    ) {
    }

    public record LeadResponse(
            Long id,
            String message
    ) {
    }
}