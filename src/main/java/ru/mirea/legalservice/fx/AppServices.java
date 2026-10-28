package ru.mirea.legalservice.fx;

import ru.mirea.legalservice.repository.ClientRepository;
import ru.mirea.legalservice.repository.LawyerRepository;
import ru.mirea.legalservice.repository.LegalRequestRepository;
import ru.mirea.legalservice.service.*;

/** Общие сервисы окон, использующие JDBC-репозитории КР №1. */
public final class AppServices {
    public static final AppServices INSTANCE = new AppServices();
    public final ClientService clients;
    public final LawyerService lawyers;
    public final LegalRequestService requests;
    public final StatisticsService statistics;

    private AppServices() {
        ClientRepository clientRepository = new ClientRepository();
        LawyerRepository lawyerRepository = new LawyerRepository();
        LegalRequestRepository requestRepository = new LegalRequestRepository();
        clients = new ClientService(clientRepository, requestRepository);
        lawyers = new LawyerService(lawyerRepository, requestRepository);
        requests = new LegalRequestService(requestRepository, clientRepository, lawyerRepository);
        statistics = new StatisticsService(requestRepository, clientRepository, lawyerRepository);
    }
}
