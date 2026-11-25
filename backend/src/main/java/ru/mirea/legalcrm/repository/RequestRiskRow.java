package ru.mirea.legalcrm.repository;

import ru.mirea.legalcrm.domain.Priority;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;

import java.time.LocalDate;
import java.util.UUID;

/** Лёгкая проекция для пересчёта риска без загрузки полных сущностей. */
public record RequestRiskRow(UUID id, RequestStatus status, Priority priority, LocalDate deadline,
                             UUID lawyerId, RiskLevel riskLevel) {
}
