package ru.mirea.legalcrm.dto;

import java.util.List;

/** Справочные значения enum с русскими названиями — единый источник для всех клиентов. */
public final class MetaDtos {
    private MetaDtos() {
    }

    public record Item(String code, String title) {
    }

    public record StatusItem(String code, String title, boolean isFinal, List<String> transitions) {
    }

    public record CategoryItem(String code, String title, int standardTermDays) {
    }

    public record MetaResponse(
            List<StatusItem> statuses,
            List<Item> priorities,
            List<CategoryItem> categories,
            List<Item> risks,
            List<Item> roles,
            int maxActivePerLawyer,
            boolean permanentDeleteEnabled) {
    }
}
