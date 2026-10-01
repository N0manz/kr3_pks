package ru.mirea.legalservice.repository;

import ru.mirea.legalservice.exception.DatabaseException;
import ru.mirea.legalservice.model.LegalRequest;
import ru.mirea.legalservice.model.Priority;
import ru.mirea.legalservice.model.RequestStatus;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.util.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class LegalRequestRepository implements CrudRepository<LegalRequest, Long> {
    // все селекты сделал с join чтобы сразу были фамилии, хз на сколько ворф ит
    private static final String BASE_SELECT = """
            SELECT r.id, r.client_id, r.lawyer_id, r.subject, r.description,
                   r.category, r.priority, r.status, r.created_at, r.deadline,
                   r.closed_at, r.resolution, r.fee,
                   c.full_name AS client_name,
                   l.full_name AS lawyer_name
            FROM legal_requests r
            JOIN clients c ON c.id = r.client_id
            LEFT JOIN lawyers l ON l.id = r.lawyer_id
            """;

    private static final String INSERT_SQL = """
            INSERT INTO legal_requests
                (client_id, lawyer_id, subject, description, category, priority,
                 status, created_at, deadline, closed_at, resolution, fee)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String UPDATE_SQL = """
            UPDATE legal_requests
            SET client_id = ?, lawyer_id = ?, subject = ?, description = ?,
                category = ?, priority = ?, status = ?, deadline = ?,
                closed_at = ?, resolution = ?, fee = ?
            WHERE id = ?
            """;

    private static final String DELETE_SQL = "DELETE FROM legal_requests WHERE id = ?";

    private static final String COUNT_ACTIVE_BY_LAWYER_SQL = """
            SELECT COUNT(*) FROM legal_requests
            WHERE lawyer_id = ? AND status IN ('ASSIGNED', 'IN_PROGRESS')
            """;

    private static final String COUNT_ACTIVE_BY_CLIENT_SQL = """
            SELECT COUNT(*) FROM legal_requests
            WHERE client_id = ? AND status NOT IN ('CLOSED', 'REJECTED')
            """;
// тоже самое, что и для юриста + челика
    @Override
    public LegalRequest save(LegalRequest request) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            statement.setLong(1, request.getClientId());
            setNullableLong(statement, 2, request.getLawyerId());
            statement.setString(3, request.getSubject());
            statement.setString(4, request.getDescription());
            statement.setString(5, request.getCategory().name());
            statement.setString(6, request.getPriority().name());
            statement.setString(7, request.getStatus().name());
            statement.setDate(8, Date.valueOf(request.getCreatedAt()));
            setNullableDate(statement, 9, request.getDeadline());
            setNullableDate(statement, 10, request.getClosedAt());
            statement.setString(11, request.getResolution());
            statement.setBigDecimal(12, request.getFee());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    request.setId(keys.getLong(1));
                }
            }
            return request;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить обращение: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<LegalRequest> findById(Long id) {
        String sql = BASE_SELECT + " WHERE r.id = ?";
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения обращения: " + e.getMessage(), e);
        }
    }

    @Override
    public List<LegalRequest> findAll() {
        return select(BASE_SELECT + " ORDER BY r.id");
    }
    // тоже самое
    @Override
    public boolean update(LegalRequest request) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {

            statement.setLong(1, request.getClientId());
            setNullableLong(statement, 2, request.getLawyerId());
            statement.setString(3, request.getSubject());
            statement.setString(4, request.getDescription());
            statement.setString(5, request.getCategory().name());
            statement.setString(6, request.getPriority().name());
            statement.setString(7, request.getStatus().name());
            setNullableDate(statement, 8, request.getDeadline());
            setNullableDate(statement, 9, request.getClosedAt());
            statement.setString(10, request.getResolution());
            statement.setBigDecimal(11, request.getFee());
            statement.setLong(12, request.getId());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось изменить обращение: " + e.getMessage(), e);
        }
    }
// тоже самое
    @Override
    public boolean deleteById(Long id) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {

            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось удалить обращение: " + e.getMessage(), e);
        }
    }

    // Поиск по ФИО или телефону клиента
    public List<LegalRequest> searchByClient(String part) {
        String sql = BASE_SELECT
                + " WHERE LOWER(c.full_name) LIKE LOWER(?) OR c.phone LIKE ? ORDER BY r.id";
        String pattern = "%" + part + "%";
        return selectWithParams(sql, pattern, pattern);
    }

    // Поиск по теме и тексту обращения
    public List<LegalRequest> searchByText(String part) {
        String sql = BASE_SELECT
                + " WHERE LOWER(r.subject) LIKE LOWER(?) OR LOWER(r.description) LIKE LOWER(?) ORDER BY r.id";
        String pattern = "%" + part + "%";
        return selectWithParams(sql, pattern, pattern);
    }

    // Поиск по ФИО юриста-исполнителя
    public List<LegalRequest> searchByLawyerName(String part) {
        String sql = BASE_SELECT + " WHERE LOWER(l.full_name) LIKE LOWER(?) ORDER BY r.id";
        return selectWithParams(sql, "%" + part + "%");
    }

    // фильтр по статусу
    public List<LegalRequest> findByStatus(RequestStatus status) {
        String sql = BASE_SELECT + " WHERE r.status = ? ORDER BY r.id";
        return selectWithParams(sql, status.name());
    }

    public List<LegalRequest> findByCategory(ServiceCategory category) {
        String sql = BASE_SELECT + " WHERE r.category = ? ORDER BY r.id";
        return selectWithParams(sql, category.name());
    }
    // малясь посложнее
    // тут получаем по итогу по айдишнику юриста его заявки
    public List<LegalRequest> findByLawyer(long lawyerId) {
        String sql = BASE_SELECT + " WHERE r.lawyer_id = ? ORDER BY r.id";
        List<LegalRequest> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, lawyerId);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка фильтрации по юристу: " + e.getMessage(), e);
        }
    }
    // тоже логика другая, просто меж дат идем
    public List<LegalRequest> findByPeriod(LocalDate from, LocalDate to) {
        String sql = BASE_SELECT + " WHERE r.created_at BETWEEN ? AND ? ORDER BY r.created_at";
        List<LegalRequest> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setDate(1, Date.valueOf(from));
            statement.setDate(2, Date.valueOf(to));
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка фильтрации по датам: " + e.getMessage(), e);
        }
    }


    // бизнес проавило - ограничение дел юриста бизнес требование
    public int countActiveByLawyer(long lawyerId) {
        return count(COUNT_ACTIVE_BY_LAWYER_SQL, lawyerId);
    }

    // запрет на удаление клиента если есть открытые дела бизнес требование
    public int countActiveByClient(long clientId) {
        return count(COUNT_ACTIVE_BY_CLIENT_SQL, clientId);
    }

    private int count(String sql, long parameter) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, parameter);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
                return 0;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка подсчёта обращений: " + e.getMessage(), e);
        }
    }


    private List<LegalRequest> select(String sql) {
        return selectWithParams(sql);
    }

    // ... - значит можно много параметров запихать, вообщем чтобы не использовать лист
    private List<LegalRequest> selectWithParams(String sql, String... parameters) {
        List<LegalRequest> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            // установка параметров, ибо поиск только по string полям, то можем так сделать
            for (int i = 0; i < parameters.length; i++) {
                statement.setString(i + 1, parameters[i]);
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения обращений: " + e.getMessage(), e);
        }
    }
    // при создание заявки допускаем, что нет юриста на дело, в сейве и апдейте тока
    private void setNullableLong(PreparedStatement statement, int index, Long value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.BIGINT);
        } else {
            statement.setLong(index, value);
        }
    }
    // аналогичная тема
    private void setNullableDate(PreparedStatement statement, int index, LocalDate value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.DATE);
        } else {
            statement.setDate(index, Date.valueOf(value));
        }
    }
    // маппер в объект, большой страшный, но логика простая
    private LegalRequest mapRow(ResultSet rs) throws SQLException {
        LegalRequest request = new LegalRequest();
        request.setId(rs.getLong("id"));
        request.setClientId(rs.getLong("client_id"));

        long lawyerId = rs.getLong("lawyer_id");
        if (rs.wasNull()) {
            request.setLawyerId(null);
        } else {
            request.setLawyerId(lawyerId);
        }

        request.setSubject(rs.getString("subject"));
        request.setDescription(rs.getString("description"));
        request.setCategory(ServiceCategory.valueOf(rs.getString("category")));
        request.setPriority(Priority.valueOf(rs.getString("priority")));
        request.setStatus(RequestStatus.valueOf(rs.getString("status")));

        Date created = rs.getDate("created_at");
        if (created != null) {
            request.setCreatedAt(created.toLocalDate());
        }
        Date deadline = rs.getDate("deadline");
        if (deadline != null) {
            request.setDeadline(deadline.toLocalDate());
        }
        Date closed = rs.getDate("closed_at");
        if (closed != null) {
            request.setClosedAt(closed.toLocalDate());
        }

        request.setResolution(rs.getString("resolution"));
        request.setFee(rs.getBigDecimal("fee"));
        request.setClientName(rs.getString("client_name"));
        request.setLawyerName(rs.getString("lawyer_name"));
        return request;
    }
}
