package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.config.AppProperties;
import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;
import ru.mirea.legalcrm.domain.Role;
import ru.mirea.legalcrm.domain.ServiceCategory;
import ru.mirea.legalcrm.dto.MetaDtos.CategoryItem;
import ru.mirea.legalcrm.dto.MetaDtos.Item;
import ru.mirea.legalcrm.dto.MetaDtos.MetaResponse;
import ru.mirea.legalcrm.dto.MetaDtos.StatusItem;
import ru.mirea.legalcrm.service.RequestRules;

import java.util.Arrays;

/**
 * Названия статусов, приоритетов, услуг, рисков и ролей и допустимые переходы.
 * Клиенты не дублируют эти правила у себя, а получают их с сервера.
 */
@RestController
@RequestMapping("/api/meta")
@Tag(name = "Справочные значения")
public class MetaController {
    private final AppProperties properties;

    public MetaController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    public MetaResponse meta() {
        return new MetaResponse(
                Arrays.stream(RequestStatus.values()).map(status -> new StatusItem(status.name(), status.title(),
                        status.isFinal(), status.allowedTransitions().stream().sorted().map(Enum::name).toList())).toList(),
                Arrays.stream(Priority.values()).map(p -> new Item(p.name(), p.title())).toList(),
                Arrays.stream(ServiceCategory.values())
                        .map(c -> new CategoryItem(c.name(), c.title(), c.standardTermDays())).toList(),
                Arrays.stream(RiskLevel.values()).map(r -> new Item(r.name(), r.title())).toList(),
                Arrays.stream(Role.values()).map(r -> new Item(r.name(), r.title())).toList(),
                RequestRules.MAX_ACTIVE_PER_LAWYER,
                properties.permanentDeleteEnabled());
    }
}
