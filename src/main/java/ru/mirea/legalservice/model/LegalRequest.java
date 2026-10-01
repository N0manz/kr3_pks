package ru.mirea.legalservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;


public class LegalRequest {

    private long id;
    private long clientId;
    private Long lawyerId;          // null, пока исполнитель не назначен
    private String subject;
    private String description;
    private ServiceCategory category;
    private Priority priority;
    private RequestStatus status;
    private LocalDate createdAt;
    private LocalDate deadline;
    private LocalDate closedAt;     // null, пока обращение не закрыто
    private String resolution;      // результат оказания услуги
    private BigDecimal fee;

    private String clientName;
    private String lawyerName;

    public LegalRequest() {
    }

    /** Конструктор для нового обращения: ID присваивает база, статус всегда NEW. */
    public LegalRequest(long clientId, String subject, String description,
                        ServiceCategory category, Priority priority,
                        LocalDate deadline, BigDecimal fee) {
        this.clientId = clientId;
        this.subject = subject;
        this.description = description;
        this.category = category;
        this.priority = priority;
        this.deadline = deadline;
        this.fee = fee;
        this.status = RequestStatus.NEW;
        this.createdAt = LocalDate.now();
    }

    /** Срок истёк, а обращение ещё не закрыто. */
    public boolean isOverdue() {
        if (status.isFinal()) {
            return false;
        }
        if (deadline == null) {
            return false;
        }
        return deadline.isBefore(LocalDate.now());
    }

    /** Количество дней от регистрации до закрытия; -1, если обращение не закрыто. */
    public long getDurationDays() {
        if (closedAt == null) {
            return -1;
        }
        return java.time.temporal.ChronoUnit.DAYS.between(createdAt, closedAt);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getClientId() {
        return clientId;
    }

    public void setClientId(long clientId) {
        this.clientId = clientId;
    }

    public Long getLawyerId() {
        return lawyerId;
    }

    public void setLawyerId(Long lawyerId) {
        this.lawyerId = lawyerId;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ServiceCategory getCategory() {
        return category;
    }

    public void setCategory(ServiceCategory category) {
        this.category = category;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDate createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDate getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDate deadline) {
        this.deadline = deadline;
    }

    public LocalDate getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDate closedAt) {
        this.closedAt = closedAt;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public void setFee(BigDecimal fee) {
        this.fee = fee;
    }

    public String getClientName() {
        return clientName;
    }

    public void setClientName(String clientName) {
        this.clientName = clientName;
    }

    public String getLawyerName() {
        return lawyerName;
    }

    public void setLawyerName(String lawyerName) {
        this.lawyerName = lawyerName;
    }

    @Override
    public String toString() {
        return "Обращение #" + id + " \"" + subject + "\" [" + status.getTitle() + "]";
    }
}
