package ru.mirea.legalservice.service;

import ru.mirea.legalservice.exception.BusinessException;
import ru.mirea.legalservice.exception.EntityNotFoundException;
import ru.mirea.legalservice.exception.ValidationException;
import ru.mirea.legalservice.model.Client;
import ru.mirea.legalservice.repository.ClientRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;
import ru.mirea.legalservice.util.Validator;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class ClientService {

    private final ClientRepository clientRepository;
    private final LegalRequestRepository requestRepository;

    public ClientService(ClientRepository clientRepository, LegalRequestRepository requestRepository) {
        this.clientRepository = clientRepository;
        this.requestRepository = requestRepository;
    }


    /** Проверяет и добавляет клиента. */
    public Client create(String fullName, String phone, String email) {
        String checkedName = Validator.requireText(fullName, "ФИО клиента", 3, 120);
        String checkedPhone = Validator.requirePhone(phone);
        String checkedEmail = Validator.requireEmail(email);

        if (clientRepository.existsByEmail(checkedEmail)) {
            throw new ValidationException("Клиент с email " + checkedEmail + " уже зарегистрирован");
        }

        Client client = new Client(0, checkedName, checkedPhone, checkedEmail, LocalDate.now());
        return clientRepository.save(client);
    }

    public List<Client> findAll() {
        return clientRepository.findAll();
    }

    /** Единая точка получения клиента: отсутствие записи — исключение, а не null. */
    public Client findById(long id) {
        Optional<Client> found = clientRepository.findById(id);
        if (found.isEmpty()) {
            throw new EntityNotFoundException("Клиент", id);
        }
        return found.get();
    }

    /** null в параметре означает "оставить прежнее значение". */
    public Client update(long id, String fullName, String phone, String email) {
        Client client = findById(id);

        if (fullName != null) {
            client.setFullName(Validator.requireText(fullName, "ФИО клиента", 3, 120));
        }
        if (phone != null) {
            client.setPhone(Validator.requirePhone(phone));
        }
        if (email != null) {
            String checkedEmail = Validator.requireEmail(email);
            boolean sameEmail = checkedEmail.equalsIgnoreCase(client.getEmail());
            if (!sameEmail && clientRepository.existsByEmail(checkedEmail)) {
                throw new ValidationException("Email " + checkedEmail + " занят другим клиентом");
            }
            client.setEmail(checkedEmail);
        }

        clientRepository.update(client);
        return client;
    }

    /** Удаляет клиента, если он не связан с обращениями. */
    public void delete(long id) {
        Client client = findById(id);
        int active = requestRepository.countActiveByClient(client.getId());
        if (active > 0) {
            throw new BusinessException(
                    "У клиента есть незакрытые обращения (" + active + "). Сначала закройте их.");
        }
        for (var request : requestRepository.findAll()) {
            if (request.getClientId() == id) {
                throw new BusinessException("Клиент связан с историей обращений и не может быть удалён");
            }
        }
        clientRepository.deleteById(client.getId());
    }
}
