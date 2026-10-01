package ru.mirea.legalservice.repository;

import ru.mirea.legalservice.exception.DatabaseException;
import ru.mirea.legalservice.model.Lawyer;
import ru.mirea.legalservice.model.ServiceCategory;
import ru.mirea.legalservice.util.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Доступ к таблице lawyers. */
public class LawyerRepository implements CrudRepository<Lawyer, Long> {

    private static final String COLUMNS = "id, full_name, phone, specialization, license_number";

    private static final String INSERT_SQL =
            "INSERT INTO lawyers (full_name, phone, specialization, license_number) VALUES (?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT " + COLUMNS + " FROM lawyers ORDER BY id";
    private static final String SELECT_BY_ID_SQL =
            "SELECT " + COLUMNS + " FROM lawyers WHERE id = ?";
    private static final String SELECT_BY_SPECIALIZATION_SQL =
            "SELECT " + COLUMNS + " FROM lawyers WHERE specialization = ? ORDER BY full_name";
    private static final String SEARCH_BY_NAME_SQL =
            "SELECT " + COLUMNS + " FROM lawyers WHERE LOWER(full_name) LIKE LOWER(?) ORDER BY full_name";
    private static final String UPDATE_SQL =
            "UPDATE lawyers SET full_name = ?, phone = ?, specialization = ?, license_number = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM lawyers WHERE id = ?";

    // все тоже самое что и у клиента
    @Override
    public Lawyer save(Lawyer lawyer) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, lawyer.getFullName());
            statement.setString(2, lawyer.getPhone());
            statement.setString(3, lawyer.getSpecialization().name());
            statement.setString(4, lawyer.getLicenseNumber());
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    lawyer.setId(keys.getLong(1));
                }
            }
            return lawyer;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить юриста: " + e.getMessage(), e);
        }
    }
    // аналогично клиенту
    @Override
    public Optional<Lawyer> findById(Long id) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID_SQL)) {

            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения юриста: " + e.getMessage(), e);
        }
    }
    // три одинаковые логики по сути
    @Override
    public List<Lawyer> findAll() {
        return query(SELECT_ALL_SQL, null);
    }

    // по сути запрос в скльку
    public List<Lawyer> findBySpecialization(ServiceCategory specialization) {
        return query(SELECT_BY_SPECIALIZATION_SQL, specialization.name());
    }
    // максимально легике по сути как запрос в скльку
    public List<Lawyer> searchByName(String part) {
        return query(SEARCH_BY_NAME_SQL, "%" + part + "%");
    }

    @Override
    public boolean update(Lawyer lawyer) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {

            statement.setString(1, lawyer.getFullName());
            statement.setString(2, lawyer.getPhone());
            statement.setString(3, lawyer.getSpecialization().name());
            statement.setString(4, lawyer.getLicenseNumber());
            statement.setLong(5, lawyer.getId());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось изменить юриста: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean deleteById(Long id) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {

            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось удалить юриста: " + e.getMessage(), e);
        }
    }
    // т.к. фигня с филтрами аналогичная по логике, то вынес отдельный метод
    // по сути расширенный поиск всех, но с фильтром, что логично
    private List<Lawyer> query(String sql, String parameter) {
        List<Lawyer> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            if (parameter != null) {
                statement.setString(1, parameter);
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRow(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения юристов: " + e.getMessage(), e);
        }
    }
    // маппер в объект
    private Lawyer mapRow(ResultSet rs) throws SQLException {
        Lawyer lawyer = new Lawyer();
        lawyer.setId(rs.getLong("id"));
        lawyer.setFullName(rs.getString("full_name"));
        lawyer.setPhone(rs.getString("phone"));
        lawyer.setSpecialization(ServiceCategory.valueOf(rs.getString("specialization")));
        lawyer.setLicenseNumber(rs.getString("license_number"));
        return lawyer;
    }
}
