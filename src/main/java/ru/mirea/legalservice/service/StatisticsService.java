package ru.mirea.legalservice.service;

import ru.mirea.legalservice.model.LegalRequest;
import ru.mirea.legalservice.model.RequestStatus;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.repository.ClientRepository;
import ru.mirea.legalservice.repository.LawyerRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Показатели системы. Все агрегаты считаются обычными циклами по коллекциям,
 * без SQL-агрегации — так на защите видно применение Collections Framework.
 */
public class StatisticsService {

    private final LegalRequestRepository requestRepository;
    private final ClientRepository clientRepository;
    private final LawyerRepository lawyerRepository;

    public StatisticsService(LegalRequestRepository requestRepository,
                             ClientRepository clientRepository,
                             LawyerRepository lawyerRepository) {
        this.requestRepository = requestRepository;
        this.clientRepository = clientRepository;
        this.lawyerRepository = lawyerRepository;
    }

    /** Упорядоченная карта "название показателя -> значение" для вывода в консоль. */
    public Map<String, String> collect() {
        List<LegalRequest> requests = requestRepository.findAll();

        int total = requests.size();
        int newCount = 0;
        int activeCount = 0;
        int onHoldCount = 0;
        int closedCount = 0;
        int rejectedCount = 0;
        int overdueCount = 0;
        int urgentCount = 0;

        long durationSum = 0;
        int durationCount = 0;
        BigDecimal feeSum = BigDecimal.ZERO;

        Map<ServiceCategory, Integer> byCategory = new EnumMap<>(ServiceCategory.class);

        for (LegalRequest request : requests) {
            RequestStatus status = request.getStatus();

            if (status == RequestStatus.NEW) {
                newCount++;
            }
            if (status == RequestStatus.ASSIGNED || status == RequestStatus.IN_PROGRESS) {
                activeCount++;
            }
            if (status == RequestStatus.ON_HOLD) {
                onHoldCount++;
            }
            if (status == RequestStatus.CLOSED) {
                closedCount++;
                feeSum = feeSum.add(request.getFee());

                long days = request.getDurationDays();
                if (days >= 0) {
                    durationSum = durationSum + days;
                    durationCount++;
                }
            }
            if (status == RequestStatus.REJECTED) {
                rejectedCount++;
            }
            if (request.isOverdue()) {
                overdueCount++;
            }
            if (request.getPriority() == ru.mirea.legalservice.model.Priority.URGENT) {
                urgentCount++;
            }

            Integer categoryCount = byCategory.get(request.getCategory());
            if (categoryCount == null) {
                byCategory.put(request.getCategory(), 1);
            } else {
                byCategory.put(request.getCategory(), categoryCount + 1);
            }
        }

        Map<String, String> result = new LinkedHashMap<>();
        result.put("Всего клиентов", String.valueOf(clientRepository.findAll().size()));
        result.put("Всего юристов", String.valueOf(lawyerRepository.findAll().size()));
        result.put("Всего обращений", String.valueOf(total));
        result.put("Новых", String.valueOf(newCount));
        result.put("В работе", String.valueOf(activeCount));
        result.put("Приостановлено", String.valueOf(onHoldCount));
        result.put("Закрыто", String.valueOf(closedCount));
        result.put("Отклонено", String.valueOf(rejectedCount));
        result.put("Просрочено", String.valueOf(overdueCount));
        result.put("Срочных обращений", String.valueOf(urgentCount));
        result.put("Средний срок исполнения, дней", formatAverage(durationSum, durationCount));
        result.put("Сумма по закрытым обращениям, руб.", feeSum.setScale(2, RoundingMode.HALF_UP).toPlainString());

        for (Map.Entry<ServiceCategory, Integer> entry : byCategory.entrySet()) {
            result.put("  услуга: " + entry.getKey().getTitle(), String.valueOf(entry.getValue()));
        }
        return result;
    }

    private String formatAverage(long sum, int count) {
        if (count == 0) {
            return "нет закрытых обращений";
        }
        BigDecimal average = BigDecimal.valueOf(sum)
                .divide(BigDecimal.valueOf(count), 1, RoundingMode.HALF_UP);
        return average.toPlainString();
    }
}
