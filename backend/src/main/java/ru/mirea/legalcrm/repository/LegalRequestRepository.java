package ru.mirea.legalcrm.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import ru.mirea.legalcrm.domain.LegalRequest;
import ru.mirea.legalcrm.domain.RequestStatus;
import ru.mirea.legalcrm.domain.RiskLevel;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Доступ к обращениям. Поиск строится через Specification (Criteria API) —
 * значения передаются параметрами, строка пользователя в JPQL не подставляется.
 */
public interface LegalRequestRepository extends JpaRepository<LegalRequest, UUID>, JpaSpecificationExecutor<LegalRequest> {

    /** Клиент и юрист загружаются тем же запросом: нет проблемы N+1 в таблице. */
    @Override
    @EntityGraph(attributePaths = {"client", "lawyer"})
    Page<LegalRequest> findAll(Specification<LegalRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"client", "lawyer"})
    Optional<LegalRequest> findWithRefsById(UUID id);

    Optional<LegalRequest> findByNumberIgnoreCase(String number);
    boolean existsByNumberIgnoreCase(String number);
    boolean existsByNumberIgnoreCaseAndIdNot(String number, UUID id);

    // ---------- Нагрузка юриста и связи справочников ----------

    long countByLawyerIdAndArchivedFalseAndStatusIn(UUID lawyerId, Collection<RequestStatus> statuses);

    long countByLawyerIdAndArchivedFalseAndStatusInAndIdNot(UUID lawyerId, Collection<RequestStatus> statuses,
                                                            UUID excludedId);

    @Query("select r.lawyer.id, count(r) from LegalRequest r " +
           "where r.lawyer is not null and r.archived = false and r.status in :statuses group by r.lawyer.id")
    List<Object[]> countLoadByLawyer(Collection<RequestStatus> statuses);

    @Query("select r.client.id, count(r) from LegalRequest r where r.client.id in :clientIds group by r.client.id")
    List<Object[]> countByClients(Collection<UUID> clientIds);

    // ---------- Аналитика: агрегаты считает PostgreSQL ----------

    long countByArchivedFalse();
    long countByArchivedTrue();
    long countByArchivedFalseAndPaid(boolean paid);
    long countByArchivedFalseAndRiskLevel(RiskLevel riskLevel);

    @Query("select avg(r.fee) from LegalRequest r where r.archived = false")
    Double averageFeeActive();

    @Query("select coalesce(sum(r.fee), 0) from LegalRequest r where r.archived = false")
    BigDecimal totalFeeActive();

    @Query("select l.id, l.fullName, count(r) from LegalRequest r left join r.lawyer l " +
           "where r.archived = false group by l.id, l.fullName order by count(r) desc")
    List<Object[]> countActiveByLawyer();

    @Query("select r.status, count(r) from LegalRequest r where r.archived = false group by r.status")
    List<Object[]> countActiveByStatus();

    @Query("select r.riskLevel, count(r) from LegalRequest r where r.archived = false group by r.riskLevel")
    List<Object[]> countActiveByRisk();

    @Query("select r.category, count(r) from LegalRequest r where r.archived = false group by r.category")
    List<Object[]> countActiveByCategory();

    // ---------- Пересчёт вычисляемого показателя ----------

    @Query("select new ru.mirea.legalcrm.repository.RequestRiskRow(r.id, r.status, r.priority, r.deadline, l.id, r.riskLevel) " +
           "from LegalRequest r left join r.lawyer l")
    List<RequestRiskRow> findRiskRows();

    /** Массовый UPDATE не меняет version и updated_at: риск — производное значение, а не правка пользователя. */
    @Modifying
    @Query("update LegalRequest r set r.riskLevel = :risk where r.id in :ids")
    int updateRisk(RiskLevel risk, Collection<UUID> ids);
}
