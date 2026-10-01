package ru.mirea.legalservice.repository;

import ru.mirea.legalservice.exception.DatabaseException;
import ru.mirea.legalservice.model.Client;
import ru.mirea.legalservice.util.DatabaseManager;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
//почему имплементим от крудрепозитория? - ради полиморфизма + сервисы работают от интерфейса без конкретного класса
// пж про это почитай осообенно
public class ClientRepository implements CrudRepository<Client, Long> {


    // здесь все заранее заготовленные команды
    // на место ? проставляется значения переменных через statement.setString(номер, значение)
    private static final String INSERT_SQL =
            "INSERT INTO clients (full_name, phone, email, registered_at) VALUES (?, ?, ?, ?)";
    private static final String SELECT_ALL_SQL =
            "SELECT id, full_name, phone, email, registered_at FROM clients ORDER BY id";
    private static final String SELECT_BY_ID_SQL =
            "SELECT id, full_name, phone, email, registered_at FROM clients WHERE id = ?";
    private static final String UPDATE_SQL =
            "UPDATE clients SET full_name = ?, phone = ?, email = ? WHERE id = ?";
    private static final String DELETE_SQL =
            "DELETE FROM clients WHERE id = ?";
    private static final String COUNT_BY_EMAIL_SQL =
            "SELECT COUNT(*) FROM clients WHERE LOWER(email) = LOWER(?)";

    @Override
    public Client save(Client client) {
        // подключение через try with resourses
        try (Connection connection = DatabaseManager.getConnection();
             // RETURN_GENERATED_KEYS тут нужно чисто для айдишника, вообще эта тема проставляет в конце RETURNING *
             // т.е. тупа строку
             PreparedStatement statement =
                     connection.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            // как дефолтные сеттеры циферка = поле
            statement.setString(1, client.getFullName());
            statement.setString(2, client.getPhone());
            statement.setString(3, client.getEmail());
            statement.setDate(4, Date.valueOf(client.getRegisteredAt()));
            statement.executeUpdate(); // сохраняем
            // для той строки, что вернули
            try (ResultSet keys = statement.getGeneratedKeys()) { // тут getGeneratedKeys потому что executeUpdate возвращает число строк которые вставили, а тут через getGeneratedKeys получаем строки, в которые вставили, ну тут конкретно 1
                // двигаем курсор на нашу новую строку
                if (keys.next()) {
                    client.setId(keys.getLong(1)); // проставляем сгененированный на строчке 43 айдишник
                }
            }
            return client;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось сохранить клиента: " + e.getMessage(), e);
        }
    }

    //Optional потому что может не вернуть ничего, т.е. что не найдем пользователя
    @Override
    public Optional<Client> findById(Long id) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_BY_ID_SQL)) {

            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) { // здесь executeQuery потому что select команды возвращают сразу строку/и и их можно сразу читать
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения клиента: " + e.getMessage(), e);
        }
    }
    // почти тоже самое, что и по айди, только в цикле перебираем, вообщем мб надо было через select *, но мне показалось, что так лучше
    @Override
    public List<Client> findAll() {
        List<Client> result = new ArrayList<>();
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = statement.executeQuery()) {

            while (rs.next()) {
                result.add(mapRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка чтения списка клиентов: " + e.getMessage(), e);
        }
    }
    // успешно не успешно обновили данные
    @Override
    public boolean update(Client client) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(UPDATE_SQL)) {

            statement.setString(1, client.getFullName());
            statement.setString(2, client.getPhone());
            statement.setString(3, client.getEmail());
            statement.setLong(4, client.getId());
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось изменить клиента: " + e.getMessage(), e);
        }
    }
    // успешно не успешно удалили
    @Override
    public boolean deleteById(Long id) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(DELETE_SQL)) {

            statement.setLong(1, id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Не удалось удалить клиента: " + e.getMessage(), e);
        }
    }

    // наше бизнес правило про то что нельзя 2 одинаковых почты
    public boolean existsByEmail(String email) {
        try (Connection connection = DatabaseManager.getConnection();
             PreparedStatement statement = connection.prepareStatement(COUNT_BY_EMAIL_SQL)) {

            statement.setString(1, email);
            try (ResultSet rs = statement.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
                return false;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Ошибка проверки email: " + e.getMessage(), e);
        }
    }
    // маппинг sql строки в джава объект
    private Client mapRow(ResultSet rs) throws SQLException {
        Client client = new Client();
        client.setId(rs.getLong("id"));
        client.setFullName(rs.getString("full_name"));
        client.setPhone(rs.getString("phone"));
        client.setEmail(rs.getString("email"));

        Date registered = rs.getDate("registered_at");
        if (registered != null) {
            client.setRegisteredAt(registered.toLocalDate());
        }
        return client;
    }
}
